package com.wesely.sudoku.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.wesely.sudoku.BuildConfig
import com.wesely.sudoku.data.AppStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The premium unlock through Google Play Billing: one one-time product
 * ([BuildConfig.PREMIUM_PRODUCT_ID]) that unlocks Jigsaw and Diagonal X.
 *
 * The app never talks to a server itself: the billing library talks to the Play Store app on
 * the device. The last known ownership is cached in [AppStore.premiumOwned] so the unlock works
 * offline; it is refreshed from Play at every start (which also removes it after a refund).
 */
class PlayPremium(context: Context, private val store: AppStore) : PremiumAccess, PurchasesUpdatedListener {
    private val productId = BuildConfig.PREMIUM_PRODUCT_ID

    private val _owned = MutableStateFlow(store.premiumOwned)
    override val owned: StateFlow<Boolean> = _owned.asStateFlow()

    private val _price = MutableStateFlow<String?>(null)
    override val price: StateFlow<String?> = _price.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    override val message: StateFlow<String?> = _message.asStateFlow()

    override val canPurchase = true

    private var product: ProductDetails? = null

    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    init {
        connect()
    }

    /** Connects to Play if needed, then runs [then]. A failure is only reported when there is a [then]. */
    private fun connect(then: (() -> Unit)? = null) {
        if (client.isReady) {
            then?.invoke()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingResponseCode.OK) {
                    queryProduct()
                    queryPurchases()
                    then?.invoke()
                } else if (then != null) {
                    _message.value = errorText(result)
                }
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private fun queryProduct(then: (ProductDetails?) -> Unit = {}) {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()
        client.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingResponseCode.OK) {
                product = details.productDetailsList.firstOrNull { it.productId == productId }
                _price.value = product?.oneTimePurchaseOfferDetails?.formattedPrice
            }
            then(product)
        }
    }

    /** Play's list of owned purchases is the source of truth: it also reflects refunds. */
    private fun queryPurchases(then: (BillingResult) -> Unit = {}) {
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingResponseCode.OK) handle(purchases, complete = true)
            then(result)
        }
    }

    private fun handle(purchases: List<Purchase>, complete: Boolean) {
        val ours = purchases.filter { productId in it.products }
        val bought = ours.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        // Purchases must be acknowledged within 3 days or Play refunds them.
        bought.filterNot { it.isAcknowledged }.forEach { p ->
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { }
        }
        if (bought.isNotEmpty()) {
            setOwned(true)
            _message.value = null
        } else if (complete) {
            setOwned(false)
        }
        if (bought.isEmpty() && ours.any { it.purchaseState == Purchase.PurchaseState.PENDING }) {
            _message.value = "Purchase pending. The variants unlock as soon as the payment goes through."
        }
    }

    private fun setOwned(value: Boolean) {
        _owned.value = value
        store.premiumOwned = value
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK -> handle(purchases.orEmpty(), complete = false)
            BillingResponseCode.ITEM_ALREADY_OWNED -> queryPurchases()
            BillingResponseCode.USER_CANCELED -> Unit
            else -> _message.value = errorText(result)
        }
    }

    override fun buy(activity: Activity) {
        _message.value = if (client.isReady) null else "Connecting to Google Play…"
        connect {
            val known = product
            if (known != null) launch(activity, known) else queryProduct { details -> launch(activity, details) }
        }
    }

    private fun launch(activity: Activity, details: ProductDetails?) {
        if (details == null) {
            _message.value = "The unlock isn't available from Google Play right now. Try again later."
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()),
            )
            .build()
        _message.value = null
        activity.runOnUiThread {
            val result = client.launchBillingFlow(activity, params)
            if (result.responseCode != BillingResponseCode.OK && result.responseCode != BillingResponseCode.USER_CANCELED) {
                _message.value = errorText(result)
            }
        }
    }

    override fun restore() {
        _message.value = null
        connect {
            queryProduct()
            queryPurchases { result ->
                _message.value = when {
                    result.responseCode != BillingResponseCode.OK -> errorText(result)
                    _owned.value -> "Purchase restored. Thanks for your support!"
                    _message.value == null -> "No purchase found for this Google account."
                    else -> _message.value
                }
            }
        }
    }

    override fun clearMessage() {
        _message.value = null
    }

    private fun errorText(result: BillingResult): String = when (result.responseCode) {
        BillingResponseCode.SERVICE_UNAVAILABLE, BillingResponseCode.SERVICE_DISCONNECTED,
        BillingResponseCode.NETWORK_ERROR -> "Couldn't reach Google Play. Check your connection and try again."
        BillingResponseCode.BILLING_UNAVAILABLE -> "Purchases aren't available on this device."
        else -> "The purchase didn't go through (code ${result.responseCode})."
    }
}
