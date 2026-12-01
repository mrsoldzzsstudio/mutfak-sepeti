package com.mutfaksepeti.core.data.subscription

import android.app.Activity
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.mutfaksepeti.core.data.BuildConfig
import com.mutfaksepeti.core.domain.repository.SubscriptionRepository
import com.mutfaksepeti.core.model.EntitlementStatus
import com.mutfaksepeti.core.model.PaywallOfferings
import com.mutfaksepeti.core.model.PlanPeriod
import com.mutfaksepeti.core.model.SubscriptionPlan
import com.mutfaksepeti.core.model.SubscriptionTier
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.models.StoreTransaction
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class RevenueCatConfig(val apiKey: String) {
    val isConfigured: Boolean get() = apiKey.isNotBlank()
}

private val KEY_DEBUG_PREMIUM_OVERRIDE = booleanPreferencesKey("debug_premium_override")

/**
 * Local fallback [SubscriptionRepository] used whenever `REVENUECAT_ANDROID_API_KEY` is blank.
 * Persists the Debug Free/Premium switch in DataStore so paywall gates can be verified locally.
 */
class MockSubscriptionRepository(
    private val dataStore: DataStore<Preferences>,
) : SubscriptionRepository {

    override val isRevenueCatConfigured: Boolean = false

    override fun observeEntitlement(): Flow<EntitlementStatus> = dataStore.data
        .map { prefs ->
            val premium = prefs[KEY_DEBUG_PREMIUM_OVERRIDE] ?: false
            EntitlementStatus(
                tier = if (premium) SubscriptionTier.PREMIUM else SubscriptionTier.FREE,
                isDebugOverride = premium,
                activeProductId = if (premium) PaywallOfferings.Fallback.yearly.id else null,
                willRenew = false,
            )
        }
        .distinctUntilChanged()

    override suspend fun fetchOfferings(): PaywallOfferings = PaywallOfferings.Fallback

    override suspend fun purchase(activityHost: Any, plan: SubscriptionPlan): Result<EntitlementStatus> {
        dataStore.edit { it[KEY_DEBUG_PREMIUM_OVERRIDE] = true }
        return Result.success(
            EntitlementStatus(
                tier = SubscriptionTier.PREMIUM,
                isDebugOverride = true,
                activeProductId = plan.id,
                willRenew = false,
            ),
        )
    }

    override suspend fun restorePurchases(): Result<EntitlementStatus> {
        var isPremium = false
        dataStore.edit { prefs -> isPremium = prefs[KEY_DEBUG_PREMIUM_OVERRIDE] ?: false }
        return Result.success(
            EntitlementStatus(
                tier = if (isPremium) SubscriptionTier.PREMIUM else SubscriptionTier.FREE,
                isDebugOverride = isPremium,
            ),
        )
    }

    override suspend fun refreshEntitlement() = Unit

    override suspend fun setDebugPremiumOverride(enabled: Boolean?) {
        dataStore.edit { prefs ->
            if (enabled == null) prefs.remove(KEY_DEBUG_PREMIUM_OVERRIDE)
            else prefs[KEY_DEBUG_PREMIUM_OVERRIDE] = enabled
        }
    }
}

/**
 * Live RevenueCat + Google Play Billing [SubscriptionRepository] (ADR-0006).
 * Configures RevenueCat lazily with `REVENUECAT_ANDROID_API_KEY` and reads the `"premium"` entitlement.
 */
