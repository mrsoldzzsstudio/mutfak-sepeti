package com.mutfaksepeti.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutfaksepeti.core.domain.repository.SubscriptionRepository
import com.mutfaksepeti.core.model.EntitlementStatus
import com.mutfaksepeti.core.model.PaywallOfferings
import com.mutfaksepeti.core.model.PlanPeriod
import com.mutfaksepeti.core.model.SubscriptionPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PaywallMessage { RESTORED, NOTHING_TO_RESTORE, PURCHASE_FAILED }

data class PaywallUiState(
    val loadingOfferings: Boolean = true,
    val processing: Boolean = false,
    val offerings: PaywallOfferings = PaywallOfferings.Fallback,
    val selectedPeriod: PlanPeriod = PlanPeriod.YEARLY,
    val entitlement: EntitlementStatus = EntitlementStatus(),
    val message: PaywallMessage? = null,
) {
    val selectedPlan: SubscriptionPlan
        get() = if (selectedPeriod == PlanPeriod.YEARLY) offerings.yearly else offerings.monthly
}

@HiltViewModel
class PaywallViewModel @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
) : ViewModel() {

    private data class LocalState(
        val loadingOfferings: Boolean = true,
        val processing: Boolean = false,
        val offerings: PaywallOfferings = PaywallOfferings.Fallback,
        val selectedPeriod: PlanPeriod = PlanPeriod.YEARLY,
        val message: PaywallMessage? = null,
    )

    private val local = MutableStateFlow(LocalState())

    val uiState: StateFlow<PaywallUiState> = combine(
        local,
        subscriptionRepository.observeEntitlement(),
    ) { state, entitlement ->
        PaywallUiState(
            loadingOfferings = state.loadingOfferings,
            processing = state.processing,
            offerings = state.offerings,
            selectedPeriod = state.selectedPeriod,
            entitlement = entitlement,
            message = state.message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PaywallUiState(),
    )

    init {
        loadOfferings()
    }

    fun loadOfferings() {
        viewModelScope.launch {
            val fetched = runCatching { subscriptionRepository.fetchOfferings() }
                .getOrDefault(PaywallOfferings.Fallback)
            local.update { it.copy(loadingOfferings = false, offerings = fetched) }
        }
    }

    fun selectPeriod(period: PlanPeriod) {
        local.update { it.copy(selectedPeriod = period, message = null) }
    }

    fun purchase(activityHost: Any) {
        val plan = uiState.value.selectedPlan
        if (local.value.processing) return
        local.update { it.copy(processing = true, message = null) }
        viewModelScope.launch {
            val result = subscriptionRepository.purchase(activityHost, plan)
            local.update {
                it.copy(
                    processing = false,
                    message = if (result.isFailure) PaywallMessage.PURCHASE_FAILED else null,
                )
            }
        }
    }

    fun restorePurchases() {
        if (local.value.processing) return
        local.update { it.copy(processing = true, message = null) }
        viewModelScope.launch {
            val result = subscriptionRepository.restorePurchases()
            val msg = when {
                result.isFailure -> PaywallMessage.PURCHASE_FAILED
                result.getOrNull()?.isPremium == true -> PaywallMessage.RESTORED
                else -> PaywallMessage.NOTHING_TO_RESTORE
            }
            local.update { it.copy(processing = false, message = msg) }
        }
    }

    fun dismissMessage() {
        local.update { it.copy(message = null) }
    }
}
