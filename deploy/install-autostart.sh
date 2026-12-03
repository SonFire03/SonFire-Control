#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
export SONFIRE_CONTROL_ROOT="$PWD"
if [ "${1:-}" = "--status" ]; then
    systemctl --user show sonfire-control.service -p ActiveState -p SubState -p MainPID -p NRestarts -p ExecMainStatus -p UnitFileState
    journalctl --user -u sonfire-control.service -n 5 --no-pager -o cat
    exit 0
fi
command -v systemctl >/dev/null
command -v adb >/dev/null
command -v openssl >/dev/null
python3 - <<'PY'
import os, pathlib, shutil, subprocess
root = pathlib.Path(os.environ['SONFIRE_CONTROL_ROOT'])
result = subprocess.run(['adb', 'devices', '-l'], capture_output=True, text=True, check=True)
devices = [row.split()[0] for row in result.stdout.splitlines()[1:] if 'usb:' in row and len(row.split()) > 1 and row.split()[1] == 'device']
if len(devices) != 1:
    raise SystemExit('Branchez et autorisez un seul téléphone USB pour enregistrer son identifiant.')
serial = devices[0]
if not serial.isalnum():
    raise SystemExit('Identifiant USB non pris en charge par cet installateur.')
def quote(value):
    return '"' + str(value).replace('\\', '\\\\').replace('"', '\\"').replace('%', '%%') + '"'
unit = pathlib.Path.home() / '.config/systemd/user/sonfire-control.service'
unit.parent.mkdir(parents=True, exist_ok=True)
path = ':'.join(dict.fromkeys([str(pathlib.Path.home() / '.npm-global/bin'), str(pathlib.Path.home() / '.local/bin')] + [entry for entry in os.environ.get('PATH', '/usr/local/bin:/usr/bin:/bin').split(':') if entry and '/.codex/tmp/' not in entry and '/.codex/packages/' not in entry]))
content = f'''[Unit]
Description=SonFire Control - agent USB personnel
After=graphical-session.target
StartLimitIntervalSec=0

[Service]
Type=simple
WorkingDirectory={str(root).replace(chr(37), chr(37) * 2).replace(chr(32), chr(92) + "x20")}
ExecStart={quote(shutil.which('python3'))} -u {quote(root / 'agent/agent.py')} --background --serial {serial}
Environment={quote('PATH=' + path)}
Restart=always
RestartSec=5
UMask=0077
TimeoutStopSec=10

[Install]
WantedBy=default.target
'''
if unit.exists() and unit.read_text() != content:
    unit.with_suffix('.service.previous').write_text(unit.read_text())
unit.write_text(content)
unit.chmod(0o600)
subprocess.run(['systemctl', '--user', 'daemon-reload'], check=True)
subprocess.run(['systemctl', '--user', 'enable', 'sonfire-control.service'], check=True)
result = subprocess.run(['systemctl', '--user', 'restart', 'sonfire-control.service'])
if result.returncode:
    subprocess.run(['systemctl', '--user', 'status', '--no-pager', 'sonfire-control.service'])
    raise SystemExit(result.returncode)
subprocess.run(['systemctl', '--user', 'is-enabled', 'sonfire-control.service'], check=True)
subprocess.run(['systemctl', '--user', 'is-active', 'sonfire-control.service'], check=True)
print('Démarrage automatique installé pour ce téléphone USB.')
PY
