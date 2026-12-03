import unittest
from unittest.mock import Mock
from extended_controls import ExtendedControls


class ExtendedTest(unittest.TestCase):
    def test_network_requires_two_samples_and_handles_counter_reset(self):
        reader = ExtendedControls(Mock())
        def sample(rx, tx):
            return "header\nheader\neth0: " + str(rx) + " 0 0 0 0 0 0 0 " + str(tx) + " 0\n"
        self.assertIsNone(reader.network(sample(100, 50), 1)[0]["download"])
        self.assertEqual(100, reader.network(sample(300, 90), 3)[0]["download"])
        self.assertIsNone(reader.network(sample(10, 5), 4)[0]["download"])

    def test_system_requires_confirmation_and_fixed_operation(self):
        runner = Mock()
        controls = ExtendedControls(runner)
        for operation in ("lock;echo test", "", "reboot"):
            with self.assertRaises(ValueError):
                controls.act(dict(action="system", operation=operation, confirmed=True))
        with self.assertRaises(ValueError):
            controls.act(dict(action="system", operation="poweroff"))
        runner.assert_not_called()
        controls.act(dict(action="system", operation="suspend", confirmed=True))
        runner.assert_called_once_with(["systemctl", "suspend"])

    def test_unavailable_audio_output_never_mutates(self):
        runner = Mock(side_effect=['[{"name":"sink.test","description":"Test"}]', "sink.test"])
        controls = ExtendedControls(runner)
        with self.assertRaises(ValueError):
            controls.act(dict(action="audio_output", output="sink.foreign"))
        self.assertEqual(2, runner.call_count)
