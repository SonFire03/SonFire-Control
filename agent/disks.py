"""Mounted local filesystems, excluding loop devices, EFI and duplicate mounts."""
from pathlib import PurePosixPath
import shutil


def inventory(tree, usage=shutil.disk_usage):
    candidates = []

    def visit(rows):
        for row in rows:
            if row.get("type") not in ("loop", "rom", "zram"):
                mounts = row.get("mountpoints") or []
                if isinstance(mounts, str):
                    mounts = [mounts]
                mounts = [path for path in mounts if isinstance(path, str) and path.startswith("/")
                          and path not in ("/boot", "/boot/efi")
                          and not path.startswith(("/snap/", "/var/lib/docker/", "/proc/", "/sys/", "/dev/"))]
                if mounts and row.get("fstype") and row.get("path", "").startswith("/dev/"):
                    mount = min(mounts, key=lambda path: (path != "/", len(path), path))
                    candidates.append((row, mount))
            visit(row.get("children") or [])

    visit(tree.get("blockdevices") or [])
    result, seen = [], set()
    for row, mount in sorted(candidates, key=lambda item: (item[1] != "/", item[1])):
        device = row["path"]
        if device in seen:
            continue
        seen.add(device)
        entry = {"id": device, "deviceKey": row.get("maj:min"), "name": str(row.get("label") or ("Système" if mount == "/" else PurePosixPath(mount).name))[:80],
                 "mount": mount, "filesystem": row["fstype"], "system": mount == "/", "total": None, "used": None, "free": None}
        try:
            values = usage(mount)
            entry.update(total=values.total, used=values.used, free=values.free)
        except OSError:
            pass  # A removed or inaccessible disk must not invalidate all other metrics.
        result.append(entry)
    return result


class DiskActivity:
    def __init__(self):
        self.previous = {}
        self.time = None

    def sample(self, text, now):
        elapsed = now - self.time if self.time is not None else 0
        current, result = {}, {}
        for line in text.splitlines():
            fields = line.split()
            if len(fields) < 14:
                continue
            try:
                key = fields[0] + ':' + fields[1]
                counters = (int(fields[5]), int(fields[9]), int(fields[12]))
            except ValueError:
                continue
            current[key] = counters
            old = self.previous.get(key)
            values = {"readBytesPerSecond": None, "writeBytesPerSecond": None, "busyPercent": None}
            if old is not None and elapsed > 0 and all(new >= before for new, before in zip(counters, old)):
                # Linux block accounting sectors are always 512 bytes, independent of hardware sector size.
                values = {"readBytesPerSecond": round((counters[0] - old[0]) * 512 / elapsed),
                          "writeBytesPerSecond": round((counters[1] - old[1]) * 512 / elapsed),
                          "busyPercent": round(min(100, (counters[2] - old[2]) / (elapsed * 10)), 1)}
            result[key] = values
        self.previous, self.time = current, now
        return result
