"""Local read-only telemetry and strictly enumerated desktop actions."""
import json
import time
from pathlib import Path


class ExtendedControls:
    def __init__(self, run):
        self.run = run
        self.previous = {}

    def network(self, text, now):
        result = []
        previous = {}
        for line in text.splitlines()[2:]:
            if ":" not in line:
                continue
            name, counters = line.split(":", 1)
            name = name.strip()
            if name == "lo":
                continue
            values = counters.split()
            received, sent = int(values[0]), int(values[8])
            old = self.previous.get(name)
            rates = (None, None)
            if old and now > old[0] and received >= old[1] and sent >= old[2]:
                elapsed = now - old[0]
                rates = (round((received - old[1]) / elapsed), round((sent - old[2]) / elapsed))
            result.append(dict(name=name, received=received, sent=sent, download=rates[0], upload=rates[1]))
            previous[name] = (now, received, sent)
        self.previous = previous
        return result

    @staticmethod
    def sensors(root=Path("/sys/class/hwmon")):
        result = []
        for device in sorted(root.glob("hwmon*")):
            try:
                chip = (device / "name").read_text().strip()
            except OSError:
                continue
            for kind, unit, divisor in (("temp", "°C", 1000), ("fan", "RPM", 1)):
                for source in sorted(device.glob(kind + "*_input")):
                    try:
                        value = int(source.read_text()) / divisor
                        if kind == "temp" and not -40 <= value <= 150:
                            continue
                        if kind == "fan" and value < 0:
                            continue
                        label_path = source.with_name(source.name.replace("_input", "_label"))
                        label = label_path.read_text().strip() if label_path.exists() else source.stem.replace("_input", "")
                        critical = None
                        limit = source.with_name(source.name.replace("_input", "_crit"))
                        if kind == "temp" and limit.exists():
                            try:
                                critical = int(limit.read_text()) / divisor
                            except (OSError, ValueError):
                                pass
                        result.append(dict(name=chip + " · " + label, value=value, unit=unit, critical=critical))
                    except (OSError, ValueError):
                        continue
        return result

    def outputs(self):
        rows = json.loads(self.run(["pactl", "-f", "json", "list", "sinks"]))
        default = self.run(["pactl", "get-default-sink"])
        return [dict(id=row["name"], name=row.get("description") or row["name"], selected=row["name"] == default) for row in rows]

    def sample(self):
        data = dict(network=[], sensors=[], outputs=[])
        try:
            data["network"] = self.network(Path("/proc/net/dev").read_text(), time.monotonic())
        except (OSError, ValueError, IndexError):
            pass
        data["sensors"] = self.sensors()
        try:
            data["outputs"] = self.outputs()
        except Exception:
            pass
        return data

    def act(self, data):
        if data.get("action") == "audio_output":
            output = data.get("output")
            if not isinstance(output, str) or output not in {row["id"] for row in self.outputs()}:
                raise ValueError("Output no longer available")
            # Move existing streams as well as changing the destination of future playback.
            streams = json.loads(self.run(["pactl", "-f", "json", "list", "sink-inputs"]))
            self.run(["pactl", "set-default-sink", output])
            for stream in streams:
                try:
                    index = int(stream["index"])
                    if index >= 0:
                        self.run(["pactl", "move-sink-input", str(index), output])
                except Exception as failure:
                    # A partial move must be reported so the user can retry.
                    raise OSError("Some audio streams could not be moved") from failure
        elif data.get("action") == "system" and data.get("confirmed") is True:
            commands = {"lock": ["loginctl", "lock-session"], "suspend": ["systemctl", "suspend"], "poweroff": ["systemctl", "poweroff"]}
            operation = data.get("operation")
            if operation not in commands:
                raise ValueError("Unsupported system command")
            self.run(commands[operation])
        else:
            raise ValueError("Unsupported action")
