package com.mutfaksepeti.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutfaksepeti.core.domain.repository.SubscriptionRepository
import com.mutfaksepeti.core.domain.repository.UserDataDeletionRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.EntitlementStatus
import com.mutfaksepeti.core.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val profile: UserProfile = UserProfile(),
    val entitlement: EntitlementStatus = EntitlementStatus(),
    val isDebugBuild: Boolean = BuildConfig.DEBUG,
    val isRevenueCatConfigured: Boolean = false,
    val deleting: Boolean = false,
    val deleted: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: UserSettingsRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val deletionRepository: UserDataDeletionRepository,
) : ViewModel() {

    private val local = MutableStateFlow(Pair(false, false)) // deleting, deleted

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.observeProfile(),
        subscriptionRepository.observeEntitlement(),
        local,
    ) { profile, entitlement, (deleting, deleted) ->
        SettingsUiState(
            profile = profile,
            entitlement = entitlement,
            isDebugBuild = BuildConfig.DEBUG,
            isRevenueCatConfigured = subscriptionRepository.isRevenueCatConfigured,
            deleting = deleting,
            deleted = deleted,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            isDebugBuild = BuildConfig.DEBUG,
            isRevenueCatConfigured = subscriptionRepository.isRevenueCatConfigured,
        ),
    )

    fun setSharePricesByDefault(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSharePricesByDefault(enabled)
        }
    }

    fun setDebugPremiumOverride(enabled: Boolean) {
        viewModelScope.launch {
            subscriptionRepository.setDebugPremiumOverride(enabled)
        }
    }

    fun deleteAllData() {
        if (local.value.first) return
        local.update { true to false }
        viewModelScope.launch {
            val result = deletionRepository.deleteAllUserData()
            local.update { false to result.isSuccess }
        }
    }
}
