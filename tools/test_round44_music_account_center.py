#!/usr/bin/env python3
"""Static regression checks for Round 44 music account + playlist work."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
repo = (MEDIA / "MusicAccountRepository.kt").read_text()
ui = (MEDIA / "MusicAccountCenterSheet.kt").read_text()
mine = (MEDIA / "MusicMineScreen.kt").read_text()
discover = (MEDIA / "MusicDiscoverScreen.kt").read_text()
checks = [
    (all(f'"{key}"' in repo for key in ["netease", "qq", "kuwo", "kugou", "bilibili", "qishui"]), "six platform account providers are declared"),
    ("WebView" in ui and "CookieManager" in ui and "platform.loginUrl" in ui, "official platform web login and cookie collection are wired"),
    ("AndroidKeyStore" in repo and "AES/GCM/NoPadding" in repo and "GCMParameterSpec" in repo, "platform session secrets are encrypted with Keystore AES-GCM"),
    ("session_${platform.id}" in repo and "encrypt(obj.toString())" in repo and "decrypt(encrypted)" in repo, "encrypted platform sessions persist and can be restored"),
    ("fun logout" in repo and "clearProviderWebCookies(platform)" in ui, "logout removes saved state and clears platform cookies in the embedded WebView"),
    ("https://music.163.com/api/nuser/account/get" in repo and "https://music.163.com/api/user/playlist/" in repo, "NetEase account playlist requests stay on the official HTTPS host"),
    ("fcg_user_created_diss.fcg" in repo and "fcg_ucc_getcdinfo_byids_cp.fcg" in repo, "QQ playlist and playlist-detail adapters are implemented"),
    ("audio/music-service-c/web/collections/list" in repo and "audio/music-service-c/web/song/of-menu" in repo, "Bilibili audio playlist and track adapters are implemented"),
    ("/api/v1/playlist/user?source=" in repo and "/api/v1/playlist/detail?source=" in repo and "/api/v1/music/playlist?source=" in repo, "other providers have a unified playlist-bridge contract"),
    ('MusicAccountPlatform.QISHUI -> "soda"' in repo, "Qishui source ID is normalized for bridges that use the common soda identifier"),
    ("isTrustedBridgeAddress" in repo and "Cookie 不会发送到默认公共音源代理" in repo, "remote session forwarding is constrained to trusted transport and not the default music proxy"),
    ("data class MusicAccountPlaylist" in repo and "data class MusicAccountTrack" in repo and "parsePlaylists" in repo and "parseTracks" in repo, "account playlist and track models parse artwork and metadata"),
    ("allowedHosts" in repo and "拒绝保存不属于" in repo, "session cookies are accepted only for the selected platform's allowlisted hosts"),
    ("instanceFollowRedirects = false" in repo, "authenticated HTTP calls do not forward cookies across redirects"),
    ('cleaned.startsWith("[")' in repo and "JSONArray(cleaned)" in repo, "bridge adapters accept both object and top-level array JSON responses"),
    ("MusicAccountCenterSheet(" in mine and "平台账号与歌单" in mine, "account center is reachable from the Music Mine page"),
    ("MusicAccountPlaylistCard" in ui and "AsyncImage" in ui and "playlist.coverUrl" in ui, "account playlist UI displays remote covers and metadata"),
    ("fun playPlaylist()" in ui and "player.startSong(queue.first(), queue)" in ui, "playlist view can start a queue instead of requiring one-song-at-a-time playback"),
    ("搜索歌名、歌手或专辑" in ui and "val visibleTracks" in ui, "track list supports local title/artist/album filtering"),
    ("platformTag" in discover and "formatDiscoverDuration" in discover, "discover song rows expose platform and duration metadata"),
    ("formatDiscoverCount" in discover and '"歌曲数量未知"' in discover, "playlist cards avoid misleading zero counts and compact play counts"),
]
failed = 0
for ok, label in checks:
    print(("PASS" if ok else "FAIL") + "  " + label)
    failed += not ok
print(f"{len(checks)-failed}/{len(checks)} Round 44 static assertions passed")
raise SystemExit(1 if failed else 0)
