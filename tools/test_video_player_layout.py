from pathlib import Path
p = Path(__file__).resolve().parents[1] / 'app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt'
s = p.read_text(encoding='utf-8')
checks = {
    'portrait player uses a dedicated 16:9 cinema frame': '.clip(RoundedCornerShape(18.dp))\n                    .background(Color.Black)\n                    .aspectRatio(16f / 9f)' in s,
    'player view fills the bounded cinema frame': 'modifier = Modifier.fillMaxSize(),\n                    factory = { viewContext ->\n                        PlayerView(viewContext)' in s,
    'metadata is grouped into horizontally scrollable chips': 'Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState())' in s,
    'primary play/pause action is prominent': 'Modifier.size(58.dp)' in s and 'if (player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow' in s,
    'previous and next controls remain available': 'contentDescription = "上一条"' in s and 'contentDescription = "下一条"' in s,
    'seek controls remain available': 'contentDescription = "后退十秒"' in s and 'contentDescription = "前进十秒"' in s,
    'progress displays current and total time': 'formatVideoTime(livePositionMs)' in s and 'formatVideoTime(duration)' in s,
    'settings actions scroll horizontally instead of compressing': 'Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp))' in s,
    'audio, subtitle, quality and aspect controls remain connected': 'showVideoQuality = true' in s and 'showAudioTracks = true' in s and 'showSubtitleTracks = true' in s and 'showAspectMenu = true' in s,
    'auto-next and sleep timer remain present': '自动播放下一条' in s and 'showSleepTimer = true' in s,
    'fullscreen player branch remains present': 'if (isFullscreen) {' in s and 'onClick = onToggleFullscreen' in s and 'contentDescription = "退出全屏"' in s,
    'playback failure retry remains present': '重试播放' in s and 'player.prepare()' in s,
}
failed = []
for label, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + '  ' + label)
    if not ok: failed.append(label)
print(f'\n{len(checks)-len(failed)}/{len(checks)} video-player layout assertions passed.')
raise SystemExit(1 if failed else 0)
