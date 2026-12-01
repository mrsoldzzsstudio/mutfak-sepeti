package com.mutfaksepeti.app.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.component.DemoDataBanner
import com.mutfaksepeti.core.designsystem.component.SyncStatusBanner
import com.mutfaksepeti.core.domain.repository.LocationRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.SubscriptionRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.City
import com.mutfaksepeti.core.model.District
import com.mutfaksepeti.core.model.SyncState
import com.mutfaksepeti.core.model.UserLocation
import com.mutfaksepeti.core.model.UserProfile
import com.mutfaksepeti.feature.aktuel.AktuelRoute
import com.mutfaksepeti.feature.basket.BasketRoute
import com.mutfaksepeti.feature.compare.CompareRoute
import com.mutfaksepeti.feature.onboarding.DistrictPickerContent
import com.mutfaksepeti.feature.onboarding.OnboardingRoute
import com.mutfaksepeti.feature.receipt.ReceiptRoute
import com.mutfaksepeti.feature.settings.PaywallRoute
import com.mutfaksepeti.feature.settings.SettingsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// Type-safe routes (Navigation Compose).
@Serializable data object BasketDestination
@Serializable data object CompareDestination
@Serializable data object AktuelDestination
@Serializable data object ReceiptDestination

/** The four MVP tabs, in order. Labels come from the copy deck. */
enum class TopLevelTab(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    BASKET(BasketDestination, BasketDestination::class, R.string.tab_basket, Icons.Filled.ShoppingBasket, Icons.Outlined.ShoppingBasket),
    COMPARE(CompareDestination, CompareDestination::class, R.string.tab_compare, Icons.Filled.CompareArrows, Icons.Outlined.CompareArrows),
    AKTUEL(AktuelDestination, AktuelDestination::class, R.string.tab_aktuel, Icons.Filled.LocalOffer, Icons.Outlined.LocalOffer),
    RECEIPT(ReceiptDestination, ReceiptDestination::class, R.string.tab_receipt, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
}

data class AppShellUiState(
    val loaded: Boolean = false,
    val profile: UserProfile = UserProfile(),
    val syncState: SyncState = SyncState.IDLE,
    val isDemoData: Boolean = true,
)

@HiltViewModel
class AppShellViewModel @Inject constructor(
    private val settings: UserSettingsRepository,
    private val locations: LocationRepository,
    private val priceRepository: PriceRepository,
    private val subscriptionRepository: SubscriptionRepository,
) : ViewModel() {

    val cities: List<City> = locations.cities()

    val uiState: StateFlow<AppShellUiState> = combine(
        settings.observeProfile(),
        priceRepository.observeSyncState(),
    ) { profile, syncState ->
        AppShellUiState(
            loaded = true,
            profile = profile,
            syncState = syncState,
            isDemoData = settings.isDemoData,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppShellUiState(loaded = false, isDemoData = settings.isDemoData),
    )

    fun districtsForCity(cityId: String): List<District> = locations.districtsForCity(cityId)

    fun updateLocation(districtId: String?, nonPilotLabel: String) {
        val next = if (districtId == null) {
            UserLocation.nonPilot(nonPilotLabel)
        } else {
            locations.toUserLocation(districtId) ?: UserLocation.nonPilot(nonPilotLabel)
        }
        viewModelScope.launch {
            settings.updateLocation(next)
            priceRepository.refresh(next.districtId, force = true)
        }
    }

    fun refreshPrices() {
        val districtId = uiState.value.profile.location.districtId
        viewModelScope.launch {
            priceRepository.refresh(districtId, force = true)
        }
    }

    fun refreshEntitlement() {
        viewModelScope.launch {
            subscriptionRepository.refreshEntitlement()
        }
    }
}

@Composable
fun MutfakSepetiAppShell(viewModel: AppShellViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Landing on Compare immediately after "Sepetimi hesapla" delivers the promise of the CTA.
    var openCompareAfterOnboarding by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshEntitlement()
    }

    when {
        !state.loaded -> {
            Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        }
        !state.profile.onboardingCompleted -> {
            OnboardingRoute(
                onFinished = { openCompareAfterOnboarding = true },
            )
        }
        else -> {
            val startTab: Any = if (openCompareAfterOnboarding) CompareDestination else BasketDestination
            MainTabShell(
                state = state,
                startDestination = startTab,
                cities = viewModel.cities,
                districtsForCity = viewModel::districtsForCity,
                onSelectLocation = viewModel::updateLocation,
                onRefresh = viewModel::refreshPrices,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainTabShell(
    state: AppShellUiState,
    startDestination: Any,
    cities: List<City>,
    districtsForCity: (String) -> List<District>,
    onSelectLocation: (districtId: String?, nonPilotLabel: String) -> Unit,
    onRefresh: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    var showDistrictSheet by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showPaywall by rememberSaveable { mutableStateOf(false) }
    val nonPilotLabel = stringResource(R.string.onb_district_other_city_label)

    when {
        showPaywall -> {
            PaywallRoute(onClose = { showPaywall = false })
        }
        showSettings -> {
            SettingsRoute(
                onBack = { showSettings = false },
                onChangeDistrict = { showDistrictSheet = true },
                onOpenPaywall = { showPaywall = true },
                onDataDeleted = { showSettings = false },
            )
        }
        else -> {
            Scaffold(
                topBar = {
                    Column {
                        TopAppBar(
                            title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge) },
                            actions = {
                                if (!state.isDemoData) {
                                    IconButton(
                                        onClick = onRefresh,
                                        enabled = state.syncState != SyncState.SYNCING,
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.sync_refresh_cta))
                                    }
                                }
                                val districtLabel = state.profile.location.label
                                if (districtLabel.isNotEmpty()) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .clickable { showDistrictSheet = true },
                                    ) {
                                        Text(
                                            stringResource(R.string.district_label, districtLabel),
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                                IconButton(onClick = { showSettings = true }) {
                                    Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings_title))
                                }
                            },
                        )
                        if (state.isDemoData) DemoDataBanner()
                        SyncStatusBanner(syncState = state.syncState, onRetry = onRefresh)
                    }
                },
                bottomBar = {
                    NavigationBar {
                        TopLevelTab.entries.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                    }
                },
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.fillMaxSize().padding(padding),
                ) {
                    composable<BasketDestination> { BasketRoute(onOpenPaywall = { showPaywall = true }) }
                    composable<CompareDestination> { CompareRoute(onOpenPaywall = { showPaywall = true }) }
                    composable<AktuelDestination> { AktuelRoute(onOpenPaywall = { showPaywall = true }) }
                    composable<ReceiptDestination> { ReceiptRoute(onOpenPaywall = { showPaywall = true }) }
                }
            }
        }
    }

    if (showDistrictSheet) {
        ModalBottomSheet(onDismissRequest = { showDistrictSheet = false }) {
            DistrictSwitchSheet(
                currentLocation = state.profile.location,
                cities = cities,
                districtsForCity = districtsForCity,
                onConfirm = { districtId ->
                    onSelectLocation(districtId, nonPilotLabel)
                    showDistrictSheet = false
                },
            )
        }
    }
}

