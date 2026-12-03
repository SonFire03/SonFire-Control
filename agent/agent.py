#!/usr/bin/env python3
"""SonFire Control: USB only, loopback TLS, ephemeral credentials, fixed commands."""
import argparse
import base64
import hmac
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import socket
import ssl
import subprocess
import threading
import time
from extended_controls import ExtendedControls
from disks import inventory, DiskActivity
from processes import ProcessMonitor, ProcessChanged
from media_controls import MediaBridge
from codex_usage import read_usage
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


def command(args):
    return subprocess.run(args, capture_output=True, text=True, timeout=5, check=True, env={**os.environ, "LC_ALL": "C"}).stdout.strip()


def cpu_ticks(text):
    values = [int(v) for v in text.splitlines()[0].split()[1:9]]
    if len(values) < 4:
        raise ValueError("CPU counters missing")
    # guest/guest_nice are already included in user/nice: do not double count.
    return sum(values), values[3] + (values[4] if len(values) > 4 else 0)


def cpu_percent(previous, current):
    if previous is None:
        return None
    total = current[0] - previous[0]
    idle = current[1] - previous[1]
    return round(max(0, min(100, (total - idle) * 100 / total)), 1) if total > 0 and idle >= 0 else None


def memory(text):
    fields = {key: int(value.split()[0]) * 1024 for key, value in
              (line.split(":", 1) for line in text.splitlines() if ":" in line)}
    total, available = fields["MemTotal"], fields["MemAvailable"]
    return {"total": total, "used": max(0, total - available)}


