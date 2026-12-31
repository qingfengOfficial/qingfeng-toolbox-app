package com.toolbox.allinone.core.permission

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionVersionPolicyTest {
    @Test
    fun audioLibraryUsesReadMediaAudioOn33AndStorageBelow() {
        assertEquals(listOf(Manifest.permission.READ_MEDIA_AUDIO), PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.AUDIO_LIBRARY, 33))
        assertEquals(listOf(Manifest.permission.READ_MEDIA_AUDIO), PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.AUDIO_LIBRARY, 35))
        assertEquals(listOf(Manifest.permission.READ_EXTERNAL_STORAGE), PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.AUDIO_LIBRARY, 32))
        assertEquals(listOf(Manifest.permission.READ_EXTERNAL_STORAGE), PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.AUDIO_LIBRARY, 29))
    }

    @Test
    fun notificationRuntimePermissionOnlyOn33Plus() {
        assertTrue(PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.ALARM, 33).contains(Manifest.permission.POST_NOTIFICATIONS))
        assertTrue(PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.ALARM, 32).isEmpty())
        assertTrue(PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.STEPS, 29).contains(Manifest.permission.ACTIVITY_RECOGNITION))
        assertTrue(PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.STEPS, 28).isEmpty())
    }

    @Test
    fun specialPermissionVersionThresholds() {
        assertFalse(PermissionCenter.requiresExactAlarm(30))
        assertTrue(PermissionCenter.requiresExactAlarm(31))
        assertFalse(PermissionCenter.requiresFullScreenIntent(33))
        assertTrue(PermissionCenter.requiresFullScreenIntent(34))
        assertFalse(PermissionCenter.requiresAllFilesAccess(29))
        assertTrue(PermissionCenter.requiresAllFilesAccess(30))
        assertFalse(PermissionCenter.requiresInstallUnknownApps(25))
        assertTrue(PermissionCenter.requiresInstallUnknownApps(26))
    }

    @Test
    fun allModulesHaveDescriptionsAndSpecialSettingsWhereExpected() {
        val reqs = PermissionCenter.allRequirements(35)
        assertEquals(PermissionCenter.Module.entries.size, reqs.size)
        for (req in reqs) {
            assertTrue(req.title.isNotBlank())
            assertTrue(req.reason.isNotBlank())
            assertFalse(req.module.name.isBlank())
        }
        assertTrue(PermissionCenter.requirement(PermissionCenter.Module.ALL_FILES, 35).needsAllFilesAccess)
        assertFalse(PermissionCenter.requirement(PermissionCenter.Module.ALL_FILES, 29).needsAllFilesAccess)
        assertTrue(PermissionCenter.requirement(PermissionCenter.Module.INSTALL_APPS, 35).needsInstallUnknownApps)
        assertTrue(PermissionCenter.requirement(PermissionCenter.Module.ALARM, 35).needsExactAlarm)
        assertTrue(PermissionCenter.requirement(PermissionCenter.Module.ALARM, 35).needsFullScreenIntent)
        assertTrue(PermissionCenter.requirement(PermissionCenter.Module.ALARM, 35).needsSpecialSettings)
        assertFalse(PermissionCenter.requirement(PermissionCenter.Module.ALARM, 29).needsSpecialSettings)
        assertFalse(PermissionCenter.requirement(PermissionCenter.Module.CAMERA, 35).needsSpecialSettings)
    }

    @Test
    fun allFilesOnAndroid10UsesLegacyStorageRuntimeWhileAndroid11UsesSpecialAccess() {
        val legacy = PermissionCenter.requirement(PermissionCenter.Module.ALL_FILES, 29)
        assertEquals(
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
            legacy.runtimePermissions,
        )
        assertFalse(legacy.needsAllFilesAccess)
        assertTrue(PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.ALL_FILES, 30).isEmpty())
        val modern = PermissionCenter.requirement(PermissionCenter.Module.ALL_FILES, 30)
        assertTrue(modern.runtimePermissions.isEmpty())
        assertTrue(modern.needsAllFilesAccess)
    }

    @Test
    fun weatherAllowsApproximateLocationOnlyFromAndroid12() {
        assertTrue(PermissionCenter.requirement(PermissionCenter.Module.WEATHER, 31).anyRuntimePermission)
        assertFalse(PermissionCenter.requirement(PermissionCenter.Module.WEATHER, 30).anyRuntimePermission)
    }
}
