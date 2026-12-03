import json
import os
from pathlib import Path
import signal
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
from disks import DiskActivity
from processes import parse_stat, ProcessMonitor, ProcessChanged
from media_controls import MediaBridge


def stat_line(pid=42, name='test (worker)', ticks=50, start=123, rss=2):
    fields = ['S'] + ['0'] * 30
    fields[1], fields[11], fields[12], fields[19], fields[21] = '2', str(ticks), '0', str(start), str(rss)
    return f'{pid} ({name}) ' + ' '.join(fields)


class ProcessTests(unittest.TestCase):
    def test_stat_parser_preserves_name_parentheses_and_real_memory(self):
        row = parse_stat(stat_line(), 4096)
        self.assertEqual('test (worker)', row['name'])
        self.assertEqual(123, row['startTicks'])
        self.assertEqual(8192, row['rss'])
        self.assertEqual(50, row['ticks'])

    def test_cpu_share_uses_machine_tick_delta_and_pid_identity(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root/'42').mkdir()
            file = root/'42/stat'
            file.write_text(stat_line())
            monitor = ProcessMonitor(root)
            self.assertIsNone(monitor.sample(1000)['items'][0]['cpu'])
            file.write_text(stat_line(ticks=75))
            self.assertEqual(12.5, monitor.sample(1200)['items'][0]['cpu'])
            file.write_text(stat_line(ticks=200, start=456))
            self.assertIsNone(monitor.sample(1400)['items'][0]['cpu'])

    def test_agent_ancestors_and_critical_desktop_processes_are_protected(self):
        monitor = ProcessMonitor()
        self.assertFalse(monitor.closable({'pid': os.getpid(), 'name': 'python3'}))
        self.assertFalse(monitor.closable({'pid': 1, 'name': 'systemd'}))
        self.assertFalse(monitor.closable({'pid': 999999, 'name': 'gnome-shell'}))
        with patch('processes.os.pidfd_open') as opening:
            for pid, start in ((True, 123), (0, 123), (42, 0), ('42', 123)):
                with self.assertRaises(ValueError):
                    monitor.terminate(pid, start)
            opening.assert_not_called()

    @unittest.skipUnless(hasattr(os, 'pidfd_open') and hasattr(signal, 'pidfd_send_signal'), 'pidfd unsupported')
    def test_only_our_controlled_child_is_signalled_and_wrong_identity_is_refused(self):
        child = subprocess.Popen([sys.executable, '-c', 'import time; time.sleep(30)'])
        try:
            monitor = ProcessMonitor()
            row = monitor.read(child.pid)
            with self.assertRaises(ProcessChanged):
                monitor.terminate(child.pid, row['startTicks'] + 1)
            self.assertIsNone(child.poll())
            monitor.terminate(child.pid, row['startTicks'])
            self.assertEqual(-signal.SIGTERM, child.wait(timeout=3))
        finally:
            if child.poll() is None:
                child.terminate()
                child.wait(timeout=3)


class ActivityTests(unittest.TestCase):
    def row(self, reads, writes, busy):
        return f'8 1 sda1 0 0 {reads} 0 0 0 {writes} 0 0 {busy} 0'

    def test_rates_use_elapsed_time_and_512_byte_accounting_sectors(self):
        activity = DiskActivity()
        self.assertIsNone(activity.sample(self.row(100, 200, 1000), 0)['8:1']['readBytesPerSecond'])
        values = activity.sample(self.row(120, 240, 1200), 2)['8:1']
        self.assertEqual(5120, values['readBytesPerSecond'])
        self.assertEqual(10240, values['writeBytesPerSecond'])
        self.assertEqual(10, values['busyPercent'])

    def test_counter_reset_or_missing_device_never_creates_negative_rates(self):
        activity = DiskActivity()
        activity.sample(self.row(100, 200, 1000), 0)
        self.assertIsNone(activity.sample(self.row(10, 20, 100), 1)['8:1']['busyPercent'])
        self.assertEqual({}, activity.sample('', 2))
        self.assertIsNone(activity.sample(self.row(10, 20, 100), 3)['8:1']['readBytesPerSecond'])

    def test_zero_io_is_a_real_zero_only_after_two_samples(self):
        activity = DiskActivity()
        activity.sample(self.row(1, 2, 3), 1)
        self.assertEqual(0, activity.sample(self.row(1, 2, 3), 2)['8:1']['readBytesPerSecond'])


class MediaTests(unittest.TestCase):
    def bridge(self):
        self.calls = []
        self.rows = [{'index': 12, 'client': 5, 'properties': {'application.name': 'Fixture', 'application.process.id': '42', 'object.serial': '100'},
                      'volume': {'mono': {'value_percent': '40%'}}}]
        self.player_list = 'fixture.instance42'
        def runner(args):
            self.calls.append(args)
            if args[-1] == '--list-all': return self.player_list
            if args[-1] == 'status': return 'Playing'
            if args[-2:] == ['metadata', 'title']: return 'Fixture track'
            if args[-2:] == ['metadata', 'artist']: return 'Fixture artist'
            if 'sink-inputs' in args: return json.dumps(self.rows)
            return ''
        bridge = MediaBridge(runner)
        bridge.player_binary, bridge.audio_binary = 'playerctl', 'pactl'
        return bridge

    def test_only_selected_existing_player_receives_fixed_media_commands(self):
        bridge = self.bridge()
        self.assertEqual('Fixture track', bridge.sample()['title'])
        bridge.control('fixture.instance42', 'play_pause')
        self.assertEqual(['playerctl', '--player', 'fixture.instance42', 'play-pause'], self.calls[-1])
        for player, action in (('fixture.instance42,all', 'next'), ('fixture.instance42', 'open'), (';whoami', 'play_pause')):
            with self.assertRaises(ValueError): bridge.control(player, action)
        self.player_list = ''
        with self.assertRaises(ValueError): bridge.control('fixture.instance42', 'next')

    def test_stream_volume_rechecks_identity_and_uses_fixed_arguments(self):
        bridge = self.bridge()
        stream = bridge.sample()['streams'][0]
        bridge.stream_volume(12, stream['key'], 60)
        self.assertEqual(['pactl', 'set-sink-input-volume', '12', '60%'], self.calls[-1])
        self.rows[0]['properties']['object.serial'] = '101'
        with self.assertRaises(ValueError): bridge.stream_volume(12, stream['key'], 70)
        self.assertNotIn(['pactl', 'set-sink-input-volume', '12', '70%'], self.calls)

    def test_invalid_stream_values_never_reach_audio_mutation(self):
        bridge = self.bridge()
        stream = bridge.sample()['streams'][0]
        for value in (-1, 101, True, '50;whoami'):
            with self.assertRaises(ValueError): bridge.stream_volume(12, stream['key'], value)
        with self.assertRaises(ValueError): bridge.stream_volume(12, 'wrong', 50)
        self.assertFalse(any('set-sink-input-volume' in args for args in self.calls))