class Desktop:
    CANDIDATES = {"browser": ("Chrome", "google-chrome"), "files": ("Fichiers", "nautilus"),
                  "calculator": ("Calculatrice", "gnome-calculator")}

    WEB_SHORTCUTS = {"github": ("GitHub", "https://github.com/"), "youtube": ("YouTube", "https://www.youtube.com/")}
    TERMINALS = ("gnome-terminal", "kgx", "konsole", "xfce4-terminal", "x-terminal-emulator", "xterm")

    def __init__(self):
        self.lock = threading.Lock()
        self.previous = None
        self.extended = ExtendedControls(command)
        self.latest = {}
        self.stop = threading.Event()
        self.codex_wake = threading.Event()
        self.codex = {"status": "loading", "windows": [], "fetchedAt": None}
        self.disks = []
        self.disks_status = "loading"
        self.disk_poll = -100.0
        self.disk_activity = DiskActivity()
        self.processes = ProcessMonitor()
        self.media = MediaBridge()
        self.media_wake = threading.Event()
        self.media_data = {"status": "loading", "players": [], "streams": [], "streamsStatus": "loading"}
        self.apps = {key: (label, shutil.which(binary)) for key, (label, binary) in self.CANDIDATES.items()
                     if shutil.which(binary)}
        terminal = next((path for binary in self.TERMINALS if (path := shutil.which(binary))), None)
        if terminal:
            self.apps["terminal"] = ("Terminal", terminal)
        opener = shutil.which("xdg-open")
        if opener:
            self.apps.update({key: (label, opener) for key, (label, _) in self.WEB_SHORTCUTS.items()})

    def sample(self):
        current = cpu_ticks(Path("/proc/stat").read_text())
        cpu = cpu_percent(self.previous, current)
        self.previous = current
        if time.monotonic() - self.disk_poll >= 15:
            self.disk_poll = time.monotonic()
            try:
                self.disks = inventory(json.loads(command(["lsblk", "--json", "--bytes", "-o", "NAME,LABEL,TYPE,FSTYPE,MOUNTPOINTS,PATH,MAJ:MIN"])))
                self.disks_status = "available"
            except (OSError, ValueError, subprocess.SubprocessError):
                self.disks_status = "unavailable"
        try:
            rates = self.disk_activity.sample(Path("/proc/diskstats").read_text(), time.monotonic())
        except OSError:
            rates = {}
        disks = [{**disk, **rates.get(disk.get("deviceKey"), {"readBytesPerSecond": None, "writeBytesPerSecond": None, "busyPercent": None})} for disk in self.disks]
        try:
            processes = self.processes.sample(current[0])
        except (OSError, ValueError):
            processes = {"items": [], "total": 0, "unavailable": True}
        with self.lock:
            codex = dict(self.codex)
        extended = self.extended.sample()
        result = {"extended": extended, "sampledAt": int(time.time()), "processes": processes, "disks": disks, "disksStatus": self.disks_status, "codex": codex, "pc": socket.gethostname(), "cpu": cpu, "memory": memory(Path("/proc/meminfo").read_text()),
                  "disk": dict(zip(("total", "used", "free"), shutil.disk_usage("/"))),
                  "apps": [{"id": key, "label": value[0]} for key, value in self.apps.items()],
                  "volume": None, "muted": None, "gpu": None}
        try:
            percentages = re.findall(r"(\d+)%", command(["pactl", "get-sink-volume", "@DEFAULT_SINK@"]))
            if percentages:
                result["volume"] = round(sum(map(int, percentages)) / len(percentages))
            result["muted"] = command(["pactl", "get-sink-mute", "@DEFAULT_SINK@"]).endswith("yes")
        except (OSError, subprocess.SubprocessError):
            pass
        if shutil.which("nvidia-smi"):
            try:
                row = command(["nvidia-smi", "--query-gpu=name,utilization.gpu,temperature.gpu",
                               "--format=csv,noheader,nounits"]).splitlines()[0].rsplit(",", 2)
                result["gpu"] = {"name": row[0].strip(), "usage": float(row[1]), "temperature": float(row[2])}
            except (OSError, ValueError, IndexError, subprocess.SubprocessError):
                pass
        with self.lock:
            result["codex"] = dict(self.codex)
            result["media"] = dict(self.media_data)
            self.latest = result

    def loop(self):
        while not self.stop.is_set():
            try:
                self.sample()
            except (OSError, ValueError, KeyError):
                with self.lock:
                    self.latest = {}
            self.stop.wait(1)

    def codex_loop(self):
        while not self.stop.is_set():
            result = read_usage(self.stop)
            with self.lock:
                if result.get("status") == "unavailable" and self.codex.get("status") in ("available", "stale"):
                    result = {**self.codex, "status": "stale"}
                self.codex = result
                if self.latest:
                    self.latest["codex"] = dict(result)
            self.codex_wake.wait(60)
            self.codex_wake.clear()

    def media_loop(self):
        while not self.stop.is_set():
            try:
                result = self.media.sample()
            except (OSError, ValueError, TypeError, subprocess.SubprocessError):
                result = {"status": "unavailable", "players": [], "streams": [], "streamsStatus": "unavailable"}
            with self.lock:
                self.media_data = result
                if self.latest:
                    self.latest["media"] = dict(result)
            self.media_wake.wait(2)
            self.media_wake.clear()

    def status(self):
        with self.lock:
            return dict(self.latest)

    def act(self, data):
        action = data.get("action")
        if action in ("audio_output", "system"):
            self.extended.act(data)
        elif action == "volume" and type(data.get("value")) is int and 0 <= data["value"] <= 100:
            command(["pactl", "set-sink-volume", "@DEFAULT_SINK@", f"{data['value']}%"])
        elif action == "refresh_codex":
            self.codex_wake.set()
        elif action == "terminate_process":
            self.processes.terminate(data.get("pid"), data.get("startTicks"))
        elif action == "select_player":
            self.media.select(data.get("player"))
            self.media_wake.set()
        elif action == "media":
            self.media.control(data.get("player"), data.get("command"))
            self.media_wake.set()
        elif action == "stream_volume":
            self.media.stream_volume(data.get("id"), data.get("key"), data.get("value"))
            self.media_wake.set()
        elif action == "mute":
            command(["pactl", "set-sink-mute", "@DEFAULT_SINK@", "toggle"])
        elif action == "launch" and data.get("app") in self.apps:
            shortcut = data["app"]
            argv = [self.apps[shortcut][1]]
            if shortcut in self.WEB_SHORTCUTS:
                argv.append(self.WEB_SHORTCUTS[shortcut][1])
            subprocess.Popen(argv, stdin=subprocess.DEVNULL,
                             stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, start_new_session=True)
        else:
            raise ValueError("Unsupported action")


