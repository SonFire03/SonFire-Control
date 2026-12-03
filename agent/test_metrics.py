from collections import namedtuple
from pathlib import Path
import json
import tempfile
import threading
import time
import unittest
from unittest.mock import patch
from disks import inventory
from codex_usage import public_usage, rpc_read, read_usage

Usage = namedtuple('Usage', 'total used free')


class DiskTests(unittest.TestCase):
    def row(self, device, mount, label=None, kind='part'):
        return {'path': device, 'mountpoints': mount, 'label': label, 'fstype': 'ntfs', 'type': kind}

    def test_root_and_three_volumes_without_efi_snap_or_duplicate_mounts(self):
        rows = [self.row('/dev/root', ['/project', '/'], 'System'), self.row('/dev/efi', ['/boot/efi']),
                self.row('/dev/loop0', ['/snap/demo/1'], kind='loop')]
        rows += [self.row('/dev/disk'+str(i), ['/media/user/Disk '+str(i)], 'Disk '+str(i)) for i in range(1, 4)]
        rows += [self.row('/dev/root', ['/project'])]
        result = inventory({'blockdevices': [{'type': 'disk', 'children': rows}]}, lambda p: Usage(100, 40, 60))
        self.assertEqual(4, len(result))
        self.assertEqual('/', result[0]['mount'])
        self.assertTrue(result[0]['system'])
        self.assertEqual(['Disk 1', 'Disk 2', 'Disk 3'], [r['name'] for r in result[1:]])
        self.assertTrue(all(r['total'] == 100 for r in result))

    def test_unmounted_volumes_are_not_auto_mounted_or_assigned_fake_usage(self):
        result = inventory({'blockdevices': [self.row('/dev/a', []), self.row('/dev/b', [None])]}, lambda p: self.fail())
        self.assertEqual([], result)

    def test_disappearing_volume_does_not_hide_other_disks(self):
        def usage(path):
            if path == '/media/missing':
                raise OSError()
            return Usage(100, 20, 80)
        result = inventory({'blockdevices': [self.row('/dev/a', ['/']), self.row('/dev/b', ['/media/missing'])]}, usage)
        self.assertEqual(100, result[0]['total'])
        self.assertIsNone(result[1]['total'])
        self.assertIsNone(result[1]['free'])


class CodexTests(unittest.TestCase):
    def test_multibucket_response_is_not_double_counted_and_secrets_are_dropped(self):
        bucket = {'limitId': 'codex', 'email': 'private@example.test', 'credits': {'token': 'DO_NOT_RELAY'},
                  'primary': {'usedPercent': 12.5, 'windowDurationMins': 300, 'resetsAt': 2000},
                  'secondary': {'usedPercent': 18, 'windowDurationMins': 10080, 'resetsAt': 3000}}
        result = public_usage({'rateLimits': bucket, 'rateLimitsByLimitId': {'codex': bucket}, 'auth_token': 'DO_NOT_RELAY'},
                              {'summary': {'lifetimeTokens': 1000, 'email': 'private@example.test'}}, 100)
        self.assertEqual(2, len(result['windows']))
        self.assertEqual(12.5, result['windows'][0]['usedPercent'])
        self.assertEqual(1000, result['lifetimeTokens'])
        self.assertNotIn('private@example', json.dumps(result))
        self.assertNotIn('DO_NOT_RELAY', json.dumps(result))

    def test_nullable_metrics_stay_unknown_instead_of_zero(self):
        result = public_usage({'rateLimits': {'primary': None, 'secondary': None}}, {'summary': None, 'dailyUsageBuckets': None}, 100)
        self.assertEqual('unavailable', result['status'])
        self.assertIsNone(result['lifetimeTokens'])
        self.assertIsNone(result['latestTokens'])
        self.assertEqual([], result['windows'])

    def test_latest_reported_day_is_not_relabelled_today(self):
        result = public_usage({}, {'dailyUsageBuckets': [
            {'startDate': '2026-11-05', 'tokens': 12}, {'startDate': '2026-11-06', 'tokens': 34},
            {'startDate': 'invalid', 'tokens': 99}, {'startDate': '2026-11-07', 'tokens': -5}]}, 200)
        self.assertEqual('2026-11-06', result['latestDate'])
        self.assertEqual(34, result['latestTokens'])
        self.assertEqual([12, 34], [row['tokens'] for row in result['daily']])

    def test_daily_keeps_reported_zero_and_leaves_gap(self):
        result = public_usage({}, {'dailyUsageBuckets': [
            {'startDate': '2026-11-05', 'tokens': 10},
            {'startDate': '2026-11-07', 'tokens': 0}]}, 100)
        self.assertEqual([{'date': '2026-11-05', 'tokens': 10}, {'date': '2026-11-07', 'tokens': 0}], result['daily'])

    def test_bad_percentages_are_not_turned_into_a_fake_quota(self):
        for used in (None, '50', True, -1, float('nan'), float('inf')):
            result = public_usage({'rateLimits': {'primary': {'usedPercent': used}}}, {}, 100)
            self.assertEqual([], result['windows'])

    @patch('codex_usage.shutil.which', return_value=None)
    def test_missing_codex_is_explicit(self, _):
        self.assertEqual('not_installed', read_usage()['status'])

    def test_rpc_only_reads_account_usage_and_never_starts_a_turn(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            trace, script = root/'methods.jsonl', root/'codex-fixture'
            script.write_text('#!/usr/bin/env python3\nimport sys,json\n'
                'for line in sys.stdin:\n'
                ' m=json.loads(line)\n'
                f' with open({str(trace)!r},"a") as f: f.write(json.dumps(m["method"])+"\\n")\n'
                ' if "id" in m:\n'
                '  result={"summary":{"lifetimeTokens":123}} if m["id"]==2 else {}\n'
                '  print(json.dumps({"id":m["id"],"result":result}),flush=True)\n')
            script.chmod(0o700)
            _, usage = rpc_read(str(script), timeout=3)
            self.assertEqual(123, usage['summary']['lifetimeTokens'])
            self.assertEqual(['initialize', 'initialized', 'account/rateLimits/read', 'account/usage/read'],
                             [json.loads(line) for line in trace.read_text().splitlines()])

    def test_rpc_timeout_is_bounded_and_process_is_reaped(self):
        with tempfile.TemporaryDirectory() as directory:
            script = Path(directory)/'codex-fixture'
            script.write_text('#!/usr/bin/env python3\nimport time\ntime.sleep(30)\n')
            script.chmod(0o700)
            started = time.monotonic()
            self.assertEqual(({}, {}), rpc_read(str(script), timeout=.2))
            self.assertLess(time.monotonic()-started, 2)
