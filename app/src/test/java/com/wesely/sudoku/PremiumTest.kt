package com.wesely.sudoku

import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Premium
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.core.isPremium
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PremiumTest {
    @Test
    fun classicAndKillerAreFree() {
        assertFalse(Variant.CLASSIC.isPremium)
        assertFalse(Variant.KILLER.isPremium)
        assertTrue(Variant.JIGSAW.isPremium)
        assertTrue(Variant.DIAGONAL.isPremium)
        assertEquals(setOf(Variant.CLASSIC, Variant.KILLER), Premium.available(owned = false))
        assertEquals(Variant.entries.toSet(), Premium.available(owned = true))
    }

    @Test
    fun dailyOnlyDrawsUnlockedVariants() {
        val free = Premium.available(owned = false)
        // Even with lots of Jigsaw play (e.g. before a refund), a locked variant never comes up.
        val played = mapOf(
            Daily.Pick(Variant.JIGSAW, Difficulty.HARD) to 200,
            Daily.Pick(Variant.CLASSIC, Difficulty.EASY) to 3,
        )
        for (w in listOf(Daily.weights(emptyMap(), free), Daily.weights(played, free))) {
            assertTrue(w.filterKeys { it.variant.isPremium }.values.all { it == 0.0 })
            val start = LocalDate.of(2027, 3, 1)
            repeat(500) { assertTrue(Daily.pick(start.plusDays(it.toLong()), w).variant in free) }
        }
        // Owners keep exactly the weights they had before premium existed.
        assertEquals(Daily.weights(played), Daily.weights(played, Premium.available(owned = true)))
    }
}
