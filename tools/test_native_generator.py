import subprocess, sys, tempfile, unittest, zipfile
from pathlib import Path

class NativeGeneratorTests(unittest.TestCase):
    def test_generated_listener_has_close_callback(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            jar = root / 'fixture.jar'
            # Synthetic class entry tests the generator only, not the SDK ABI.
            with zipfile.ZipFile(jar, 'w') as archive:
                archive.writestr('ir/tapsell/fixture/NativeAdView$Builder.class', b'')
            output = root / 'generated'
            subprocess.run([sys.executable, str(Path(__file__).with_name('generate_native.py')), str(output), str(jar)], check=True)
            java = (output / 'com/example/test/ads/NativeSupport.java').read_text()
            self.assertIn('import ir.tapsell.fixture.NativeAdView;', java)
            self.assertIn('import ir.tapsell.mediation.ad.show.AdShowCompletionState;', java)
            self.assertIn('@Override public void onAdClosed(AdShowCompletionState state)', java)
            self.assertIn('cb.close(state == null ? "UNKNOWN" : state.name());', java)
            self.assertNotIn('@NATIVE_VIEW_CLASS@', java)

if __name__ == '__main__':
    unittest.main()
