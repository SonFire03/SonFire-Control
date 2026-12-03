import io
import json
import threading
import unittest
from types import SimpleNamespace
from unittest.mock import Mock, patch
from agent import cpu_ticks, cpu_percent, memory, Desktop, Handler


class MetricsTests(unittest.TestCase):
    def test_cpu_does_not_count_guest_twice(self):
        self.assertEqual((200, 105), cpu_ticks("cpu 50 10 20 100 5 5 5 5 50 10\ncpu0 1 2 3 4"))

    def test_cpu_uses_elapsed_counters_not_load_average(self):
        self.assertIsNone(cpu_percent(None, (100, 60)))
        self.assertEqual(75, cpu_percent((100, 60), (200, 85)))
        self.assertIsNone(cpu_percent((100, 60), (100, 60)))

    def test_memory_counts_available_cache_as_available(self):
        self.assertEqual({"total": 102400, "used": 61440}, memory("MemTotal: 100 kB\nMemFree: 10 kB\nMemAvailable: 40 kB"))


class CommandTests(unittest.TestCase):
    def desktop(self):
        desktop = Desktop.__new__(Desktop)
        desktop.apps = {"browser": ("Firefox", "/usr/bin/firefox")}
        return desktop

    @patch("agent.command")
    def test_volume_has_structured_arguments_and_bounds(self, command):
        desktop = self.desktop()
        desktop.act({"action": "volume", "value": 42})
        command.assert_called_once_with(["pactl", "set-sink-volume", "@DEFAULT_SINK@", "42%"])
        for value in (-1, 101, True, "50; rm -rf /", 1.5):
            with self.assertRaises(ValueError):
                desktop.act({"action": "volume", "value": value})
        self.assertEqual(1, command.call_count)

    @patch("agent.subprocess.Popen")
    def test_only_known_detected_apps_can_be_launched(self, popen):
        desktop = self.desktop()
        for data in ({"action": "shell", "value": "whoami"}, {"action": "launch", "app": "/bin/sh"},
                     {"action": "launch", "app": "browser;whoami"}):
            with self.assertRaises(ValueError):
                desktop.act(data)
        popen.assert_not_called()
        desktop.act({"action": "launch", "app": "browser", "args": ["--private"]})
        self.assertEqual(["/usr/bin/firefox"], popen.call_args.args[0])
        self.assertNotIn("shell", popen.call_args.kwargs)


class ShortcutTests(unittest.TestCase):
    @patch("agent.subprocess.Popen")
    def test_web_destinations_are_fixed_and_external_arguments_ignored(self, popen):
        desktop = Desktop.__new__(Desktop)
        desktop.apps = {"github": ("GitHub", "/fixture/xdg-open"), "youtube": ("YouTube", "/fixture/xdg-open"), "terminal": ("Terminal", "/fixture/terminal")}
        for app, expected in (("github", "https://github.com/"), ("youtube", "https://www.youtube.com/")):
            desktop.act({"action": "launch", "app": app, "url": "https://attacker.invalid/", "args": ["--command", "bad"]})
            self.assertEqual(["/fixture/xdg-open", expected], popen.call_args.args[0])
        desktop.act({"action": "launch", "app": "terminal", "args": ["-e", "bad"]})
        self.assertEqual(["/fixture/terminal"], popen.call_args.args[0])
        with self.assertRaises(ValueError):
            desktop.act({"action": "launch", "app": "https://github.com/;bad"})

    @patch("agent.shutil.which")
    def test_chrome_is_detected_for_browser_shortcut(self, which):
        which.side_effect = lambda name: "/fixture/google-chrome" if name == "google-chrome" else None
        self.assertEqual(("Chrome", "/fixture/google-chrome"), Desktop().apps["browser"])

    @patch("agent.shutil.which", return_value=None)
    def test_missing_programs_are_not_exposed(self, which):
        self.assertEqual({}, Desktop().apps)

    @patch("agent.shutil.which")
    def test_terminal_and_url_opener_are_detected(self, which):
        which.side_effect = lambda name: {"kgx": "/fixture/kgx", "xdg-open": "/fixture/xdg-open"}.get(name)
        desktop = Desktop()
        self.assertEqual(("Terminal", "/fixture/kgx"), desktop.apps["terminal"])
        self.assertEqual({"terminal", "github", "youtube"}, set(desktop.apps))


class ProtocolTests(unittest.TestCase):
    def handler(self, body=b"", token="Bearer fixture-token"):
        handler = Handler.__new__(Handler)
        handler.server = SimpleNamespace(token="fixture-token", desktop=SimpleNamespace(act=Mock(), status=lambda: {"pc": "fixture"}), action_lock=threading.Lock())
        handler.headers = {"Authorization": token, "Content-Length": str(len(body))}
        handler.rfile = io.BytesIO(body)
        handler.path = "/v1/action"
        handler.reply = Mock()
        return handler

    def test_no_command_runs_without_valid_authentication(self):
        for token in ("", "Bearer wrong", "Bearer évil"):
            handler = self.handler(b'{"action":"mute"}', token)
            handler.do_POST()
            self.assertEqual(401, handler.reply.call_args.args[0])
            handler.server.desktop.act.assert_not_called()

    def test_bad_json_oversize_and_lists_are_rejected(self):
        for body in (b"{}" * 600, b"not-json", b"[]", b""):
            handler = self.handler(body)
            handler.do_POST()
            self.assertEqual(400, handler.reply.call_args.args[0])
            handler.server.desktop.act.assert_not_called()

    def test_no_mutation_route_on_get_and_unknown_paths(self):
        handler = self.handler()
        handler.do_GET()
        self.assertEqual(404, handler.reply.call_args.args[0])
        handler.server.desktop.act.assert_not_called()

    def test_only_authenticated_valid_action_reaches_backend(self):
        handler = self.handler(json.dumps({"action": "mute"}).encode())
        handler.do_POST()
        handler.server.desktop.act.assert_called_once_with({"action": "mute"})
        self.assertEqual(200, handler.reply.call_args.args[0])


if __name__ == "__main__":
    unittest.main()
