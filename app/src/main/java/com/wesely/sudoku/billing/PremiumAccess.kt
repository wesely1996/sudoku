package com.wesely.sudoku.billing

import android.app.Activity
import com.wesely.sudoku.core.Premium
import com.wesely.sudoku.core.Variant
import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the premium variants (Jigsaw, Diagonal X) are unlocked, and how to buy them.
 * Each distribution flavor provides its own implementation through `Distribution.premium`:
 * github unlocks everything, play uses Google Play Billing.
 */
interface PremiumAccess {
    /** True when the premium variants are unlocked. */
    val owned: StateFlow<Boolean>

    /** The store's localised price ("€1.00"), or null while it isn't known. */
    val price: StateFlow<String?>

    /** A short status for the player ("Purchase pending", an error), or null. */
    val message: StateFlow<String?>

    /** False when there is nothing to buy (everything is already free). */
    val canPurchase: Boolean

    /** Opens the store's purchase sheet. */
    fun buy(activity: Activity)

    /** Asks the store again which purchases the player owns. */
    fun restore()

    fun clearMessage()

    fun isUnlocked(v: Variant): Boolean = !canPurchase || v in Premium.available(owned.value)

    fun available(): Set<Variant> = if (canPurchase) Premium.available(owned.value) else Variant.entries.toSet()
}
