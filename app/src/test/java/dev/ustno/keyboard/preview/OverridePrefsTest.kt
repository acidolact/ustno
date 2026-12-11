// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class OverridePrefsTest {
    private val base: SharedPreferences = mock(SharedPreferences::class.java)

    @Test
    fun overriddenFloatWinsOverTheBase() {
        `when`(base.getFloat("a", 1f)).thenReturn(7f)
        assertEquals(2f, OverridePrefs(base, mapOf("a" to 2f)).getFloat("a", 1f), 0f)
    }

    @Test
    fun otherFloatsComeFromTheBase() {
        `when`(base.getFloat("b", 1f)).thenReturn(7f)
        assertEquals(7f, OverridePrefs(base, mapOf("a" to 2f)).getFloat("b", 1f), 0f)
    }

    @Test
    fun otherTypesComeFromTheBase() {
        `when`(base.getBoolean("flag", false)).thenReturn(true)
        assertTrue(OverridePrefs(base, mapOf("a" to 2f)).getBoolean("flag", false))
    }

    @Test
    fun containsKnowsTheOverrides() {
        `when`(base.contains("x")).thenReturn(false)
        val prefs = OverridePrefs(base, mapOf("a" to 2f))
        assertTrue(prefs.contains("a"))
        assertFalse(prefs.contains("x"))
    }

    @Test
    fun readingNeverOpensAnEditor() {
        val prefs = OverridePrefs(base, mapOf("a" to 2f))
        prefs.getFloat("a", 1f)
        prefs.getFloat("b", 1f)
        verify(base, never()).edit()
    }
}
