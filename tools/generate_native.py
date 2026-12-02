"""Resolve the documented NativeAdView Builder import from SDK bytecode, never at runtime."""
import io, sys, zipfile
from pathlib import Path

def candidates(path):
    with zipfile.ZipFile(path) as archive:
        if path.suffix=='.jar':
            yield from archive.namelist()
        else:
            for name in archive.namelist():
                if name=='classes.jar' or (name.startswith('libs/') and name.endswith('.jar')):
                    with zipfile.ZipFile(io.BytesIO(archive.read(name))) as jar:
                        yield from jar.namelist()

def find_class(paths):
    names=set()
    for p in paths:
        if p.suffix not in ('.aar','.jar'): continue
        names.update(n for n in candidates(p) if n.startswith('ir/tapsell/') and n.endswith('/NativeAdView$Builder.class'))
    if len(names)!=1: raise ValueError(f'Expected exactly one documented NativeAdView.Builder in resolved Tapsell SDK; found {sorted(names)}. Verify the pinned 1.3.0 API; keep native disabled until resolved.')
    return next(iter(names)).removesuffix('$Builder.class').replace('/','.')
if __name__=='__main__':
    try:
        output=Path(sys.argv[1]); cls=find_class([Path(p) for p in sys.argv[2:]]); out=output/'com/example/test/ads/NativeSupport.java';out.parent.mkdir(parents=True,exist_ok=True)
        out.write_text(Path(__file__).with_name('NativeSupport.java.in').read_text().replace('@NATIVE_VIEW_CLASS@',cls),encoding='utf-8');print('Native builder resolved:',cls)
    except Exception as e:sys.exit('Native SDK verification failed: '+str(e))
