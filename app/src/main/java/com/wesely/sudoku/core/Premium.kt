package com.wesely.sudoku.core

/**
 * Which variants are free. Classic and Killer are always free. Jigsaw and Diagonal X are
 * unlocked together by one one-time purchase in the Google Play build (the GitHub build has
 * everything unlocked).
 */
object Premium {
    val FREE: Set<Variant> = setOf(Variant.CLASSIC, Variant.KILLER)

    /** The variants that can be played, given whether the player owns the unlock. */
    fun available(owned: Boolean): Set<Variant> = if (owned) Variant.entries.toSet() else FREE
}

val Variant.isPremium: Boolean get() = this !in Premium.FREE
