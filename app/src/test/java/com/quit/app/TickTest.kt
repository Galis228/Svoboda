package com.quit.app

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TickTest {
    @Test fun nextTickHitsDayBoundary() {
        val now = 1_800_000_000_000L + 7 * MIN   // 7 min past a quarter-hour mark (UTC)
        val h = Habit(quitAt = now - (3 * DAY + 23 * HOUR + 55 * MIN))   // day 4 starts in 5 min
        val t = WidgetTicker.nextTick(AppData(onboarded = true, habits = listOf(h)), now)
        println("day boundary in ${(t - now) / 1000}s")
        assertTrue(t - now in (5 * MIN)..(5 * MIN + 2000))
    }
    @Test fun nextTickAtMost15Min() {
        val now = 1_800_000_000_000L + 2 * MIN
        val h = Habit(quitAt = now - 5 * DAY - 2 * HOUR)
        val t = WidgetTicker.nextTick(AppData(onboarded = true, habits = listOf(h)), now)
        println("regular tick in ${(t - now) / 1000}s")
        assertTrue(t - now <= 15 * MIN + 2000)
    }
    @Test fun firstDayHourly() {
        val now = 1_800_000_000_000L
        val h = Habit(quitAt = now - 2 * HOUR - 50 * MIN)
        val t = WidgetTicker.nextTick(AppData(onboarded = true, habits = listOf(h)), now)
        println("hour boundary in ${(t - now) / 1000}s")
        assertTrue(t - now in (10 * MIN)..(10 * MIN + 2000))
    }
}
