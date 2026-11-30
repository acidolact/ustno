// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.layout

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WideEnterTest {
    // the widths HeliBoard gives the enter key in these files, times the factor
    @Test fun enterIsWiderInEveryFunctionalLayout() {
        val heliBoard = mapOf(
            "functional_keys.json" to 0.15f,
            "functional_keys_khipro.json" to 0.15f,
            "functional_keys_tablet.json" to 0.1f,
        )
        val files = File("src/main/assets/layouts/functional").listFiles().orEmpty()
        assertEquals(heliBoard.keys, files.map { it.name }.toSet())
        val action = Regex(""""label": "action", "width": ([0-9.]+)""")
        files.forEach { file ->
            val width = action.findAll(file.readText()).single().groupValues[1].toFloat()
            assertTrue(abs(width - WideEnter.widened(heliBoard.getValue(file.name))) < 0.00001f, file.name)
        }
    }

    // the bottom row of a phone: HeliBoard leaves half of it to the space bar
    @Test fun aSpaceBarWhichHadHalfTheRowStillCounts() {
        val enter = 0.2025f
        val space = 1f - 0.15f - 0.1f - 0.1f - enter
        assertTrue(WideEnter.spaceHadHalfTheRow(space, enter))
    }

    // with a language or emoji key it had less
    @Test fun aSmallSpaceBarIsStillSmall() {
        val enter = 0.2025f
        val space = 1f - 0.15f - 0.1f - 0.1f - 0.1f - enter
        assertFalse(WideEnter.spaceHadHalfTheRow(space, enter))
    }

    @Test fun withoutAnEnterKeyTheSpaceBarCountsAsItIs() {
        assertTrue(WideEnter.spaceHadHalfTheRow(0.5f, 0f))
        assertFalse(WideEnter.spaceHadHalfTheRow(0.45f, 0f))
    }
}
