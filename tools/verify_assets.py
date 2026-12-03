#!/usr/bin/env python3
"""Check the APK contains byte-identical game entry, bridge helpers and config."""
import sys
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent.parent


def verify(apk, root=ROOT):
    required = {
        'assets/game.html': root / 'game.html',
        'assets/__bridge/ads.js': root / 'bridge/ads.js',
        'assets/__bridge/market.js': root / 'bridge/market.js',
        'assets/__bridge/config.json': root / 'app/build/generated/gameInput/assets/__bridge/config.json',
    }
    for name in ('game-assets/lab.js', 'game-assets/market-lab.js'):
        if (root / name).is_file():
            required['assets/' + name] = root / name
    errors = []
    with ZipFile(apk) as archive:
        entries = set(archive.namelist())
        for name, source in required.items():
            if name not in entries:
                errors.append(f'Missing APK entry: {name}')
            elif not source.is_file():
                errors.append(f'Missing source: {source}')
            elif archive.read(name) != source.read_bytes():
                errors.append(f'Content mismatch: {name}')
            else:
                print(f'OK: {name}')
    return errors


if __name__ == '__main__':
    if len(sys.argv) != 2:
        sys.exit('Usage: verify_assets.py APK')
    errors = verify(sys.argv[1])
    if errors:
        sys.exit('\n'.join(errors))
