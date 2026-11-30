// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

/** Delayed actions which run when the test says so. */
internal class FakeTimers {
    class Timer(val delayMs: Long, val action: () -> Unit)

    val pending = mutableListOf<Timer>()

    val schedule: Schedule = { delayMs, action ->
        val timer = Timer(delayMs, action)
        pending.add(timer)
        val cancel: () -> Unit = { pending.remove(timer) }
        cancel
    }

    fun delays() = pending.map { it.delayMs }

    fun runNext() = pending.removeAt(0).action()
}
