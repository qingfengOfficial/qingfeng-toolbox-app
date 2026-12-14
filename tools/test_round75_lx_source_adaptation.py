from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / 'app/src/main/java/com/toolbox/allinone/media'

class Round75LxSourceAdaptationTests(unittest.TestCase):
    def read(self, name):
        return (MEDIA / name).read_text(encoding='utf-8')

    def test_quality_policy_has_lx_quality_ladder(self):
        src = self.read('LxQualityPolicy.kt')
        self.assertIn('flac24bit', src)
        self.assertIn('flac', src)
        self.assertIn('320k', src)
        self.assertIn('192k', src)
        self.assertIn('128k', src)
        self.assertIn('fun select(requested: String, supported: List<String>)', src)

    def test_quality_negotiated_for_each_script(self):
        src = self.read('LxRuntime.kt')
        self.assertIn('LxQualityPolicy.select(quality, sourceMeta.qualitys)', src)
        self.assertIn('ResolvedCandidate(url.trim(), src.name, sourceId, sourceQuality)', src)
        self.assertIn('matchingSourceId(itemSource, metas)', src)

    def test_js_http_bridge_preserves_non_2xx_response(self):
        src = self.read('LxJsEngine.kt')
        self.assertIn('if (code <= 0)', src)
        self.assertIn('ok: !!ok', src)
        self.assertNotIn("if (!ok) { try { cb(new Error", src)

    def test_http_429_honors_retry_after_and_cools_host(self):
        src = self.read('LxJsEngine.kt')
        self.assertIn('response.code == 429', src)
        self.assertIn('parseRetryAfterSeconds(response.header("Retry-After"))', src)
        self.assertIn('SystemClock.elapsedRealtime()', src)
        self.assertIn('MAX_RATE_LIMIT_COOLDOWN_SECONDS', src)
        self.assertIn('hostRateLimits[targetHost]', src)
        self.assertIn('val hostRateLimits = ConcurrentHashMap<String, HostRateLimit>()', src)
        self.assertIn('private companion object', src)

    def test_cross_source_search_runs_concurrently(self):
        src = self.read('MusicPlaybackResolver.kt')
        self.assertIn('val kwTask = async', src)
        self.assertIn('val qqTask = async', src)
        self.assertIn('val kgTask = async', src)
        self.assertIn('val ncmTask = async', src)
        self.assertIn('tasks.awaitAll().flatten()', src)

    def test_no_undefined_kugou_native_method_reference(self):
        src = self.read('MusicPlaybackResolver.kt')
        self.assertNotIn('LxMusicResolver.kugouPlayUrl', src)
        self.assertIn('LxRuntime.resolveUrlAll(context, bestKg.copy(platform = "kg"), quality)', src)

    def test_candidate_match_checks_artist_album_duration_and_version(self):
        src = self.read('LxMusicMatching.kt')
        for needle in ('artistPenalty', 'albumPenalty', 'durationPenalty', 'versionMismatch'):
            self.assertIn(needle, src)
        self.assertIn('return 10_000', src)
        self.assertIn('containsVersionMarker', src)
        self.assertIn('else -> 56', src)
        self.assertIn('else -> 60', src)

    def test_queue_prefetch_starts_with_next_song(self):
        src = self.read('MusicQueuePrefetcher.kt')
        self.assertIn('ordered.add(song)', src)
        self.assertIn('add(listOf(limited.first()))', src)
        self.assertIn('playbackGeneration', src)

    def test_no_upstream_application_runtime_added(self):
        build_files = list(ROOT.glob('settings.gradle*')) + list(ROOT.glob('build.gradle*'))
        text = '\n'.join(p.read_text(encoding='utf-8', errors='ignore') for p in build_files)
        self.assertNotIn('react-native', text.lower())
        self.assertNotIn('lx-music-mobile', text.lower())

if __name__ == '__main__':
    unittest.main(verbosity=2)
