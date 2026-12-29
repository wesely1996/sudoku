package com.wesely.sudoku

import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Reminder
import com.wesely.sudoku.core.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderTest {
    @Test
    fun firesAtTheNextReminderTime() {
        val nine = 9 * 60
        assertEquals(LocalDateTime.of(2027, 1, 5, 9, 0), Reminder.next(LocalDateTime.of(2027, 1, 5, 7, 30), nine))
        // Past today's time (or exactly on it): tomorrow.
        assertEquals(LocalDateTime.of(2027, 1, 6, 9, 0), Reminder.next(LocalDateTime.of(2027, 1, 5, 9, 0), nine))
        assertEquals(LocalDateTime.of(2027, 1, 1, 20, 15), Reminder.next(LocalDateTime.of(2026, 12, 31, 22, 0), 20 * 60 + 15))
        assertEquals("09:00", Reminder.label(nine))
        assertEquals("20:15", Reminder.label(20 * 60 + 15))
    }

    @Test
    fun saysNothingOnceTodaysDailyIsSolved() {
        val day = LocalDate.of(2027, 1, 5)
        val pick = Daily.Pick(Variant.KILLER, Difficulty.MEDIUM)
        assertNull(Reminder.message(day, pick, solvedToday = true, streak = 3))
        val msg = Reminder.message(day, pick, solvedToday = false, streak = 3)!!
        assertTrue("Killer · Medium" in msg && "3-day streak" in msg)
        assertTrue("streak" !in Reminder.message(day, pick, solvedToday = false, streak = 0)!!)
    }
}
