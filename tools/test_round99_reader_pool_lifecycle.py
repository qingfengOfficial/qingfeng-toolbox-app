#!/usr/bin/env python3
"""Static regression checks for the application-scoped Reader source runtime pool."""
from pathlib import Path
root = Path(__file__).resolve().parents[1]
pool = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
runtime = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderRuntimeContainer.kt").read_text(encoding="utf-8")
app = (root / "app/src/main/java/com/toolbox/allinone/core/AppContainer.kt").read_text(encoding="utf-8")
hub = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt").read_text(encoding="utf-8")
screen = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt").read_text(encoding="utf-8")
checks = {
    "application runtime owns one Reader repository": "val bookSourceRepository" in runtime and "ReaderBookSourceRepository(appContext)" in runtime,
    "application runtime owns one bounded source pool": "val bookSourceEnginePool" in runtime and "ReaderBookSourceEnginePool(bookSourceRepository)" in runtime,
    "AppContainer exposes Reader-only runtime services": "readerRuntime.bookSourceRepository" in app and "readerRuntime.bookSourceEnginePool" in app,
    "ReaderHub uses application-scoped repository": "appContainer.readerBookSourceRepository" in hub,
    "ReaderHub does not close shared pool on screen disposal": "onDispose { bookSourceEnginePool.close() }" not in hub,
    "ReaderScreen initial TOC and chapter use shared pool": "pool.listChapters(sourceId, bookUrl)" in screen and "pool.readChapter(sourceId" in screen,
    "ReaderScreen chapter navigation uses shared pool": "container.readerBookSourceEnginePool.readChapter(sourceId, chapter.url" in screen,
    "ReaderScreen prefetch uses shared pool": "container.readerBookSourceEnginePool.readChapter(sourceId, nextChapter.url" in screen,
    "ReaderScreen no longer constructs short-lived source engines": "ReaderBookSourceEngine(" not in screen and "ReaderBookSourceRepository(context)" not in screen,
    "pool reference-counts active and queued callers": "var users: Int = 0" in pool and "current.users += 1" in pool and "entry.users = (entry.users - 1)" in pool,
    "pool bounds idle source runtimes with LRU": "MAX_SOURCE_ENGINES = 8" in pool and "minByOrNull { it.value.lastAccessNanos }" in pool,
    "LRU never evicts entries with active or waiting callers": "it.value.users == 0" in pool and "exclude = current" in pool,
    "pool close defers active engine cleanup": "entries.values.filter { it.users == 0 }" in pool and "releaseEntry(entry)" in pool,
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Round99 Reader pool lifecycle assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
