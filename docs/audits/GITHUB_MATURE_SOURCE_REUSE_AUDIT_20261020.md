# GitHub mature-source reuse audit — Qingfeng Toolbox v2.2

Audit date: 2026-10-20

This package contains targeted feature integration, not a wholesale import of another Android app.

| Repository | License / dependency notes | Decision for this codebase |
|---|---|---|
| https://github.com/dsa28s/compose-video | Apache-2.0. README examples use Media3 1.1.0; this app pins Media3 1.5.1 and already has queue/state and custom controller logic. | Do not add as a second player in this round; keep current Media3 instance and use project as a capability checklist. |
| https://github.com/Abdullajon1881/LiquidGlass | Apache-2.0. README says Maven Central publishing is not yet available and local Maven publishing is required. | Do not introduce an unpinned dependency or change repositories. Retain current Compose/Haze glass path with older-API fallback. |
| https://github.com/Acclorite/book-story | GPL-3.0. | Do not copy code into the app absent an explicit licensing decision; use product structure as design reference only. |
| https://github.com/ChengqianHuang/Reader | MIT, but current project baseline shown in its README is Kotlin 2.0 / Compose BOM 2024.08.00, while QF uses Kotlin 1.9.20 / Compose 1.7.5. | Not a drop-in module; use patterns only unless individual files are reviewed for compatibility and required MIT notices preserved. |

## Concrete change made in this round

Connected the existing custom book-source rule engine to a dedicated chapter reader, instead of sending rule-based book-page URLs into the generic file viewer. Search → table of contents → chapter text → previous/next chapter now has an explicit UI path; the shelf can reopen these books and their last chapter index is retained. No new dependency or source from the repositories above was copied into this patch.
