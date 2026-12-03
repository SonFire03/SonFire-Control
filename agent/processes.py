"""User-owned processes only; stable pidfd identity for graceful termination."""
import os
from pathlib import Path
import signal


class ProcessChanged(ValueError):
    pass


def parse_stat(text, page_size):
    opening, closing = text.index('('), text.rindex(')')
    fields = text[closing + 1:].split()
    return {"pid": int(text[:opening].strip()), "name": text[opening + 1:closing][:64],
            "parent": int(fields[1]), "ticks": int(fields[11]) + int(fields[12]),
            "startTicks": int(fields[19]), "rss": max(0, int(fields[21])) * page_size}


class ProcessMonitor:
    CRITICAL = {"systemd", "gnome-shell", "plasmashell", "kwin_wayland", "kwin_x11", "Xorg", "Xwayland",
                "dbus-daemon", "dbus-broker", "pipewire", "pipewire-pulse", "wireplumber", "pulseaudio"}

    def __init__(self, root=Path('/proc')):
        self.root = root
        self.uid = os.getuid()
        self.page_size = os.sysconf('SC_PAGE_SIZE')
        self.previous = {}
        self.previous_total = None
        self.protected = {1, os.getpid()}
        current = os.getpid()
        for _ in range(64):
            try:
                current = self.read(current)['parent']
            except (OSError, ValueError, IndexError):
                break
            if current <= 1 or current in self.protected:
                break
            self.protected.add(current)

    @property
    def control_supported(self):
        return hasattr(os, 'pidfd_open') and hasattr(signal, 'pidfd_send_signal')

    def read(self, pid):
        directory = self.root / str(pid)
        if directory.stat().st_uid != self.uid:
            raise PermissionError('Other user')
        return parse_stat((directory/'stat').read_text(), self.page_size)

    def closable(self, process):
        return self.control_supported and process['pid'] > 1 and process['pid'] not in self.protected and process['name'] not in self.CRITICAL

    def sample(self, total_ticks):
        elapsed = total_ticks - self.previous_total if self.previous_total is not None else 0
        current, result = {}, []
        for directory in self.root.iterdir():
            if not directory.name.isdigit():
                continue
            try:
                process = self.read(int(directory.name))
            except (OSError, ValueError, IndexError):
                continue
            identity = (process['pid'], process['startTicks'])
            ticks = process['ticks']
            previous = self.previous.get(identity)
            current[identity] = ticks
            percent = round((ticks - previous) * 100 / elapsed, 2) if previous is not None and ticks >= previous and elapsed > 0 else None
            result.append({"pid": process['pid'], "name": process['name'], "startTicks": process['startTicks'],
                           "rss": process['rss'], "cpu": min(100, percent) if percent is not None else None,
                           "canClose": self.closable(process)})
        self.previous, self.previous_total = current, total_ticks
        # Include the heaviest CPU and memory users, not just the first numeric PIDs.
        by_cpu = sorted(result, key=lambda p: (-(p['cpu'] or 0), -p['rss'], p['pid']))
        by_ram = sorted(result, key=lambda p: (-p['rss'], p['pid']))
        selected = {p['pid']: p for p in by_cpu[:100] + by_ram[:100]}
        for process in by_cpu:
            if len(selected) >= 200:
                break
            selected.setdefault(process["pid"], process)
        return {"items": sorted(selected.values(), key=lambda p: (-(p['cpu'] or 0), -p['rss'])), "total": len(result)}

    def terminate(self, pid, start_ticks):
        if type(pid) is not int or type(start_ticks) is not int or pid <= 1 or start_ticks <= 0 or not self.control_supported:
            raise ValueError('Invalid process identity')
        try:
            fd = os.pidfd_open(pid, 0)
        except ProcessLookupError:
            raise ProcessChanged("Process disappeared") from None
        try:
            try:
                current = self.read(pid)
            except (FileNotFoundError, ProcessLookupError):
                raise ProcessChanged('Process disappeared') from None
            if current['startTicks'] != start_ticks:
                raise ProcessChanged('Process changed')
            if not self.closable(current):
                raise ValueError('Protected process')
            signal.pidfd_send_signal(fd, signal.SIGTERM, None, 0)
        finally:
            os.close(fd)
