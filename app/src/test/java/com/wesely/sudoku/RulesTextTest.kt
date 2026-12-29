package com.wesely.sudoku

import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.core.VariantRules
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTextTest {
    @Test
    fun everyVariantExplainsItsRules() {
        for (v in Variant.entries) {
            val rules = VariantRules.rules(v).joinToString(" ")
            assertTrue(v.name, rules.isNotBlank())
            val digits = when (v) {
                Variant.MINI -> "1–6"
                Variant.JIGSAW -> "1–12"
                else -> "1–9"
            }
            assertTrue("${v.name} names its numbers", digits in rules)
        }
        assertTrue("cage" in VariantRules.rules(Variant.KILLER).joinToString(" "))
        assertTrue("diagonal" in VariantRules.rules(Variant.DIAGONAL).joinToString(" "))
        assertTrue("region" in VariantRules.rules(Variant.JIGSAW).joinToString(" "))
        // The star line names this game's 4th-star time.
        assertTrue("under 15 minutes" in VariantRules.scoring(Variant.CLASSIC, Difficulty.EXPERT).joinToString(" "))
    }
}