class Handler(BaseHTTPRequestHandler):
    server_version = "SonFireControl/0.3"

    def log_message(self, *args):
        pass  # No request headers, token, or command parameters in logs.

    def reply(self, status, body):
        payload = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        try:
            self.wfile.write(payload)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def authorized(self):
        expected = "Bearer " + self.server.token
        if not hmac.compare_digest(self.headers.get("Authorization", "").encode(), expected.encode()):
            self.reply(401, {"error": "unauthorized"})
            return False
        return True

    def do_GET(self):
        if not self.authorized():
            return
        if self.path != "/v1/status":
            self.reply(404, {"error": "not_found"})
            return
        data = self.server.desktop.status()
        self.reply(200 if data else 503, data or {"error": "not_ready"})

    def do_POST(self):
        if not self.authorized():
            return
        if self.path != "/v1/action":
            self.reply(404, {"error": "not_found"})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 1 <= length <= 1024 or self.headers.get("Transfer-Encoding"):
                raise ValueError()
            data = json.loads(self.rfile.read(length))
            if not isinstance(data, dict):
                raise ValueError()
            # Serialize mutations; requests cannot launch a shell or supply argv.
            with self.server.action_lock:
                self.server.desktop.act(data)
            self.reply(200, {"ok": True})
        except ProcessChanged:
            self.reply(409, {"error": "process_changed"})
        except (ValueError, TypeError):
            self.reply(400, {"error": "invalid_action"})
        except (OSError, subprocess.SubprocessError):
            self.reply(503, {"error": "command_unavailable"})

    def setup(self):
        super().setup()
        self.connection.settimeout(5)


class LocalServer(ThreadingHTTPServer):
    daemon_threads = True

    def get_request(self):
        # TLS handshake only after accepting; never let a stalled handshake block the accept loop indefinitely.
        connection, address = super().get_request()
        connection.settimeout(5)
        try:
            return self.tls.wrap_socket(connection, server_side=True), address
        except Exception:
            connection.close()
            raise


def identity(directory):
    directory.mkdir(parents=True, exist_ok=True, mode=0o700)
    directory.chmod(0o700)
    key, cert = directory / "key.pem", directory / "cert.pem"
    if not key.exists() or not cert.exists():
        subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "365",
                        "-keyout", str(key), "-out", str(cert), "-subj", "/CN=SonFire Control",
                        "-addext", "subjectAltName=IP:127.0.0.1,DNS:localhost"], check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    key.chmod(0o600)
    return key, cert


def usb_device(serial=None):
    lines = command(["adb", "devices", "-l"]).splitlines()[1:]
    authorized = [line for line in lines if len(line.split()) > 1 and line.split()[1] == "device"]
    if serial:
        if serial not in [line.split()[0] for line in authorized]:
            raise ValueError("Appareil ADB absent ou non autorisé.")
        return serial
    devices = [line.split()[0] for line in authorized if "usb:" in line]
    if len(devices) != 1:
        raise ValueError("Branchez et autorisez un seul téléphone USB, ou utilisez --serial.")
    return devices[0]



