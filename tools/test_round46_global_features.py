#!/usr/bin/env python3
"""Static regression checks for Round 46 global search, unified favorites and backup/restore."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")

checks = []
def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))

nav = read("app/src/main/java/com/toolbox/allinone/ui/Navigation.kt")
main = read("app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt")
home = read("app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt")
search = read("app/src/main/java/com/toolbox/allinone/ui/screens/GlobalSearchScreen.kt")
favorites = read("app/src/main/java/com/toolbox/allinone/ui/screens/FavoritesScreen.kt")
backup = read("app/src/main/java/com/toolbox/allinone/data/backup/BackupRestoreManager.kt")
backup_ui = read("app/src/main/java/com/toolbox/allinone/ui/screens/BackupRestoreScreen.kt")
settings = read("app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt")

check("global search has a registered destination", 'composable(Screen.GlobalSearch.route) { entry ->' in main and 'GlobalSearchScreen(navController, initialQuery = initialQuery)' in main and 'object GlobalSearch : Screen("global_search"' in nav)
check("search destination hides bottom chrome", 'Screen.GlobalSearch.route' in main.split('private fun isFullScreenFeatureRoute')[1].split('@OptIn')[0])
check("home search field links to global search with current query", 'navController.navigate(Screen.GlobalSearch.route)' in home and 'set("global_search_initial_query", query)' in home and 'remove<String>("global_search_initial_query")' in main)
app_version = read("app/src/main/java/com/toolbox/allinone/core/AppVersion.kt")
check("Round46 announcement is added without changing app version", 'v2_2_global_search_favorites_backup_2026_10_24' in app_version and 'CODE = 4' in app_version and '应用数据备份' in app_version)
check("global search indexes tools, life tools, music, video, playlists, shelf and notes", all(token in search for token in ['toolItems.forEach', 'LifeToolCatalog.all', 'MusicFavorites.load', 'VideoCenterStore.favorites', 'VideoCenterStore.recent', 'LocalPlaylistRepository(context).all()', 'ReaderLibraryRepository(context).all()', 'noteDao().getActive()']))
check("global search filters across full note content and category chips", 'selectedGroup == "全部" || it.group == selectedGroup' in search and 'result.searchableText.contains(normalizedQuery, true)' in search and 'searchableText = note.content' in search and 'FilterChip(' in search)
check("favorites combines tools, music, video, pinned shelf books and pinned notes", all(token in favorites for token in ['MusicFavorites.load', 'VideoCenterStore.favorites', 'ReaderLibraryRepository(context).all().filter { it.pinned }', 'noteDao().getActive().filter { it.pinned }']))
check("favorites support removing media/book/note favorite state", all(token in favorites for token in ['MusicFavorites.toggle(context, song)', 'VideoCenterStore.toggleFavorite(context, video)', 'setPinned(book.id, false)', 'note.copy(pinned = false']))
check("backup has explicit format and version validation", 'qingfeng-toolbox-backup' in backup and 'require(root.optString("format") == FORMAT)' in backup and 'version in 1..VERSION' in backup)
check("backup only includes approved preference namespaces and bounded import", all(token in backup for token in ['"toolbox_prefs"', '"music_favorites"', '"reader_library_v2"', '"qf_video_center_v1"', '"local_playlists"', 'MAX_IMPORT_BYTES', '备份文件超过 20 MB']))
check("backup excludes credentials, device-only playlist URIs and unsafe imported media", 'secretKeyPattern' in backup and 'SecureVault credentials' in backup and 'video_sources"' in backup and 'VideoCenterStore.exportSources' in backup and 'video_servers"' in backup and 'VideoCenterStore.exportServers' in backup and 'exportSafeVideoItems' in backup and 'exportSafeMusicFavorites' in backup and 'exportSafeReaderShelf' in backup and 'exportSafeLocalPlaylists' in backup and 'sanitizeImportedPreferences' in backup and 'sanitizeVideoItemsJson' in backup and 'video_local_library' not in backup)
check("restore merges local records and safely disables restored alarms", 'db.noteDao().upsertAll(mergedNotes)' in backup and 'db.lifeToolRecordDao().upsert(it)' in backup and 'db.withTransaction {' in backup and 'imported.copy(id = safeId, enabled = false)' in backup and 'val usedAlarmIds' in backup and 'incoming.modifiedAt > local.modifiedAt' in backup)
check("backup secret-value regex uses valid Kotlin string escaping", 'bearer\\\\s+' in backup and 'authorization\\\\s*' in backup and 'cookie\\\\s*' in backup)
check("backup UI clearly names scope and device-specific URI limitations", '导出应用数据备份' in backup_ui and '不复制本地书籍/音频/视频文件本体' in backup_ui and '设备专属 URI 会被剔除' in backup_ui and '应用数据备份与恢复' in settings)
check("SAF export/import UI and settings entry are wired", 'ActivityResultContracts.CreateDocument' in backup_ui and 'ActivityResultContracts.OpenDocument' in backup_ui and 'onOpenBackupRestore()' in settings and 'onOpenBackupRestore = { navController.navigate(Screen.BackupRestore.route) }' in main)

failed = [name for name, passed in checks if not passed]
for name, passed in checks:
    print(("PASS" if passed else "FAIL") + "  " + name)
print(f"{len(checks) - len(failed)}/{len(checks)} Round 46 static assertions passed")
if failed:
    raise SystemExit(1)
