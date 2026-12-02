#!/usr/bin/env python3
"""Validate inputs, stage assets and generate Android icon resources using ImageMagick."""
import base64, json, os, re, shutil, subprocess, sys, uuid, xml.etree.ElementTree as ET
from urllib.parse import urlparse
from pathlib import Path
ROOT=Path(__file__).resolve().parent.parent
TEST_APP='76798342-99a7-4a5f-bf5a-60a088d5dcfb'
TEST_ZONES={'rewarded':'63b92f04-3d0f-4805-84a4-abeccf4edc18','interstitial':'0c4e2849-feea-4688-8280-0b0ae2ee0728','banner':'4bf4e11d-0967-41e6-91f6-a128d9462f2a','native':'b1b92bca-8a54-4b82-9f53-90ea2b1a912c','preroll':'ca7355fa-2b59-436f-9f73-70b408d54b6a'}
ALL_TEST_ZONES=set(TEST_ZONES.values())|{'1d710cc7-5e96-46ac-a3e9-8463300333e6','b3972749-f62a-475a-9ff2-cfc9e2a40f87','e3d5999c-5990-4e31-8ce9-642ce040a7f4','d217e3e6-0070-4120-925d-5d39d0298893','6977a96f-e265-4895-b219-33bb6ba3df85'}
def require(x,msg):
    if not x: raise ValueError(msg)
def boolean(x):
    require(x in ('true','false'),'Expected true/false'); return x=='true'
def integer(x,lo,hi):
    require(re.fullmatch(r'[0-9]+',x or '') is not None,'Invalid integer'); n=int(x); require(lo<=n<=hi,'Integer out of range'); return n
def valid_uuid(x):
    try: return str(uuid.UUID(x))==x.lower()
    except (ValueError,AttributeError): return False
def config():
    raw=(ROOT/'config.xml').read_text(encoding='utf-8'); require('<!DOCTYPE' not in raw.upper() and '<!ENTITY' not in raw.upper(),'DTD forbidden')
    r=ET.fromstring(raw); require(r.tag=='gameConfig','Expected gameConfig'); a=r.find('app'); b=r.find('build'); d=r.find('ads'); require(all(x is not None for x in (a,b,d)),'Missing app/build/ads')
    app=dict(a.attrib); build=dict(b.attrib); ads=dict(d.attrib)
    require(0<len(app['name'])<=80,'Invalid app name'); require(re.fullmatch(r'[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+',app['package']),'Invalid package'); integer(app['versionCode'],1,2100000000); require(re.fullmatch(r'[A-Za-z0-9._+-]{1,40}',app['versionName']),'Invalid versionName'); require(app['orientation'] in ('unspecified','portrait','landscape','sensorLandscape','sensorPortrait'),'Invalid orientation'); boolean(build['publishRelease']); require(re.fullmatch(r'[A-Za-z0-9_-]+\.apk',build['apkName']),'Invalid apkName')
    mode=ads['mode']; require(mode in ('off','test','production'),'Invalid ads mode'); require(mode=='off' or valid_uuid(ads['appId']),'Invalid app ID'); require(mode!='test' or ads['appId']==TEST_APP,'Use official test app ID'); require(mode!='production' or ads['appId']!=TEST_APP,'Production cannot use test app ID'); cooldown=integer(ads['interstitialCooldownSeconds'],0,3600); maximum=integer(ads['interstitialMaxPerSession'],1,100)
    # Missing new elements preserve old config compatibility.
    st=r.find('store'); ct=r.find('contact'); pay=r.find('billing')
    store=dict(st.attrib) if st is not None else {}; contact=dict(ct.attrib) if ct is not None else {}; billing=dict(pay.attrib) if pay is not None else {}
    target=store.get('target','standalone'); require(target in ('bazaar','myket','standalone'),'Invalid store target')
    dev=store.get('developerId',''); require(not dev or re.fullmatch(r'[A-Za-z0-9_-]{1,128}',dev),'Invalid developerId')
    devurl=store.get('developerUrl',''); u=urlparse(devurl); allowed={'bazaar':('cafebazaar.ir','www.cafebazaar.ir'),'myket':('myket.ir','www.myket.ir'),'standalone':()}
    require(not devurl or (u.scheme=='https' and u.hostname in allowed[target] and not u.username and not u.password and u.port in (None,443)), 'Developer URL must belong to selected store')
    email=contact.get('email',''); require(not email or re.fullmatch(r'[^\s@?&#,;]+@[^\s@?&#,;]+\.[^\s@?&#,;]+',email),'Invalid contact email')
    subject=contact.get('subject','Game support'); require(len(subject)<=200 and '\r' not in subject and '\n' not in subject,'Invalid email subject')
    enabled=boolean(billing.get('enabled','false')); key=billing.get('publicKey',''); require(not enabled or target!='standalone','Billing requires bazaar or myket')
    if enabled:
        try: decoded=base64.b64decode(key,validate=True)
        except Exception: raise ValueError('Billing requires valid Base64 RSA public key')
        require(len(decoded)>=128 and decoded[0]==0x30,'Billing requires a DER RSA public key from selected store')
    products={}
    for product in ([] if pay is None else pay.findall('product')):
        sku=product.get('sku',''); kind=product.get('type',''); require(re.fullmatch(r'[A-Za-z0-9_.-]{1,128}',sku) and sku not in products,'Invalid/duplicate SKU'); require(kind in ('consumable','nonconsumable','subscription'),'Invalid product type'); products[sku]=kind
    require(not enabled or bool(products),'Billing enabled requires products')
    require(len(products)<=100,'At most 100 configured products')
    selected=ads.get('formats',','.join(TEST_ZONES)).split(','); selected=[x.strip() for x in selected if x.strip()]; require(len(set(selected))==len(selected) and all(x in TEST_ZONES for x in selected),'Invalid ads formats')
    boolean(build.get('shrink','false'))
    market={'target':target,'developerId':dev,'developerUrl':devurl,'webFallback':boolean(store.get('webFallback','true')),'email':email,'subject':subject,'gmailFallback':boolean(contact.get('gmailFallback','true')),'billingEnabled':enabled,'publicKey':key if enabled else '', 'products':products if enabled else {}}

    slots={}
    for p in d.findall('placement'):
        v=dict(p.attrib); name=v['name']; fmt=v['format']; require(re.fullmatch(r'[a-zA-Z0-9_-]{1,64}',name) and name not in slots,'Invalid/duplicate placement'); require(fmt in TEST_ZONES,'Unknown format'); enabled=boolean(v.get('enabled','true')) and mode!='off' and fmt in selected; zone=v.get('zoneId',''); require(not enabled or valid_uuid(zone),'Invalid zone: '+name); require(not enabled or mode!='test' or zone==TEST_ZONES[fmt],'Use matching legacy test zone: '+name); require(not enabled or mode!='production' or zone not in ALL_TEST_ZONES,'Production test zone: '+name)
        slots[name]={'format':fmt,'zoneId':zone,'enabled':enabled,'rewardKind':v.get('rewardKind',''),'rewardAmount':integer(v.get('rewardAmount','0'),1 if fmt=='rewarded' else 0,1000000)}
    videos={}
    for v in d.findall('video'):
        key=v.get('key',''); url=v.get('url',''); u=urlparse(url); require(re.fullmatch(r'[a-zA-Z0-9_-]{1,64}',key) and key not in videos,'Invalid video key'); require(u.scheme=='https' and u.hostname and not u.username and not u.password,'Video must be a trusted HTTPS content URL'); videos[key]=url
    require(not any(p['enabled'] and p['format']=='preroll' for p in slots.values()) or videos,'PreRoll requires a configured real video')
    if not any(p['enabled'] for p in slots.values()): mode='off'
    return app,build,{'market':market,'mode':mode,'cooldown':cooldown,'maximum':maximum,'placements':slots,'videos':videos}
