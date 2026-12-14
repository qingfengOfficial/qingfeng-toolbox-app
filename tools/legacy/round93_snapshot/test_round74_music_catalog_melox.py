from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
api = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt").read_text(encoding="utf-8")
search = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicSearchScreen.kt").read_text(encoding="utf-8")
discover = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicDiscoverScreen.kt").read_text(encoding="utf-8")
rank = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicCatalogScreens.kt").read_text(encoding="utf-8")
direct = (ROOT / "app/src/main/java/com/toolbox/allinone/media/NcmDirectClient.kt").read_text(encoding="utf-8")
detail = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicCatalogDetailScreen.kt").read_text(encoding="utf-8")
resolver = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicPlaybackResolver.kt").read_text(encoding="utf-8")
probe = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicUrlProbe.kt").read_text(encoding="utf-8")
routes = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt").read_text(encoding="utf-8")
notices = (ROOT / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8")
ref = ROOT / "third_party/MeloX-reference/MeloX"

checks = {
    "MeloX typed catalog separation is represented": "data class MusicCatalogPage" in api and "data class MusicCatalogEntry" in api,
    "album search parses albums instead of treating songs as album rows": "parseAlbumSearchResults(result.optJSONArray(\"albums\"), limit)" in api,
    "artist search parses artists instead of treating them as songs": "parseArtistSearchResults(result.optJSONArray(\"artists\"), limit)" in api,
    "playlist search retains playlist identity and play-count metadata": "resultType = MusicSearchType.PLAYLIST" in api and "trackCount" in api,
    "dedicated catalog search returns a distinct MusicCatalogEntry model": "suspend fun searchCatalogAny" in api and "List<MusicCatalogEntry>" in api and "parsePlaylistEntries" in api,
    "dedicated search screen keeps catalog results separate from playable songs": "var catalogResults by remember" in search and "MusicApiClient.searchCatalogAny" in search,
    "album detail exposes metadata and track list": "MusicSearchType.ALBUM" in api and 'get("/album"' in api and "songs = songs" in api,
    "artist detail loads identity, hot songs and albums": 'get("/artist/detail"' in api and 'get("/artist/album"' in api and "relatedAlbums = related" in api,
    "album details expose clickable linked artist entities": "relatedArtists = relatedArtists" in api and "content.relatedArtists" in detail,
    "MeloX top artist ranking is adapted": '"/toplist/artist"' in api and '"/api/toplist/artist"' in direct and "topArtistsAny" in api,
    "catalog results navigate to type-specific detail routes": 'music_album/${item.id}' in search and 'music_artist/${item.id}' in search,
    "playlist results navigate to the existing playlist detail": 'online_playlist/${item.id}' in search,
    "discover search does not play or download catalog entities": 'if (result.resultType == MusicSearchType.SONG)' in discover and 'navController.navigate("music_album/${result.id}")' in discover and 'if (searchType == MusicSearchType.SONG)' in discover,
    "discover search clears stale results when catalog type changes": "searchResults = emptyList()" in discover and "searchType = nextType" in discover,
    "non-song catalog results do not show play-all": "if (searchType == MusicSearchType.SONG)" in search,
    "search result row distinguishes catalog result type": "when (song.resultType)" in search,
    "album / artist detail screens are registered": 'composable("music_album/{catalogId}")' in routes and 'composable("music_artist/{catalogId}")' in routes,
    "album / artist detail screen supports tracks and related albums": "CatalogSongRow" in detail and "relatedAlbums" in detail,
    "MeloX official/global chart grouping is implemented": "officialToplists" in rank and "globalToplists" in rank,
    "chart items show creator/copywriter metadata": "chart.copywriter" in rank and "chart.creatorName" in rank,
    "official and global charts are independently grouped": "officialToplists" in rank and "globalToplists" in rank,
    "direct chart parser no longer discards untyped charts": 'o.optString("ToplistType").ifBlank { return@mapNotNull null }' not in direct,
    "direct chart parser supports wrapped response arrays": 'optJSONObject("data")?.optJSONArray("list")' in direct,
    "all catalog-related MeloX source references are retained": all((ref / path).exists() for path in [
        "Core/Models/Music/MusicModels.swift",
        "Core/Networking/NeteaseAPI.swift",
        "Features/Toplists/ToplistsView.swift",
        "Features/Album/AlbumDetailView.swift",
        "Features/Artist/ArtistDetailView.swift",
        "Features/Search/SearchDiscoveryView.swift",
        "Core/Playback/Queue/PlaybackSource.swift",
    ]),
    "third-party register records actual catalog migration and source boundaries": "MeloX 音乐目录模型、搜索与排行榜分组参考" in notices and "LX Music Mobile 源码包已在 Round75 上传" in notices,
    "resolver layer budget uses a monotonic clock": "SystemClock.elapsedRealtime() + budgetMs" in resolver and "System.currentTimeMillis()" not in resolver,
    "URL probe TTL and deadline use a monotonic clock": "SystemClock.elapsedRealtime()" in probe and "System.currentTimeMillis()" not in probe,
}
failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"{len(checks) - len(failed)}/{len(checks)} checks passed")
if failed:
    raise SystemExit(1)
