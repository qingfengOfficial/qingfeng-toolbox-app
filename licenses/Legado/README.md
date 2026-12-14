# Legado MD3 reader-core provenance

This directory records the provenance of the reader pagination core reused in ToolboxApp.

- Upstream source: the user-supplied `legado-with-MD3-main.zip` archive.
- Upstream project: Legado (`io.legado.app`).
- License: GNU General Public License v3.0; see `LICENSE-GPL-3.0.txt`.
- Upstream Git commit: not available in the supplied archive (the archive did not include Git metadata).

The following upstream reader-core files were copied without changing their pagination algorithms:

- `io/legado/app/feature/reader/core/layout/ReaderPaginator.kt`
- `io/legado/app/feature/reader/core/layout/ReaderTextShaper.kt`
- `io/legado/app/feature/reader/core/layout/ReaderLayoutMath.kt`
- `io/legado/app/feature/reader/core/layout/ChineseLineBreaker.kt`
- `io/legado/app/feature/reader/core/model/ReaderPage.kt`
- `io/legado/app/feature/reader/core/model/ReaderBookmarkBadge.kt`
- `io/legado/app/feature/reader/core/model/ReaderEmphasisUnderlineRun.kt`
- `io/legado/app/feature/reader/core/model/ReaderNineSliceLayout.kt`
- `io/legado/app/feature/reader/core/style/ReaderCharacterStyle.kt`

`ReaderParagraphDecoration.kt` contains the small model contract extracted from the upstream `ReaderChapterBlockMeasurer.kt`; the whole block measurer was not copied because it depends on the full Legado domain/source layer absent from ToolboxApp.

Toolbox-specific integration is implemented in:

- `com/toolbox/allinone/reader/ReaderLegadoPagination.kt`
- `com/toolbox/allinone/reader/ReaderPaginatedSurface.kt`

The Toolbox adapter converts existing local/online chapter text and Android font metrics into Legado's measured-block model. It does not replace Toolbox's book-source engine, shelf database, chapter repositories, Rhino runtime, progress storage, bookmarks, or TTS.

No release keystore, Firebase configuration, or unrelated application resources were copied from the supplied archive.

Before distributing a combined binary/source package, review the resulting GPL-3.0 obligations and compatibility with the existing ToolboxApp licensing notices. Preserve this notice and the upstream license when redistributing the reused code.


## iOS Curl page-turn integration (Round109)

The reusable iOS Curl geometry/mesh core is sourced from the same uploaded Legado MD3 archive:

- Upstream package: `io.legado.app.feature.reader.core.transition.ioscurl`.
- Package-specific license: MIT; see `iOSCurl/LICENSE.txt`.
- The Compose page-stack/turn adapter and Android renderers are sourced from the Legado application codebase, whose project license is GPL-3.0; see `LICENSE-GPL-3.0.txt` and the root project license notice.
- Toolbox-specific integration (`ReaderIosCurlPaginatedSurface` and `ReaderIosCurlSnapshots`) adapts the existing Toolbox measured page model and renderer host. It does not import Legado's full reader ViewModel or book-source repository.
