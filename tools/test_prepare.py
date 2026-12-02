import importlib.util, unittest, tempfile, shutil, subprocess, json, xml.etree.ElementTree as ET
from pathlib import Path
spec=importlib.util.spec_from_file_location('prepare',Path(__file__).with_name('prepare.py')); prepare=importlib.util.module_from_spec(spec);spec.loader.exec_module(prepare)
class InputTests(unittest.TestCase):
    def setUp(self):
        self.old=prepare.ROOT;self.temp=tempfile.TemporaryDirectory();prepare.ROOT=Path(self.temp.name);shutil.copy(self.old/'tools/fixtures/config.xml',prepare.ROOT/'config.xml')
    def tearDown(self):prepare.ROOT=self.old;self.temp.cleanup()
    def mutate(self,fn):
        p=prepare.ROOT/'config.xml';t=ET.parse(p);fn(t.getroot());t.write(p,encoding='utf-8')
    def test_default(self):self.assertEqual(prepare.config()[2]['mode'],'test')
    def test_off(self):
        self.mutate(lambda r:r.find('ads').set('mode','off'));self.assertFalse(any(p['enabled'] for p in prepare.config()[2]['placements'].values()))
    def test_production_rejects_test_app(self):
        self.mutate(lambda r:r.find('ads').set('mode','production'));self.assertRaises(ValueError,prepare.config)
    def test_invalid_package(self):
        self.mutate(lambda r:r.find('app').set('package','a;echo'));self.assertRaises(ValueError,prepare.config)
    def test_invalid_apk_name(self):
        self.mutate(lambda r:r.find('build').set('apkName','../game.apk'));self.assertRaises(ValueError,prepare.config)
    def test_native_opt_in(self):
        self.mutate(lambda r:r.find("ads/placement[@format='native']").set('enabled','true'));self.assertTrue(prepare.config()[2]['placements']['menu_native']['enabled'])
    def test_preroll_requires_video(self):
        self.mutate(lambda r:r.find("ads/placement[@format='preroll']").set('enabled','true'));self.assertRaises(ValueError,prepare.config)
    def test_preroll_valid(self):
        def change(r):r.find("ads/placement[@format='preroll']").set('enabled','true');ET.SubElement(r.find('ads'),'video',key='intro',url='https://example.com/real.mp4')
        self.mutate(change);self.assertTrue(prepare.config()[2]['placements']['video_preroll']['enabled'])
    def test_dtd_rejected(self):
        p=prepare.ROOT/'config.xml';p.write_text('<!DOCTYPE gameConfig>'+p.read_text());self.assertRaises(ValueError,prepare.config)
    def test_generate(self):
        for f in ['game.html','icon.png']:shutil.copy(self.old/f,prepare.ROOT/f)
        shutil.copytree(self.old/'bridge',prepare.ROOT/'bridge');prepare.main();output=prepare.ROOT/'app/build/generated/gameInput';self.assertEqual((output/'assets/game.html').read_bytes(),(prepare.ROOT/'game.html').read_bytes());self.assertEqual(len(list((output/'res').glob('mipmap-*/ic_launcher.png'))),5)
    def test_select_formats(self):
        self.mutate(lambda r:r.find('ads').set('formats','rewarded'))
        self.assertEqual({p['format'] for p in prepare.config()[2]['placements'].values() if p['enabled']},{'rewarded'})
    def test_empty_formats_no_sdk(self):
        self.mutate(lambda r:r.find('ads').set('formats',''))
        self.assertEqual(prepare.config()[2]['mode'],'off')
    def test_unknown_format_rejected(self):
        self.mutate(lambda r:r.find('ads').set('formats','appopen'))
        self.assertRaises(ValueError,prepare.config)
    def test_myket_no_billing(self):
        self.mutate(lambda r:ET.SubElement(r,'store',target='myket'))
        cfg=prepare.config()[2]['market'];self.assertEqual(cfg['target'],'myket');self.assertFalse(cfg['billingEnabled'])
    def test_billing_no_key(self):
        def change(r):ET.SubElement(r,'store',target='bazaar');ET.SubElement(r,'billing',enabled='true',publicKey='')
        self.mutate(change);self.assertRaises(ValueError,prepare.config)
    def test_standalone_billing_rejected(self):
        self.mutate(lambda r:ET.SubElement(r,'billing',enabled='true'));self.assertRaises(ValueError,prepare.config)
    def test_invalid_developer_url(self):
        self.mutate(lambda r:ET.SubElement(r,'store',target='myket',developerUrl='https://example.org/'));self.assertRaises(ValueError,prepare.config)
    def test_email_injection(self):
        self.mutate(lambda r:ET.SubElement(r,'contact',email='a@example.com?bcc=x@y.com'));self.assertRaises(ValueError,prepare.config)
if __name__=='__main__':unittest.main()
