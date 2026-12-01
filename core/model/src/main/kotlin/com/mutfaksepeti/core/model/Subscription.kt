package com.mutfaksepeti.core.model

enum class SubscriptionTier { FREE, PREMIUM }

enum class PlanPeriod { MONTHLY, YEARLY }

/**
 * One purchasable plan shown on the Turkish Paywall.
 * Populated dynamically from RevenueCat Offerings when configured, or D9 fallback pricing otherwise.
 */
data class SubscriptionPlan(
    val id: String,
    val packageId: String,
    val period: PlanPeriod,
    /** Localized display price, e.g. "599 ₺" or "79 ₺". */
    val priceFormatted: String,
    /** Monthly equivalent for yearly plans, e.g. "49,92 ₺". */
    val monthlyEquivalentFormatted: String? = null,
    val hasFreeTrial: Boolean = false,
    val trialDays: Int = 0,
)

data class PaywallOfferings(
    val yearly: SubscriptionPlan,
    val monthly: SubscriptionPlan,
    val isLiveFromRevenueCat: Boolean,
) {
    companion object {
        /** Confirmed decision D9 fallback pricing when RevenueCat is not configured or offline. */
        val Fallback = PaywallOfferings(
            yearly = SubscriptionPlan(
                id = "premium_yearly",
                packageId = "\$rc_annual",
                period = PlanPeriod.YEARLY,
                priceFormatted = "599 ₺",
                monthlyEquivalentFormatted = "49,92 ₺",
                hasFreeTrial = true,
                trialDays = 7,
            ),
            monthly = SubscriptionPlan(
                id = "premium_monthly",
                packageId = "\$rc_monthly",
                period = PlanPeriod.MONTHLY,
                priceFormatted = "79 ₺",
                monthlyEquivalentFormatted = null,
                hasFreeTrial = false,
                trialDays = 0,
            ),
            isLiveFromRevenueCat = false,
        )
    }
}

/**
 * Current entitlement status for the single `premium` entitlement (ADR-0006).
 */
data class EntitlementStatus(
    val tier: SubscriptionTier = SubscriptionTier.FREE,
    val isDebugOverride: Boolean = false,
    val activeProductId: String? = null,
    val willRenew: Boolean = false,
) {
    val isPremium: Boolean get() = tier == SubscriptionTier.PREMIUM

    companion object {
        const val ENTITLEMENT_ID = "premium"
    }
}

/** Canonical legal and Play Console management URLs hosted from `docs/legal/`. */
object LegalLinks {
    const val PRIVACY_POLICY_URL = "https://mrsoldzzsstudio.github.io/mutfak-sepeti/gizlilik-politikasi.html"
    const val TERMS_URL = "https://mrsoldzzsstudio.github.io/mutfak-sepeti/kullanim-kosullari.html"
    const val DATA_DELETION_URL = "https://mrsoldzzsstudio.github.io/mutfak-sepeti/veri-silme.html"
    const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions?package=com.mutfaksepeti.app"
}
