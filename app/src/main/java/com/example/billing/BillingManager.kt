package com.example.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingState(
    val isConnected: Boolean = false,
    val isPremiumUnlocked: Boolean = false,
    val formattedPrice: String? = null,
    val isProcessing: Boolean = false,
    val message: String? = null,
)

/**
 * Manages the one-time non-consumable Google Play Billing purchase (`premium_themes_unlock`)
 * using Play Billing Library v7.1.1 (v6+ compatible).
 *
 * Persists verified purchases to Jetpack DataStore via [onPremiumUnlocked] so premium themes
 * remain unlocked permanently even when the device is 100% offline.
 */
class BillingManager(
    context: Context,
    private val onPremiumUnlocked: suspend () -> Unit,
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _billingState = MutableStateFlow(BillingState())
    val billingState: StateFlow<BillingState> = _billingState.asStateFlow()

    private var productDetails: ProductDetails? = null
    private var billingClient: BillingClient? = null

    init {
        connect()
    }

    fun syncPersistedUnlock(unlocked: Boolean) {
        if (unlocked) {
            _billingState.update { it.copy(isPremiumUnlocked = true) }
        }
    }

    fun connect() {
        if (billingClient != null) return

        val pendingParams = PendingPurchasesParams.newBuilder()
            .enableOneTimeProducts()
            .build()

        val client = BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(pendingParams)
            .build()

        billingClient = client
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _billingState.update { it.copy(isConnected = true, message = null) }
                    queryProductDetails()
                    restorePurchases()
                } else {
                    _billingState.update {
                        it.copy(
                            isConnected = false,
                            message = "Google Play Billing unavailable offline",
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                _billingState.update { it.copy(isConnected = false) }
            }
        })
    }

    fun queryProductDetails() {
        val client = billingClient ?: return
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_PREMIUM_THEMES)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        client.queryProductDetailsAsync(params) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK && detailsList.isNotEmpty()) {
                val details = detailsList.firstOrNull { it.productId == PRODUCT_PREMIUM_THEMES }
                productDetails = details
                val price = details?.oneTimePurchaseOfferDetails?.formattedPrice
                _billingState.update { it.copy(formattedPrice = price) }
            }
        }
    }

    fun restorePurchases() {
        val client = billingClient ?: return
        if (!client.isReady) {
            _billingState.update {
                it.copy(message = "Connect to Google Play to restore purchases")
            }
            return
        }

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val match = purchases.firstOrNull { purchase ->
                    purchase.products.contains(PRODUCT_PREMIUM_THEMES) &&
                        purchase.purchaseState == Purchase.PurchaseState.PURCHASED
                }
                if (match != null) {
                    handlePurchasedItem(match)
                }
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity) {
        val client = billingClient
        val details = productDetails
        if (client == null || !client.isReady) {
            _billingState.update {
                it.copy(message = "Google Play Store unavailable. Connect online to unlock.")
            }
            return
        }
        if (details == null) {
            queryProductDetails()
            _billingState.update {
                it.copy(message = "Product '$PRODUCT_PREMIUM_THEMES' not yet loaded from Play Console.")
            }
            return
        }

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        _billingState.update { it.copy(isProcessing = true, message = null) }
        val result = client.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _billingState.update {
                it.copy(
                    isProcessing = false,
                    message = result.debugMessage.ifBlank { "Unable to start purchase flow" },
                )
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { purchase ->
                    if (purchase.products.contains(PRODUCT_PREMIUM_THEMES)) {
                        when (purchase.purchaseState) {
                            Purchase.PurchaseState.PURCHASED -> handlePurchasedItem(purchase)
                            Purchase.PurchaseState.PENDING -> _billingState.update {
                                it.copy(isProcessing = false, message = "Purchase pending confirmation")
                            }
                            else -> _billingState.update { it.copy(isProcessing = false) }
                        }
                    }
                }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingState.update { it.copy(isProcessing = false, message = null) }
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                restorePurchases()
                _billingState.update { it.copy(isProcessing = false) }
            }

            else -> {
                _billingState.update {
                    it.copy(
                        isProcessing = false,
                        message = result.debugMessage.ifBlank { "Purchase could not be completed" },
                    )
                }
            }
        }
    }

    private fun handlePurchasedItem(purchase: Purchase) {
        val client = billingClient
        if (!purchase.isAcknowledged && client != null && client.isReady) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            client.acknowledgePurchase(ackParams) { ackResult ->
                if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    markUnlocked()
                } else {
                    _billingState.update {
                        it.copy(isProcessing = false, message = "Failed to acknowledge purchase")
                    }
                }
            }
        } else {
            markUnlocked()
        }
    }

    private fun markUnlocked() {
        scope.launch {
            onPremiumUnlocked()
            _billingState.update {
                it.copy(
                    isPremiumUnlocked = true,
                    isProcessing = false,
                    message = "All premium themes unlocked",
                )
            }
        }
    }

    fun clearMessage() {
        _billingState.update { it.copy(message = null) }
    }

    fun release() {
        billingClient?.endConnection()
        billingClient = null
        scope.cancel()
    }

    companion object {
        const val PRODUCT_PREMIUM_THEMES = "premium_themes_unlock"
    }
}
