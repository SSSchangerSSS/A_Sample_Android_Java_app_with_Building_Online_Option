import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile
from verify_assets import verify


class VerifyAssetsTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.apk = self.root / 'test.apk'
        self.files = {
            'assets/game.html': 'game.html',
            'assets/__bridge/ads.js': 'bridge/ads.js',
            'assets/__bridge/market.js': 'bridge/market.js',
            'assets/__bridge/config.json': 'app/build/generated/gameInput/assets/__bridge/config.json',
        }
        for dest, source in self.files.items():
            path = self.root / source
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(dest.encode())

    def make_apk(self, omit=None, change=None):
        with ZipFile(self.apk, 'w') as z:
            for dest, source in self.files.items():
                if dest != omit:
                    z.writestr(dest, b'changed' if dest == change else (self.root / source).read_bytes())

    def test_complete(self):
        self.make_apk()
        self.assertEqual(verify(self.apk, self.root), [])

    def test_missing_bridge(self):
        name = 'assets/__bridge/ads.js'
        self.make_apk(omit=name)
        self.assertEqual(verify(self.apk, self.root), ['Missing APK entry: ' + name])

    def test_wrong_config(self):
        name = 'assets/__bridge/config.json'
        self.make_apk(change=name)
        self.assertEqual(verify(self.apk, self.root), ['Content mismatch: ' + name])
