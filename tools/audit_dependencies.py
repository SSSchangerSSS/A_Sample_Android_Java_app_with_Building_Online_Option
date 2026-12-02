"""Fail CI when optional dependencies leak into the selected release graph."""
import sys,re
from prepare import config
_,_,cfg=config(); market=cfg['market']; formats={p['format'] for p in cfg['placements'].values() if p['enabled']}; graph=open(sys.argv[1],encoding='utf-8').read()
checks={'ir.myket:billing':market['billingEnabled'] and market['target']=='myket','com.github.cafebazaar.Poolakey:poolakey':market['billingEnabled'] and market['target']=='bazaar','ir.tapsell:tapsell':bool(formats),'ir.tapsell.mediation.adapter:legacy':bool(formats),'ir.tapsell.mediation.adapter:legacy-ima-extension':'preroll' in formats}
for dep,expected in checks.items():
    matches=[line for line in graph.splitlines() if dep+':' in line]
    if any('FAILED' in line for line in matches):sys.exit('Unresolved dependency: '+dep)
    actual=bool(matches)
    if actual!=expected:sys.exit(f'Dependency mismatch: {dep}; expected={expected}, found={actual}')
print('Dependency selection verified:',market['target'],market['billingEnabled'],sorted(formats))