class RevenueCatSubscriptionRepository(
    context: Context,
    config: RevenueCatConfig,
    private val dataStore: DataStore<Preferences>,
) : SubscriptionRepository {

    override val isRevenueCatConfigured: Boolean = config.isConfigured

    private val liveStatus = MutableStateFlow(EntitlementStatus(SubscriptionTier.FREE))
    private var cachedPackages: Map<String, Package> = emptyMap()

    init {
        if (config.isConfigured && !Purchases.isConfigured) {
            Purchases.configure(
                PurchasesConfiguration.Builder(context.applicationContext, config.apiKey).build(),
            )
        }
    }

    override fun observeEntitlement(): Flow<EntitlementStatus> {
        val debugFlow = dataStore.data.map { prefs ->
            if (BuildConfig.DEBUG) prefs[KEY_DEBUG_PREMIUM_OVERRIDE] else null
        }
        return combine(liveStatus, debugFlow) { live, debugOverride ->
            when (debugOverride) {
                true -> EntitlementStatus(SubscriptionTier.PREMIUM, isDebugOverride = true, activeProductId = "debug_override")
                false -> EntitlementStatus(SubscriptionTier.FREE, isDebugOverride = true)
                null -> live
            }
        }.distinctUntilChanged()
    }

    override suspend fun fetchOfferings(): PaywallOfferings {
        if (!Purchases.isConfigured) return PaywallOfferings.Fallback
        val offerings = runCatching { awaitOfferings() }.getOrNull() ?: return PaywallOfferings.Fallback
        val current = offerings.current ?: return PaywallOfferings.Fallback

        val pkgMap = mutableMapOf<String, Package>()
        current.availablePackages.forEach { pkg -> pkgMap[pkg.identifier] = pkg }
        cachedPackages = pkgMap

        val yearlyPlan = current.annual?.toPlan(PlanPeriod.YEARLY) ?: PaywallOfferings.Fallback.yearly
        val monthlyPlan = current.monthly?.toPlan(PlanPeriod.MONTHLY) ?: PaywallOfferings.Fallback.monthly

        return PaywallOfferings(
            yearly = yearlyPlan,
            monthly = monthlyPlan,
            isLiveFromRevenueCat = current.annual != null || current.monthly != null,
        )
    }

    override suspend fun purchase(activityHost: Any, plan: SubscriptionPlan): Result<EntitlementStatus> {
        val activity = activityHost as? Activity
            ?: return Result.failure(IllegalArgumentException("Activity required for Google Play Billing"))
        if (!Purchases.isConfigured) {
            return Result.failure(IllegalStateException("RevenueCat is not configured"))
        }
        var pkg = cachedPackages[plan.packageId]
        if (pkg == null) {
            fetchOfferings()
            pkg = cachedPackages[plan.packageId]
        }
        if (pkg == null) {
            return Result.failure(IllegalStateException("Paket bulunamadı: ${plan.packageId}"))
        }
        return runCatching {
            val info = awaitPurchase(activity, pkg)
            val mapped = info.toEntitlementStatus()
            liveStatus.value = mapped
            mapped
        }
    }

    override suspend fun restorePurchases(): Result<EntitlementStatus> {
        if (!Purchases.isConfigured) {
            return Result.success(liveStatus.value)
        }
        return runCatching {
            val info = awaitRestore()
            val mapped = info.toEntitlementStatus()
            liveStatus.value = mapped
            mapped
        }
    }

    override suspend fun refreshEntitlement() {
        if (!Purchases.isConfigured) return
        runCatching { awaitCustomerInfo() }
            .onSuccess { info -> liveStatus.value = info.toEntitlementStatus() }
    }

    override suspend fun setDebugPremiumOverride(enabled: Boolean?) {
        if (!BuildConfig.DEBUG) return
        dataStore.edit { prefs ->
            if (enabled == null) prefs.remove(KEY_DEBUG_PREMIUM_OVERRIDE)
            else prefs[KEY_DEBUG_PREMIUM_OVERRIDE] = enabled
        }
    }

    private fun Package.toPlan(period: PlanPeriod): SubscriptionPlan {
        val price = product.price
        val monthlyEq = if (period == PlanPeriod.YEARLY && price.amountMicros > 0L) {
            val perMonth = (price.amountMicros / 1_000_000.0) / 12.0
            "%.2f".format(Locale.forLanguageTag("tr-TR"), perMonth) + " ₺"
        } else null
        val trialDays = product.defaultOption?.freePhase?.billingPeriod?.value ?: 0
        return SubscriptionPlan(
            id = product.id,
            packageId = identifier,
            period = period,
            priceFormatted = price.formatted,
            monthlyEquivalentFormatted = monthlyEq,
            hasFreeTrial = trialDays > 0,
            trialDays = trialDays,
        )
    }

    private fun CustomerInfo.toEntitlementStatus(): EntitlementStatus {
        val ent = entitlements[EntitlementStatus.ENTITLEMENT_ID]
        val active = ent?.isActive == true
        return EntitlementStatus(
            tier = if (active) SubscriptionTier.PREMIUM else SubscriptionTier.FREE,
            isDebugOverride = false,
            activeProductId = ent?.productIdentifier,
            willRenew = ent?.willRenew == true,
        )
    }

    private suspend fun awaitOfferings(): Offerings = suspendCancellableCoroutine { cont ->
        Purchases.sharedInstance.getOfferings(
            object : ReceiveOfferingsCallback {
                override fun onReceived(offerings: Offerings) {
                    if (cont.isActive) cont.resume(offerings)
                }
                override fun onError(error: PurchasesError) {
                    if (cont.isActive) cont.resumeWith(Result.failure(RuntimeException(error.message)))
                }
            },
        )
    }

    private suspend fun awaitCustomerInfo(): CustomerInfo = suspendCancellableCoroutine { cont ->
        Purchases.sharedInstance.getCustomerInfo(
            object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    if (cont.isActive) cont.resume(customerInfo)
                }
                override fun onError(error: PurchasesError) {
                    if (cont.isActive) cont.resumeWith(Result.failure(RuntimeException(error.message)))
                }
            },
        )
    }

    private suspend fun awaitRestore(): CustomerInfo = suspendCancellableCoroutine { cont ->
        Purchases.sharedInstance.restorePurchases(
            object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    if (cont.isActive) cont.resume(customerInfo)
                }
                override fun onError(error: PurchasesError) {
                    if (cont.isActive) cont.resumeWith(Result.failure(RuntimeException(error.message)))
                }
            },
        )
    }

    private suspend fun awaitPurchase(activity: Activity, pkg: Package): CustomerInfo =
        suspendCancellableCoroutine { cont ->
            Purchases.sharedInstance.purchase(
                PurchaseParams.Builder(activity, pkg).build(),
                object : PurchaseCallback {
                    override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                        if (cont.isActive) cont.resume(customerInfo)
                    }
                    override fun onError(error: PurchasesError, userCancelled: Boolean) {
                        if (cont.isActive) cont.resumeWith(Result.failure(RuntimeException(error.message)))
                    }
                },
            )
        }
}
