import subprocess
import unittest
from unittest.mock import patch
from agent import UsbConnection

class ReconnectionTests(unittest.TestCase):
    def connection(self):
        return UsbConnection(18765, 'fixture', 'fixture-cert', 'fixture-usb')

    @patch('agent.command')
    @patch('agent.usb_device', side_effect=ValueError('absent'))
    def test_absent_device_is_waited_for(self, device, command):
        self.assertFalse(self.connection().reconcile())
        command.assert_not_called()

    @patch('agent.usb_device', return_value='fixture-usb')
    @patch('agent.command')
    def test_connect_only_once_then_reconnect_after_mapping_loss(self, command, device):
        connection = self.connection()
        command.side_effect = ['', '', '', 'usb tcp:18765 tcp:18765', '', '', '']
        self.assertTrue(connection.reconcile())
        self.assertTrue(connection.reconcile())
        self.assertTrue(connection.reconcile())
        starts = [call.args[0] for call in command.call_args_list if 'start' in call.args[0]]
        self.assertEqual(2, len(starts))
        device.assert_called_with('fixture-usb')

    @patch('agent.usb_device', return_value='fixture-usb')
    @patch('agent.command', return_value='usb tcp:18765 tcp:9999')
    def test_foreign_mapping_is_not_replaced(self, command, device):
        self.assertFalse(self.connection().reconcile())
        self.assertEqual(1, command.call_count)

    @patch('agent.usb_device', return_value='fixture-usb')
    @patch('agent.command')
    def test_failed_pairing_retries_without_recreating_mapping(self, command, device):
        connection = self.connection()
        command.side_effect = ['usb tcp:18765 tcp:18765', subprocess.CalledProcessError(1, 'adb'),
                               'usb tcp:18765 tcp:18765', 'ok']
        self.assertFalse(connection.reconcile())
        self.assertTrue(connection.reconcile())
        self.assertEqual(4, command.call_count)

    @patch('agent.command', return_value='usb tcp:18765 tcp:9999')
    def test_cleanup_preserves_changed_mapping(self, command):
        connection = self.connection()
        connection.owned = True
        connection.serial = 'fixture-usb'
        connection.close()
        self.assertEqual(1, command.call_count)


class DeviceSelectionTests(unittest.TestCase):
    @patch('agent.command')
    def test_wireless_requires_explicit_authorized_serial(self, command):
        from agent import usb_device
        command.return_value = "List of devices attached\n192.168.1.22:42893 device product:tablet\nusb-phone device usb:2-1\n"
        self.assertEqual("usb-phone", usb_device())
        self.assertEqual("192.168.1.22:42893", usb_device("192.168.1.22:42893"))

    @patch('agent.command')
    def test_rejects_unavailable_or_unauthorized_target(self, command):
        from agent import usb_device
        command.return_value = "List of devices attached\n192.168.1.22:42893 unauthorized\n"
        with self.assertRaises(ValueError):
            usb_device("192.168.1.22:42893")
        with self.assertRaises(ValueError):
            usb_device()
