# Round 36 — Custom book-source result → chapter reader flow

Date: 2026-10-20

## Implementation

The prior source engine exposed `listChapters()` and `readChapter()`, but the online search result's “阅读” action still routed a custom-source book-page URL to the generic file viewer. That meant a successful search was not enough to read a rule-based novel.

This round connects the existing rule engine to the reading UI:

- Custom-source search results now open a dedicated in-app detail/TOC screen.
- The screen requests chapter metadata through `ReaderBookSourceEngine.listChapters()`.
- Selecting a chapter calls `ReaderBookSourceEngine.readChapter()`; the engine retains its existing bounded HTTP and content-cache behavior.
- Chapter text uses a readable paper/ink presentation with selectable text, adjustable font size, and previous/next chapter controls.
- The reader screen occupies the full feature area and hides the capsule navigation; system Back returns to the chapter list, then closes the reader.
- Each opened custom source is saved to the shelf. Reopening a saved `qfbook://` item restores its source ID/book URL and requests its TOC again.
- The current chapter index and coarse chapter-based progress are saved through `ReaderLibraryRepository.updateReadingPosition()`; the details screen offers a continue-reading action.
- Async chapter loads are guarded by source ID + book URL + selected chapter to avoid a late request overwriting a different book's text.
- No new Gradle dependency was added.

## Open-source integration decision

This is not a wholesale copy of an external application. We assessed mature public projects against this project's Kotlin 1.9.20 / Compose 1.7.5 / Media3 1.5.1 baseline:

- `dsa28s/compose-video` is Apache-2.0 and documents full-screen, track, subtitle, rate and PiP controls, but its setup examples pin Media3 1.1.0 while the app already owns a custom Media3 1.5.1 player and queue. Adding the whole UI library would risk duplicating playback state and introducing another control layer. Keep the existing player engine and use the project as a feature/reference checklist rather than adding a second player.
- `Abdullajon1881/LiquidGlass` is Apache-2.0, but its repository README says Maven Central publishing is not yet released and recommends publishing locally first. A new unpublished dependency is not appropriate for this source package; keep the existing Haze/Compose glass treatment and platform fallback until the library can be pinned and compiled in a connected build environment.
- `Acclorite/book-story` is GPL-3.0. Do not copy its application source into this project without making an explicit licensing decision for the resulting work. Its library/reader product structure can inform design, but it was not copied.
- `ChengqianHuang/Reader` (LocalReader) is MIT-licensed, but its repository uses Kotlin 2.0.0 and a different Compose/dependency baseline. Its full application is not a drop-in module for this Kotlin 1.9.20 project. This round uses the existing project models and source engine instead of importing its entire app.

## Validation performed

- Offline static quality gate: passed (0 errors, 0 warnings).
- Reader/video UI source regression: 11/11 passed.
- Security source regression: 16/16 passed.
- Loose book-source import regression: 11/11 passed.
- Custom-source reader flow regression: 11/11 passed.
- Kotlin parser probe: no parser/syntax diagnostics detected; this is not a type compilation.
- `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace` was attempted, but the wrapper failed before Gradle startup while resolving `mirrors.cloud.tencent.com` (`UnknownHostException`). No mirror URL was changed. Android/Kotlin type compilation, APK build, and device testing remain unverified.
