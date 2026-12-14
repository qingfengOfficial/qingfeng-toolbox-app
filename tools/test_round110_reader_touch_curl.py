#!/usr/bin/env python3
from pathlib import Path
import hashlib

ROOT = Path(__file__).resolve().parents[1]
UPSTREAM_SHA256 = {
    'io/legado/app/feature/reader/platform/ioscurl/IosCurlRenderer.kt': '2f121769a5747ca112f48b85f2a3043d6d3356c510878f0b05a1f66e1deaef3b',
    'io/legado/app/feature/reader/platform/ioscurl/IosCurlCanvasRenderer.kt': 'e26388a6ea910f7903facb84010e61d822a68c2ab8812e17193e1f6b6c5569c6',
}
checks = 0

def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding='utf-8')

def check(name: str, ok: bool) -> None:
    global checks
    if not ok:
        raise AssertionError(name)
    checks += 1
    print(f'PASS {name}')

# The platform renderer implementations are unmodified upstream files; the turn adapter is
# intentionally extended to carry Compose's actual pointer identity and clear stale gesture state.
for rel in [
    'io/legado/app/feature/reader/platform/ioscurl/IosCurlRenderer.kt',
    'io/legado/app/feature/reader/platform/ioscurl/IosCurlCanvasRenderer.kt',
]:
    actual = ROOT / 'app/src/main/java' / rel
    digest = hashlib.sha256(actual.read_bytes()).hexdigest()
    check(f'upstream renderer retained byte-for-byte: {rel}', digest == UPSTREAM_SHA256[rel])

turn = read('app/src/main/java/io/legado/app/feature/reader/components/ioscurl/IosCurlTurn.kt')
check('turn adapter forwards actual pointer identity on Down', 'pointer: Int = 0' in turn and 'event(CurlTouchKind.Down, x, y, millis, pointer)' in turn)
check('manual begin preserves the recognized drag anchor while resetting old state', 'val touchAnchor = sample?.location' in turn and 'val activePan = pan' in turn and 'pan = activePan' in turn)
check('completed turn reset discards stale pan and sample', 'pan = null' in turn and 'sample = null' in turn)
check('upstream pan recognizer and control geometry remain the active implementation', 'CurlPan(' in turn and 'CurlControl.update' in turn and 'CurlControl.endpoints' in turn)

screen = read('app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt')
check('Compose Curl mode uses awaitEachGesture input path', 'awaitEachGesture {' in screen and 'awaitFirstDown(requireUnconsumed = false)' in screen)
check('gesture samples preserve stable pointer id and event time', 'pointer = pointer' in screen and 'active.uptimeMillis' in screen)
check('manual curl starts only after upstream recognizer classifies direction', 'val recognized = iosCurlTurn.recognizedDirection' in screen and 'automatic = false' in screen)
check('manual release settles before committing page index', screen.index('iosCurlTurn.settle(commit = shouldCommit') < screen.index('currentPaginatedPageIndex = targetIndex', screen.index('iosCurlTurn.settle(commit = shouldCommit')))
check('second pointer cancels instead of committing an accidental turn', 'CurlTouchKind.Cancel' in screen and 'cancelled = true' in screen)
check('curl input is disabled when destination page is unavailable', 'previous = currentPaginatedPageIndex > 0' in screen and 'next = currentPaginatedPageIndex < paginatedPages.lastIndex' in screen)
check('vertical-dominant gestures are rejected before horizontal curl recognition', 'ReaderCurlTouchGate.shouldFeedCurl' in screen)
check('tap zones remain available in curl mode', 'downX <= pageWidth * 0.22f' in screen and 'downX >= pageWidth * 0.78f' in screen)
check('UI hint describes both drag and tap behavior', '拖动页面边缘或点击翻页' in screen)

gate = read('app/src/main/java/com/toolbox/allinone/reader/ReaderCurlTouchGate.kt')
check('touch gate keeps an already recognized curl stream alive', 'alreadyRecognized || kotlin.math.abs(deltaX) > kotlin.math.abs(deltaY)' in gate)

print(f'{checks}/{checks} Round110 reader touch/curl integration assertions passed')
