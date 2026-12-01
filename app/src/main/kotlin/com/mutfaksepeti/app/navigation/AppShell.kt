package com.mutfaksepeti.app.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.feature.aktuel.AktuelRoute
import com.mutfaksepeti.feature.basket.BasketRoute
import com.mutfaksepeti.feature.compare.CompareRoute
import com.mutfaksepeti.feature.receipt.ReceiptRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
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

@HiltViewModel
class AppShellViewModel @Inject constructor(settings: UserSettingsRepository) : ViewModel() {
    val isDemoData: Boolean = settings.isDemoData
    val districtLabel: StateFlow<String> = settings.observeDistrictLabel()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MutfakSepetiAppShell(viewModel: AppShellViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val district by viewModel.districtLabel.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge) },
                    actions = {
                        if (district.isNotEmpty()) {
                            Text(
                                stringResource(R.string.district_label, district),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(end = 16.dp),
                            )
                        }
                    },
                )
                if (viewModel.isDemoData) DemoDataBanner()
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
            startDestination = BasketDestination,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            composable<BasketDestination> { BasketRoute() }
            composable<CompareDestination> { CompareRoute() }
            composable<AktuelDestination> { AktuelRoute() }
            composable<ReceiptDestination> { ReceiptRoute() }
        }
    }
}
