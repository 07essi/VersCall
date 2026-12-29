package com.pp.jiocall.security

import com.pp.jiocall.data.AppSettings
import com.pp.jiocall.ui.security.VersAppLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersAppLockTest {
    @Test
    fun pinHashIsDeterministicAndVerifies() {
        val hash = VersAppLock.hashPin("2468")
        assertNotEquals("2468", hash)
        assertEquals(64, hash.length)
        assertTrue(VersAppLock.verifyPin("2468", hash))
        assertFalse(VersAppLock.verifyPin("1357", hash))
        assertFalse(VersAppLock.verifyPin("", hash))
        assertFalse(VersAppLock.verifyPin("2468", ""))
    }

    @Test
    fun appSettingsDefaultsAndCopyPreserveAppLockFields() {
        val defaults = AppSettings()
        assertFalse(defaults.appLockEnabled)
        assertEquals("", defaults.appLockPinHash)
        assertTrue(defaults.appLockUseBiometric)

        val hash = VersAppLock.hashPin("9012")
        val updated = defaults.copy(
            appLockEnabled = true,
            appLockPinHash = hash,
            appLockUseBiometric = false,
        )
        assertTrue(updated.appLockEnabled)
        assertEquals(hash, updated.appLockPinHash)
        assertFalse(updated.appLockUseBiometric)
    }
}
