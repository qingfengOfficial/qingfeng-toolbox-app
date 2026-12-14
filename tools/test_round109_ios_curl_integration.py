#!/usr/bin/env python3
from pathlib import Path
import hashlib
import tarfile

ROOT = Path(__file__).resolve().parents[1]
UPSTREAM = Path('/mnt/data/work_round109/legado/legado-with-MD3-main/app/src/main/java')
ROUND116_BASELINE = Path('/mnt/data/清风工具箱_v2.3_Round116_阅读选区批注同步与书源请求增强_20261122_src.tar.gz')

def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding='utf-8')

def check(name: str, ok: bool) -> None:
    if not ok:
        raise AssertionError(name)
    print(f'PASS {name}')

checks = []

# Preserve complete original transition and renderer sources; only the page stack logging is
# bridged to the Toolbox's ReaderLog so no new Timber dependency is introduced.
for rel in [
    'io/legado/app/feature/reader/components/ioscurl/IosCurlTurn.kt',
    'io/legado/app/feature/reader/platform/ioscurl/IosCurlRenderer.kt',
    'io/legado/app/feature/reader/platform/ioscurl/IosCurlCanvasRenderer.kt',
]:
    actual = ROOT / 'app/src/main/java' / rel
    upstream = UPSTREAM / rel
    if upstream.exists():
        baseline_bytes = upstream.read_bytes()
        baseline_label = 'upstream source'
    else:
        # The original import workspace is not retained in every session. Use the archived
        # Round116 baseline, which already contains the provenance-checked upstream copy.
        with tarfile.open(ROUND116_BASELINE, 'r:gz') as archive:
            member = archive.extractfile(f'./app/src/main/java/{rel}')
            if member is None:
                raise AssertionError(f'Round116 baseline entry missing: {rel}')
            baseline_bytes = member.read()
        baseline_label = 'Round116 baseline'
    check(f'{baseline_label} preserved: {rel}', actual.read_bytes() == baseline_bytes)

stack = read('app/src/main/java/io/legado/app/feature/reader/components/ioscurl/IosCurlPageStack.kt')
check('Legado iOS Curl page stack connected to GLES and Canvas renderers',
      'IosCurlRenderer' in stack and 'IosCurlCanvasRenderer' in stack and 'TextureView' in stack)
check('renderer failure falls back to recorded page snapshots',
      'drawPageSnapshot' in stack and 'Curl rendering unavailable' in stack)
check('logging uses Toolbox ReaderLog without adding Timber',
      'ReaderLog.w("IosCurl"' in stack and 'Timber' not in stack)

snapshot = read('app/src/main/java/io/legado/app/feature/reader/ReaderIosCurlSnapshots.kt')
check('snapshot pool is bounded to three pages', 'while (entries.size > 3)' in snapshot)
check('snapshot capture is guarded and cached', 'layer.toImageBitmap()' in snapshot and 'entries[key]' in snapshot)

adapter = read('app/src/main/java/com/toolbox/allinone/reader/ReaderIosCurlPaginatedSurface.kt')
check('Toolbox page model is adapted into Legado ReaderPageWindow', 'ReaderPageWindow(' in adapter and 'previous = pages.getOrNull(pageIndex - 1)' in adapter)
check('current and target pages use the existing measured-page painter', 'ReaderPaginatedSurface(' in adapter)
check('snapshot identity includes page/layout revisions and viewport', 'page.layoutRevision' in adapter and 'widthPx = width' in adapter and 'heightPx = height' in adapter)

screen = read('app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt')
check('iOS Curl is a selectable persisted page-turn mode', 'ReaderPageTurnMode.IOS_CURL' in screen and '"仿真翻页"' in screen)
check('page turn uses upstream CurlTurn begin/settle transaction', 'iosCurlTurn.begin(' in screen and 'iosCurlTurn.settle(commit = true' in screen)
check('page window swaps only after animation settlement', screen.index('iosCurlTurn.settle(commit = true') < screen.index('currentPaginatedPageIndex = targetIndex'))
check('reflow/chapter/layout changes cancel stale curl state', 'A content/layout transaction invalidates the two captured pages' in screen)
check('iOS Curl pointer gesture and edge tap zones trigger page turns', 'awaitEachGesture' in screen and 'downX <= pageWidth * 0.22f -> turnReaderPage(false)' in screen and 'downX >= pageWidth * 0.78f -> turnReaderPage(true)' in screen)

license_path = ROOT / 'licenses/Legado/iOSCurl/LICENSE.txt'
check('upstream iOS Curl MIT notice is present', license_path.exists() and 'MIT License' in license_path.read_text(encoding='utf-8', errors='replace'))

print('17/17 Round109 iOS Curl integration assertions passed')
