from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
media = ROOT / 'app/src/main/java/com/toolbox/allinone/media'
player = (media / 'MediaPlayerScreen.kt').read_text(encoding='utf-8')
network = (media / 'MusicNetworkPolicy.kt').read_text(encoding='utf-8')
coordinator = (media / 'MusicOnlineQueueCoordinator.kt').read_text(encoding='utf-8')
resolver = (media / 'MusicPlaybackResolver.kt').read_text(encoding='utf-8')

checks = [
    ('lyric fallback propagates coroutine cancellation', 'catch (cancelled: CancellationException)' in player and 'throw cancelled' in player and 'LrcLibLyricsClient.syncedLrc' in player),
    ('lyric fallback treats ordinary provider failures as a miss', 'catch (_: Throwable)' in player and 'LrcLibLyricsClient.syncedLrc' in player),
    ('network validation distinguishes INTERNET from VALIDATED', 'NET_CAPABILITY_INTERNET' in network and 'NET_CAPABILITY_VALIDATED' in network),
    ('online requests are gated by validated connectivity', 'if (!hasValidatedInternet(context)) return false' in network),
    ('Wi-Fi-only mode remains enforced after validation', 'WIFI_ONLY -> type(context) == Type.WIFI' in network),
    ('prefetch remains disabled when online access is unavailable', '!MusicNetworkPolicy.canUseOnline(context)' in (media / 'MusicQueuePrefetcher.kt').read_text(encoding='utf-8')),
    ('queue resolver preserves cancellation', 'catch (cancelled: CancellationException)' in coordinator and 'throw cancelled' in coordinator),
    ('playback resolver preserves cancellation', 'catch (cancelled: CancellationException)' in resolver and 'throw cancelled' in resolver),
]
for label, ok in checks:
    print(('PASS' if ok else 'FAIL') + ' | ' + label)
failed = [label for label, ok in checks if not ok]
print(f'Round83 resilience checks: {len(checks)-len(failed)}/{len(checks)} passed')
if failed:
    raise SystemExit(1)
