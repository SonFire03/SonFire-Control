"""MPRIS and per-stream audio controls through fixed, validated argv."""
import json
import os
import re
import secrets
import shutil
import subprocess
import threading


def run(args):
    return subprocess.run(args, capture_output=True, text=True, timeout=2, check=True,
                          env={**os.environ, 'LC_ALL': 'C'}).stdout.strip()


def player_id(value):
    if not isinstance(value, str) or not re.fullmatch(r'[A-Za-z_][A-Za-z0-9_.-]{0,127}', value):
        raise ValueError('Invalid player')
    return value


class MediaBridge:
    COMMANDS = {'play_pause': 'play-pause', 'next': 'next', 'previous': 'previous'}

    def __init__(self, runner=run):
        self.run = runner
        self.player_binary = shutil.which('playerctl')
        self.audio_binary = shutil.which('pactl')
        self.lock = threading.Lock()
        self.selected = None
        self.known_streams = {}

    def players(self):
        if not self.player_binary:
            return []
        try:
            lines = self.run([self.player_binary, '--list-all']).splitlines()
        except (OSError, subprocess.SubprocessError):
            return []
        return list(dict.fromkeys(line for line in lines if re.fullmatch(r'[A-Za-z_][A-Za-z0-9_.-]{0,127}', line)))[:8]

    def stream_rows(self):
        if not self.audio_binary:
            return []
        rows = json.loads(self.run([self.audio_binary, '--format=json', 'list', 'sink-inputs']))
        if not isinstance(rows, list):
            raise ValueError('Invalid audio inventory')
        return rows[:16]

    @staticmethod
    def fingerprint(row):
        properties = row.get('properties') or {}
        return (row.get('client'), properties.get('application.process.id'), properties.get('object.serial'), properties.get('application.name'))

    def sample(self):
        players = self.players()
        with self.lock:
            selected = self.selected if self.selected in players else next(iter(players), None)
            self.selected = selected
        result = {'status': 'available' if selected else ('no_player' if self.player_binary else 'not_installed'),
                  'players': players, 'selected': selected, 'playback': None, 'title': None, 'artist': None,
                  'streams': [], 'streamsStatus': 'available'}
        if selected:
            try:
                result['playback'] = self.run([self.player_binary, '--player', selected, 'status'])
                for field in ('title', 'artist'):
                    try:
                        result[field] = self.run([self.player_binary, '--player', selected, 'metadata', field])[:160]
                    except (OSError, subprocess.SubprocessError):
                        pass
            except (OSError, subprocess.SubprocessError):
                result['status'] = 'unavailable'
        try:
            rows = self.stream_rows()
            current = {}
            with self.lock:
                for row in rows:
                    index = row.get('index')
                    if type(index) is not int or index < 0:
                        continue
                    fingerprint = self.fingerprint(row)
                    previous = self.known_streams.get(index)
                    key = previous[1] if previous and previous[0] == fingerprint else secrets.token_hex(16)
                    current[index] = (fingerprint, key)
                    volumes = []
                    for channel in (row.get('volume') or {}).values():
                        percent = channel.get('value_percent', '')
                        if re.fullmatch(r'\d+%', percent):
                            volumes.append(int(percent[:-1]))
                    name = str((row.get('properties') or {}).get('application.name') or 'Audio')[:64]
                    result['streams'].append({'id': index, 'key': key, 'name': name,
                                              'volume': round(sum(volumes) / len(volumes)) if volumes else None})
                self.known_streams = current
        except (OSError, ValueError, TypeError, subprocess.SubprocessError):
            result['streamsStatus'] = 'unavailable'
        return result

    def select(self, player):
        player = player_id(player)
        if player not in self.players():
            raise ValueError('Player disappeared')
        with self.lock:
            self.selected = player

    def control(self, player, action):
        player = player_id(player)
        if action not in self.COMMANDS or player not in self.players():
            raise ValueError('Unsupported player action')
        self.run([self.player_binary, '--player', player, self.COMMANDS[action]])

    def stream_volume(self, index, key, value):
        if type(index) is not int or index < 0 or type(value) is not int or not 0 <= value <= 100 or not isinstance(key, str):
            raise ValueError('Invalid stream volume')
        with self.lock:
            known = self.known_streams.get(index)
        if known is None or not secrets.compare_digest(known[1], key):
            raise ValueError('Stale stream')
        current = next((row for row in self.stream_rows() if row.get('index') == index), None)
        if current is None or self.fingerprint(current) != known[0]:
            raise ValueError('Stream changed')
        self.run([self.audio_binary, 'set-sink-input-volume', str(index), f'{value}%'])
