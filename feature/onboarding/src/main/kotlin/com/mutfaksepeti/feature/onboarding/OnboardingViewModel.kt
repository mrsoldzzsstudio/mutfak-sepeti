package com.mutfaksepeti.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.LocationRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.BasketItem
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Category
import com.mutfaksepeti.core.model.City
import com.mutfaksepeti.core.model.District
import com.mutfaksepeti.core.model.UserLocation
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnboardingStep { WELCOME, LOCATION, STAPLES }

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val cities: List<City> = emptyList(),
    val selectedCityId: String = "istanbul",
    val districts: List<District> = emptyList(),
    val selectedDistrictId: String? = null,
    val isNonPilotSelected: Boolean = false,
    val householdSize: Int = 2,
    val hasBaby: Boolean = false,
    val hasPet: Boolean = false,
    val categories: List<Category> = emptyList(),
    val products: List<CanonicalProduct> = emptyList(),
    val selectedProductIds: Set<String> = emptySet(),
    val maxItems: Int = MAX_BASKET_ITEMS,
    val saving: Boolean = false,
    val completed: Boolean = false,
) {
    val canContinueFromLocation: Boolean
        get() = isNonPilotSelected || selectedDistrictId != null

    val canFinish: Boolean
        get() = selectedProductIds.isNotEmpty() && !saving

    companion object {
        const val MAX_BASKET_ITEMS = 30
        val BABY_STAPLES = listOf("diapers_size4", "baby_wipes")
        val PET_STAPLES = listOf("cat_food_dry", "cat_litter")
    }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val catalog: CatalogRepository,
    private val locations: LocationRepository,
    private val basketRepository: BasketRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val priceRepository: PriceRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private fun initialState(): OnboardingUiState {
        val cities = locations.cities()
        val defaultCityId = cities.firstOrNull()?.id ?: "istanbul"
        val products = catalog.products()
        val defaultSelection = products
            .filter { it.isOnboardingDefault }
            .map { it.id }
            .toSet()
        return OnboardingUiState(
            cities = cities,
            selectedCityId = defaultCityId,
            districts = locations.districtsForCity(defaultCityId),
            categories = catalog.categories().sortedBy { it.sortOrder },
            products = products,
            selectedProductIds = defaultSelection,
        )
    }

    fun start() {
        _uiState.update { it.copy(step = OnboardingStep.LOCATION) }
    }

    fun back() {
        _uiState.update { state ->
            when (state.step) {
                OnboardingStep.WELCOME -> state
                OnboardingStep.LOCATION -> state.copy(step = OnboardingStep.WELCOME)
                OnboardingStep.STAPLES -> state.copy(step = OnboardingStep.LOCATION)
            }
        }
    }

    fun selectCity(cityId: String) {
        val districts = locations.districtsForCity(cityId)
        _uiState.update { state ->
            val keepDistrict = state.selectedDistrictId?.takeIf { id -> districts.any { it.id == id } }
            state.copy(
                selectedCityId = cityId,
                districts = districts,
                selectedDistrictId = keepDistrict,
                isNonPilotSelected = false,
            )
        }
    }

    fun selectDistrict(districtId: String) {
        _uiState.update { it.copy(selectedDistrictId = districtId, isNonPilotSelected = false) }
    }

    fun selectNonPilot() {
        _uiState.update { it.copy(isNonPilotSelected = true, selectedDistrictId = null) }
    }

    fun continueToStaples() {
        _uiState.update { state ->
            if (state.canContinueFromLocation) state.copy(step = OnboardingStep.STAPLES) else state
        }
    }

    fun setHouseholdSize(size: Int) {
        _uiState.update { it.copy(householdSize = size) }
    }

    fun toggleBaby() {
        _uiState.update { state ->
            val next = !state.hasBaby
            val updated = adjustOptionalStaples(state.selectedProductIds, OnboardingUiState.BABY_STAPLES, next, state.maxItems)
            state.copy(hasBaby = next, selectedProductIds = updated)
        }
    }

    fun togglePet() {
        _uiState.update { state ->
            val next = !state.hasPet
            val updated = adjustOptionalStaples(state.selectedProductIds, OnboardingUiState.PET_STAPLES, next, state.maxItems)
            state.copy(hasPet = next, selectedProductIds = updated)
        }
    }

    fun toggleProduct(productId: String) {
        _uiState.update { state ->
            val next = if (productId in state.selectedProductIds) {
                state.selectedProductIds - productId
            } else if (state.selectedProductIds.size < state.maxItems) {
                state.selectedProductIds + productId
            } else {
                state.selectedProductIds
            }
            state.copy(selectedProductIds = next)
        }
    }

    fun complete(nonPilotLabel: String) {
        val snapshot = _uiState.value
        if (!snapshot.canFinish) return
        _uiState.update { it.copy(saving = true) }

        viewModelScope.launch {
            val location = if (snapshot.isNonPilotSelected || snapshot.selectedDistrictId == null) {
                UserLocation.nonPilot(nonPilotLabel)
            } else {
                locations.toUserLocation(snapshot.selectedDistrictId) ?: UserLocation.nonPilot(nonPilotLabel)
            }
            val selectedItems = snapshot.products
                .filter { it.id in snapshot.selectedProductIds }
                .map { BasketItem(canonicalId = it.id, qty = it.defaultQty) }

            basketRepository.replaceAll(selectedItems)
            userSettingsRepository.completeOnboarding(
                location = location,
                householdSize = snapshot.householdSize,
                hasBaby = snapshot.hasBaby,
                hasPet = snapshot.hasPet,
            )
            // Kick off price refresh without blocking entry to the main shell.
            launch { priceRepository.refresh(location.districtId, force = false) }
            _uiState.update { it.copy(saving = false, completed = true) }
        }
    }

    private fun adjustOptionalStaples(
        current: Set<String>,
        extras: List<String>,
        add: Boolean,
        maxItems: Int,
    ): Set<String> {
        if (!add) return current - extras.toSet()
        val result = current.toMutableSet()
        for (id in extras) {
            if (result.size >= maxItems) break
            if (catalog.product(id) != null) result += id
        }
        return result
    }
}
