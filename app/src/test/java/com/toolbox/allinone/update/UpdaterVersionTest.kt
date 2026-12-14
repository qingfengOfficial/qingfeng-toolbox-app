package com.toolbox.allinone.update

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM checks for the GitHub release version comparison.
 * No Android framework or network access is involved.
 */
class UpdaterVersionTest {

    @Test
    fun numericSegmentsCompareAsNumbers() {
        assertTrue(Updater.compareVersion("2.10", "2.9") > 0)
        assertTrue(Updater.compareVersion("2.3.1", "2.3") > 0)
        assertTrue(Updater.compareVersion("2.3", "2.3.0") == 0)
        assertTrue(Updater.compareVersion("v2.4", "2.3") > 0)
    }

    @Test
    fun releaseOutranksPrerelease() {
        assertTrue(Updater.compareVersion("2.3", "2.3-beta.1") > 0)
        assertTrue(Updater.compareVersion("2.3-beta.2", "2.3-beta.1") > 0)
        assertTrue(Updater.compareVersion("2.3-beta.1", "2.3") < 0)
        assertTrue(Updater.compareVersion("2.3.0", "2.3.0-rc.1") > 0)
    }

    @Test
    fun malformedVersionsFallBackToTextComparison() {
        assertTrue(Updater.compareVersion("abc", "abc") == 0)
        assertTrue(Updater.compareVersion("zzz", "aaa") > 0)
        assertTrue(Updater.compareVersion("aaa", "zzz") < 0)
    }
}