class UsbConnection:
    """Reconcile the selected authorized ADB device without replacing a foreign reverse mapping."""
    def __init__(self, port, token, certificate, preferred=None):
        self.port = port
        self.token = token
        self.certificate = certificate
        self.preferred = preferred
        self.serial = None
        self.connected = False
        self.owned = False

    def reconcile(self, force=False):
        try:
            serial = usb_device(self.preferred)
            port = f"tcp:{self.port}"
            mappings = command(["adb", "-s", serial, "reverse", "--list"])
            entries = [line.split()[-2:] for line in mappings.splitlines()]
            matching = [entry for entry in entries if len(entry) == 2 and entry[0] == port]
            if matching and matching != [[port, port]]:
                raise ValueError("Port already mapped")
            missing = not matching
            if missing:
                command(["adb", "-s", serial, "reverse", "--no-rebind", port, port])
                self.owned = True
            if force or missing or not self.connected or self.serial != serial:
                command(["adb", "-s", serial, "shell", "am", "start", "-n", "fr.sonfire.control/.MainActivity",
                         "--es", "token", self.token, "--es", "certificate", self.certificate,
                         "--ei", "port", str(self.port)])
            self.serial = serial
            if not self.connected:
                print("SonFire Control connecté via ADB.", flush=True)
            self.connected = True
            return True
        except (OSError, ValueError, subprocess.SubprocessError):
            if self.connected:
                print("USB indisponible ; attente de reconnexion, sans repli réseau.", flush=True)
            self.connected = False
            return False

    def close(self):
        if self.owned and self.serial:
            port = f"tcp:{self.port}"
            try:
                mappings = command(["adb", "-s", self.serial, "reverse", "--list"])
                if any(line.split()[-2:] == [port, port] for line in mappings.splitlines()):
                    command(["adb", "-s", self.serial, "reverse", "--remove", port])
            except (OSError, subprocess.SubprocessError):
                pass


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial")
    parser.add_argument("--background", action="store_true", help="Attendre et reconnecter le téléphone USB automatiquement")
    parser.add_argument("--port", type=int, default=18765)
    parser.add_argument("--diagnose", action="store_true", help="Afficher seulement les volumes et compteurs Codex, sans identifiants ni conversations")
    parser.add_argument("--check-media", action="store_true", help="Tester uniquement un lecteur MPRIS de fixture, sans toucher aux lecteurs personnels")
    parser.add_argument("--check-extended", action="store_true", help="Vérifier réseau, capteurs et sorties audio en lecture seule")
    args = parser.parse_args()
    if args.check_extended:
        reader = ExtendedControls(command)
        reader.sample()
        time.sleep(1)
        sample = reader.sample()
        print(json.dumps({"interfaces": len(sample["network"]), "sensors": len(sample["sensors"]), "outputs": len(sample["outputs"]), "ratesAvailable": any(row["download"] is not None for row in sample["network"])}))
        return 0
    if not 1024 <= args.port <= 65535:
        parser.error("Port attendu entre 1024 et 65535")
    if args.check_media:
        from check_media_fixture import check
        check()
        return 0
    os.umask(0o077)
    desktop = Desktop()
    if args.diagnose:
        desktop.sample()
        desktop.stop.wait(.2)
        desktop.sample()
        snapshot = desktop.status()
        media = desktop.media.sample()
        snapshot["media"] = media
        print(json.dumps({"disks": snapshot.get("disks"), "disksStatus": desktop.disks_status,
                          "processes": {"total": snapshot.get("processes", {}).get("total"), "listed": len(snapshot.get("processes", {}).get("items", [])), "pidfd": desktop.processes.control_supported},
                          "media": {"status": media["status"], "players": len(media["players"]), "streams": len(media["streams"])},
                          "statusBytes": len(json.dumps(snapshot).encode()), "codex": read_usage()}, ensure_ascii=False))
        return 0
    server = None
    serial = None
    connection = None
    codex_worker = None
    media_worker = None
    try:
        if not args.background:
            usb_device(args.serial)
        key, cert = identity(Path(__file__).parent / ".runtime")
        tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        tls.minimum_version = ssl.TLSVersion.TLSv1_2
        tls.load_cert_chain(cert, key)
        server = LocalServer(("127.0.0.1", args.port), Handler)
        server.tls, server.desktop = tls, desktop
        server.token = secrets.token_urlsafe(32)
        server.action_lock = threading.Lock()
        threading.Thread(target=desktop.loop, daemon=True).start()
        codex_worker = threading.Thread(target=desktop.codex_loop, daemon=True)
        codex_worker.start()
        media_worker = threading.Thread(target=desktop.media_loop, daemon=True)
        media_worker.start()
        threading.Thread(target=server.serve_forever, daemon=True).start()
        certificate = base64.b64encode(ssl.PEM_cert_to_DER_cert(cert.read_text())).decode()
        connection = UsbConnection(args.port, server.token, certificate, args.serial)
        if args.background:
            print("Agent TLS local actif ; reconnexion USB automatique.", flush=True)
            while not desktop.stop.is_set():
                connection.reconcile()
                desktop.stop.wait(3)
        else:
            connection.reconcile(force=True)
            print("Entrée : réappairer. Ctrl+C : arrêter.", flush=True)
            while True:
                try:
                    input()
                except EOFError:
                    desktop.stop.wait()
                connection.reconcile(force=True)
    except KeyboardInterrupt:
        print("\nAgent arrêté.")
    except (OSError, ValueError, subprocess.SubprocessError, ssl.SSLError):
        print("Connexion impossible : vérifier USB autorisé, application installée, OpenSSL et port disponible. Aucun repli Wi-Fi.")
        return 1
    finally:
        desktop.stop.set()
        desktop.codex_wake.set()
        desktop.media_wake.set()
        if codex_worker:
            codex_worker.join(timeout=2)
        if media_worker:
            media_worker.join(timeout=2)
        if server:
            server.shutdown()
            server.server_close()
        if connection:
            connection.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
