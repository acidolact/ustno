// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

/** How the glow around the voice button behaves. */
enum class GlowMode {
    /** No recording, or nobody can see the button: nothing is animated. */
    OFF,

    /** Recording, with the animations of the system turned off: an even glow. */
    STEADY,

    PULSING;

    companion object {
        fun of(recording: Boolean, onScreen: Boolean, animationsEnabled: Boolean): GlowMode = when {
            !recording || !onScreen -> OFF
            animationsEnabled -> PULSING
            else -> STEADY
        }
    }
}
