#!/usr/bin/env python3
"""Offline source-contract checks for Round 43 ranking coverage and book-cover rendering."""
from pathlib import Path
root = Path(__file__).resolve().parents[1]
api = (root / "app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt").read_text(encoding="utf-8")
resolver = (root / "app/src/main/java/com/toolbox/allinone/media/LxMusicResolver.kt").read_text(encoding="utf-8")
discover = (root / "app/src/main/java/com/toolbox/allinone/media/MusicDiscoverScreen.kt").read_text(encoding="utf-8")
book_repo = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
book_model = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderOnlineRepository.kt").read_text(encoding="utf-8")
shelf_repo = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderLibraryRepository.kt").read_text(encoding="utf-8")
reader_ui = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt").read_text(encoding="utf-8")
checks = {
    "hot/new/rising/original channels dispatch through selected platform": all(f"rankingForCurrentPlatform({n}, 30)" in discover for n in (1, 2, 4, 5)),
    "QQ uses separate official rank IDs for hot/new/rising/original": all(x in resolver for x in ["2 -> 27", "4 -> 62", "5 -> 52", "else -> 26"]),
    "Kuwo has a dedicated ranking endpoint and fallback": "discoverKuwoRanking" in resolver and "bangId=$bangId" in resolver,
    "Kugou has a dedicated ranking endpoint and fallback": "discoverKugouRanking" in resolver and "rankid=$rankId" in resolver,
    "platform rank results preserve original platform song metadata": "rememberLxItem(ctx, pseudoId, item)" in api and "item.toOnlineSong(pseudoId)" in api,
    "ranking caches are invalidated when selected platform changes": "selectedPlatformKey != channelPlatformKey" in discover and "channelSongs = emptyMap()" in discover,
    "changing source while a ranking channel is open reloads that channel": "if (channel in 1..5 && channel != 3) loadChannel(channel)" in discover,
    "custom source extracts common cover rule fields": all(x in book_repo for x in ["bookCoverUrl", "coverUrl", "picUrl", "coverImage"]),
    "cover URL is normalized relative to the final search URL": "resolveUrl(finalUrl, it)" in book_repo and "coverUrl = normalizedCover" in book_repo,
    "online book model carries optional cover URL": "val coverUrl: String = \"\"" in book_model,
    "online results render actual cover images": "AsyncImage(" in reader_ui and "model = book.coverUrl" in reader_ui,
    "failed/missing cover URLs keep a visible fallback": "Keep a visible fallback beneath the network image" in reader_ui,
    "book cover persists to shelf and remains backward compatible": all(x in shelf_repo for x in ['coverUrl = item.optString("coverUrl")', 'put("coverUrl", book.coverUrl', 'coverUrl = book.coverUrl.ifBlank']),
    "saved shelf cards also display remote cover art": "if (book.coverUrl.isNotBlank())" in reader_ui and "ContentScale.Crop" in reader_ui,
    "book source manager retains explicit list and empty-state UI": "还没有自定义书源" in reader_ui and "ReaderHubTab.SOURCES" in reader_ui and "customSources" in reader_ui,
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Round 43 ranking/cover assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
