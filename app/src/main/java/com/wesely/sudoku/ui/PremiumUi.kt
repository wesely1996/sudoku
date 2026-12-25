package com.wesely.sudoku.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.billing.PremiumAccess
import com.wesely.sudoku.core.Premium
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.core.isPremium

/** Price shown before Google Play has told us the localised one. */
private const val FALLBACK_PRICE = "€1"

private val premiumNames = Variant.entries.filter { it.isPremium }.joinToString(" and ") { it.displayName }
private val freeNames = Premium.FREE.joinToString(" and ") { it.displayName }

/** Whether [v] can be played; recomposes when the purchase state changes. */
@Composable
fun rememberUnlocked(premium: PremiumAccess, v: Variant): Boolean {
    val owned by premium.owned.collectAsStateWithLifecycle()
    return !premium.canPurchase || owned || !v.isPremium
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** The unlock offer shown in place of a locked variant's levels. */
@Composable
fun UnlockCard(premium: PremiumAccess, variant: Variant, modifier: Modifier = Modifier) {
    val price by premium.price.collectAsStateWithLifecycle()
    val message by premium.message.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                "${variant.displayName} is a premium variant",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Unlock $premiumNames together with a one-time purchase. " +
                    "No ads, no subscription. $freeNames stay free, and How to play is free to try.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { activity?.let(premium::buy) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Unlock for ${price ?: FALLBACK_PRICE}", style = MaterialTheme.typography.titleSmall)
            }
            TextButton(onClick = premium::restore, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Restore purchase")
            }
            message?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Full screen for routes that open a locked variant (its levels or a level). */
@Composable
fun LockedVariantScreen(app: SudokuApp, variant: Variant, onBack: () -> Unit) {
    Scaffold(
        topBar = { SimpleTopBar(variant.displayName, onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            UnlockCard(app.premium, variant, Modifier.widthIn(max = 520.dp))
        }
    }
}

/** The Settings card of the Play build: state of the unlock, buy and restore. */
@Composable
fun PremiumSettingsCard(premium: PremiumAccess) {
    val owned by premium.owned.collectAsStateWithLifecycle()
    val price by premium.price.collectAsStateWithLifecycle()
    val message by premium.message.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (owned) Icons.Filled.CheckCircle else Icons.Outlined.Lock, null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(premiumNames, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (owned) "Unlocked. Thanks for your support!" else "One-time purchase · ${price ?: FALLBACK_PRICE}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (!owned) {
        Spacer(Modifier.height(12.dp))
        Button(onClick = { activity?.let(premium::buy) }, modifier = Modifier.fillMaxWidth()) {
            Text("Unlock for ${price ?: FALLBACK_PRICE}")
        }
    }
    TextButton(onClick = premium::restore, modifier = Modifier.fillMaxWidth()) { Text("Restore purchase") }
    message?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
