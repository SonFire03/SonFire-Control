"""Optional real MPRIS integration check; never commands an existing personal player."""
import os
from pathlib import Path
import subprocess
import sys
import time


def serve(name):
    import dbus
    import dbus.service
    from dbus.mainloop.glib import DBusGMainLoop
    from gi.repository import GLib
    DBusGMainLoop(set_as_default=True)
    bus = dbus.SessionBus()
    owner = dbus.service.BusName('org.mpris.MediaPlayer2.' + name, bus=bus, do_not_queue=True)

    class Fixture(dbus.service.Object):
        def __init__(self):
            super().__init__(owner, '/org/mpris/MediaPlayer2')
            self.playing, self.track = True, 1

        def properties(self, interface):
            if interface == 'org.mpris.MediaPlayer2':
                return {'Identity': 'SonFire Test Fixture', 'CanQuit': False, 'CanRaise': False,
                        'HasTrackList': False, 'SupportedUriSchemes': dbus.Array([], signature='s'),
                        'SupportedMimeTypes': dbus.Array([], signature='s')}
            return {'PlaybackStatus': 'Playing' if self.playing else 'Paused', 'Rate': 1.0,
                    'MinimumRate': 1.0, 'MaximumRate': 1.0, 'Volume': 1.0, 'Position': dbus.Int64(0),
                    'CanControl': True, 'CanPlay': True, 'CanPause': True, 'CanGoNext': True, 'CanGoPrevious': True, 'CanSeek': False,
                    'Metadata': dbus.Dictionary({'mpris:trackid': dbus.ObjectPath('/fixture/track' + str(self.track)),
                                               'xesam:title': 'SonFire fixture ' + str(self.track),
                                               'xesam:artist': dbus.Array(['Test fixture'], signature='s')}, signature='sv')}

        @dbus.service.method('org.freedesktop.DBus.Properties', in_signature='ss', out_signature='v')
        def Get(self, interface, property_name):
            return self.properties(interface)[property_name]

        @dbus.service.method('org.freedesktop.DBus.Properties', in_signature='s', out_signature='a{sv}')
        def GetAll(self, interface):
            return self.properties(interface)

        @dbus.service.method('org.mpris.MediaPlayer2.Player')
        def PlayPause(self):
            self.playing = not self.playing

        @dbus.service.method('org.mpris.MediaPlayer2.Player')
        def Play(self):
            self.playing = True

        @dbus.service.method('org.mpris.MediaPlayer2.Player')
        def Pause(self):
            self.playing = False

        @dbus.service.method('org.mpris.MediaPlayer2.Player')
        def Next(self):
            self.track += 1

        @dbus.service.method('org.mpris.MediaPlayer2.Player')
        def Previous(self):
            self.track = max(1, self.track - 1)

    fixture = Fixture()
    GLib.MainLoop().run()


def check():
    from media_controls import MediaBridge
    name = 'sonfire_fixture_' + str(os.getpid())
    child = subprocess.Popen([sys.executable, str(Path(__file__).resolve()), '--serve', name],
                             stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        bridge = MediaBridge()
        deadline = time.monotonic() + 5
        while name not in bridge.players() and time.monotonic() < deadline:
            if child.poll() is not None:
                raise RuntimeError('MPRIS fixture unavailable; requires dbus-python and PyGObject')
            time.sleep(.1)
        bridge.select(name)
        assert bridge.sample()['playback'] == 'Playing'
        bridge.control(name, 'play_pause')
        assert bridge.sample()['playback'] == 'Paused'
        bridge.control(name, 'next')
        assert bridge.sample()['title'] == 'SonFire fixture 2'
        bridge.control(name, 'previous')
        assert bridge.sample()['title'] == 'SonFire fixture 1'
        print('MPRIS fixture: play/pause, next, previous PASS; no personal player controlled.')
    finally:
        child.terminate()
        try:
            child.wait(timeout=3)
        except subprocess.TimeoutExpired:
            child.kill()
            child.wait(timeout=1)


if __name__ == '__main__':
    if len(sys.argv) == 3 and sys.argv[1] == '--serve':
        serve(sys.argv[2])
    else:
        check()
