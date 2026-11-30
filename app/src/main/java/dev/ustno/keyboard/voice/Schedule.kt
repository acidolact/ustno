// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

/** Runs an action after a delay and returns the function that cancels it. */
typealias Schedule = (delayMs: Long, action: () -> Unit) -> (() -> Unit)
