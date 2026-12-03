"""Read-only Codex app-server metrics. No prompts, threads, login or auth-file access."""
from datetime import datetime
import json
import math
import os
import selectors
import shutil
import subprocess
import time


def count(value):
    return value if type(value) is int and value >= 0 else None


def public_usage(rates, usage, now):
    """Allowlist the response: never relay account IDs, credits objects or arbitrary server fields."""
    windows = []
    buckets = rates.get("rateLimitsByLimitId")
    if not isinstance(buckets, dict) or not buckets:
        buckets = {"codex": rates.get("rateLimits")}
    for bucket in list(buckets.values())[:8]:
        if not isinstance(bucket, dict):
            continue
        for kind in ("primary", "secondary"):
            value = bucket.get(kind)
            if not isinstance(value, dict):
                continue
            used = value.get("usedPercent")
            if type(used) not in (int, float) or not math.isfinite(used) or not 0 <= used <= 10000:
                continue
            windows.append({"name": str(bucket.get("limitName") or bucket.get("limitId") or "Codex")[:64],
                            "kind": kind, "usedPercent": used,
                            "durationMinutes": count(value.get("windowDurationMins")),
                            "resetsAt": count(value.get("resetsAt"))})
    summary = usage.get("summary") or {}
    if not isinstance(summary, dict):
        summary = {}
    days = {}
    for day in usage.get("dailyUsageBuckets") or []:
        if not isinstance(day, dict) or count(day.get("tokens")) is None:
            continue
        try:
            date = datetime.strptime(day["startDate"], "%Y-%m-%d").date().isoformat()
        except (ValueError, TypeError, KeyError):
            continue
        days[date] = day["tokens"]
    ordered = sorted(days.items())[-30:]
    latest = ordered[-1] if ordered else None
    total = count(summary.get("lifetimeTokens"))
    available = bool(windows) or total is not None or latest is not None
    return {"status": "available" if available else "unavailable", "source": "codex_app_server",
            "fetchedAt": now, "windows": windows, "lifetimeTokens": total,
            "daily": [{"date": date, "tokens": tokens} for date, tokens in ordered],
            "latestDate": latest[0] if latest else None, "latestTokens": latest[1] if latest else None}


def rpc_read(binary, stop=None, timeout=15):
    process = subprocess.Popen([binary, "app-server", "--listen", "stdio://"], stdin=subprocess.PIPE,
                               stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    selector = selectors.DefaultSelector()
    selector.register(process.stdout, selectors.EVENT_READ)
    responses, buffer = {}, b""
    deadline = time.monotonic() + timeout

    def send(body):
        process.stdin.write((json.dumps(body) + "\n").encode())
        process.stdin.flush()

    try:
        send({"id": 0, "method": "initialize", "params": {
            "clientInfo": {"name": "sonfire_control", "title": "SonFire Control", "version": "0.2.0"}}})
        while time.monotonic() < deadline and (stop is None or not stop.is_set()):
            if not selector.select(timeout=.2):
                if process.poll() is not None:
                    break
                continue
            chunk = os.read(process.stdout.fileno(), 65536)
            if not chunk:
                break
            buffer += chunk
            if len(buffer) > 2_000_000:
                raise ValueError("Oversized Codex response")
            while b"\n" in buffer:
                line, buffer = buffer.split(b"\n", 1)
                try:
                    message = json.loads(line)
                except (ValueError, UnicodeError):
                    continue
                if not isinstance(message, dict):
                    continue
                identifier = message.get("id")
                if "method" in message:
                    # Read-only observer: do not answer attestation/auth refresh requests or execute tools.
                    if identifier is not None:
                        send({"id": identifier, "error": {"code": -32601, "message": "Read-only observer"}})
                    continue
                if identifier == 0:
                    if "error" in message:
                        return {}, {}
                    send({"method": "initialized", "params": {}})
                    send({"id": 1, "method": "account/rateLimits/read"})
                    send({"id": 2, "method": "account/usage/read"})
                elif identifier in (1, 2):
                    responses[identifier] = message.get("result") if isinstance(message.get("result"), dict) else {}
            if 1 in responses and 2 in responses:
                break
        return responses.get(1, {}), responses.get(2, {})
    finally:
        selector.close()
        try:
            process.stdin.close()
        except OSError:
            pass
        if process.poll() is None:
            try:
                process.terminate()
            except ProcessLookupError:
                pass
        try:
            process.wait(timeout=1)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait(timeout=1)
        process.stdout.close()


def read_usage(stop=None):
    binary = shutil.which("codex")
    if not binary:
        return {"status": "not_installed", "windows": [], "fetchedAt": None}
    try:
        rates, usage = rpc_read(binary, stop)
        return public_usage(rates, usage, int(time.time()))
    except (OSError, ValueError, subprocess.SubprocessError):
        return {"status": "unavailable", "windows": [], "fetchedAt": None}