@Composable
private fun DistrictSwitchSheet(
    currentLocation: UserLocation,
    cities: List<City>,
    districtsForCity: (String) -> List<District>,
    onConfirm: (districtId: String?) -> Unit,
) {
    var selectedCityId by remember {
        mutableStateOf(if (currentLocation.isPilot) currentLocation.cityId else cities.first().id)
    }
    var selectedDistrictId by remember {
        mutableStateOf(if (currentLocation.isPilot) currentLocation.districtId else null)
    }
    var isNonPilot by remember { mutableStateOf(!currentLocation.isPilot) }
    val districts = remember(selectedCityId) { districtsForCity(selectedCityId) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.district_change_title), style = MaterialTheme.typography.titleLarge)
        DistrictPickerContent(
            cities = cities,
            selectedCityId = selectedCityId,
            districts = districts,
            selectedDistrictId = selectedDistrictId,
            isNonPilotSelected = isNonPilot,
            onSelectCity = { cityId ->
                selectedCityId = cityId
                isNonPilot = false
                val list = districtsForCity(cityId)
                if (list.none { it.id == selectedDistrictId }) selectedDistrictId = null
            },
            onSelectDistrict = { id ->
                selectedDistrictId = id
                isNonPilot = false
            },
            onSelectNonPilot = {
                isNonPilot = true
                selectedDistrictId = null
            },
        )
        Button(
            onClick = { onConfirm(if (isNonPilot) null else selectedDistrictId) },
            enabled = isNonPilot || selectedDistrictId != null,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            Text(stringResource(R.string.action_save))
        }
    }
}