def main():
    app,build,ads=config(); entry=ROOT/'game.html'; require(entry.is_file() and entry.stat().st_size>0,'Missing root game.html'); icon=ROOT/'icon.png'; require(icon.is_file(),'Missing icon.png'); magick=shutil.which('magick'); identify=[magick,'identify'] if magick else [shutil.which('identify') or 'identify']; convert=[magick] if magick else [shutil.which('convert') or 'convert']; info=subprocess.check_output(identify+['-format','%m %w %h',str(icon)],text=True); require(info=='PNG 512 512','icon.png must be a single 512x512 PNG')
    out=ROOT/'app/build/generated/gameInput'; shutil.rmtree(out,ignore_errors=True); assets=out/'assets'; res=out/'res'; assets.mkdir(parents=True); res.mkdir();
    # Keep original HTML byte-for-byte; include helper via explicit script or document-start injection.
    shutil.copyfile(entry,assets/'game.html'); (assets/'__bridge').mkdir(); shutil.copyfile(ROOT/'bridge/ads.js',assets/'__bridge/ads.js'); (assets/'__bridge/config.json').write_text(json.dumps(ads,ensure_ascii=False),encoding='utf-8'); shutil.copyfile(ROOT/'bridge/market.js',assets/'__bridge/market.js');
    extras=ROOT/'game-assets'
    if extras.exists():
        for f in extras.rglob('*'): require(not f.is_symlink(),'Symlinks forbidden in game-assets')
        shutil.copytree(extras,assets/'game-assets')
    for density,size in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
        folder=res/('mipmap-'+density); folder.mkdir(); subprocess.run(convert+[str(icon),'-resize',f'{size}x{size}','-strip',str(folder/'ic_launcher.png')],check=True)
    # Android string resource escapes, including apostrophe and quotes.
    value=app['name'].replace('\\','\\\\').replace('"','\\"').replace("'","\\'").replace('\n','\\n'); strings=ET.Element('resources'); ET.SubElement(strings,'string',name='app_name').text='"'+value+'"'; (res/'values').mkdir(); ET.ElementTree(strings).write(res/'values/app_name.xml',encoding='utf-8',xml_declaration=True)
    if os.getenv('GITHUB_OUTPUT'):
        with open(os.environ['GITHUB_OUTPUT'],'a') as f: f.write(f"publish_release={build['publishRelease']}\napk_name={build['apkName']}\nmode={ads['mode']}\nstore={ads['market']['target']}\nbilling={str(ads['market']['billingEnabled']).lower()}\n")
    print('Prepared assets and icons:', app['package'],ads['mode'])
if __name__=='__main__':
    try: main()
    except Exception as e: sys.exit('Input error: '+str(e))
