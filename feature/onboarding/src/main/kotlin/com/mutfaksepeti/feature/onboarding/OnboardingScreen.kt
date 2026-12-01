package com.mutfaksepeti.feature.onboarding

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.format.formatQuantity
import java.util.Locale

@Composable
fun OnboardingRoute(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val nonPilotLabel = stringResource(R.string.onb_district_other_city_label)

    LaunchedEffect(state.completed) {
        if (state.completed) onFinished()
    }

    OnboardingScreen(
        state = state,
        onStart = viewModel::start,
        onBack = viewModel::back,
        onSelectCity = viewModel::selectCity,
        onSelectDistrict = viewModel::selectDistrict,
        onSelectNonPilot = viewModel::selectNonPilot,
        onContinueToStaples = viewModel::continueToStaples,
        onSetHouseholdSize = viewModel::setHouseholdSize,
        onToggleBaby = viewModel::toggleBaby,
        onTogglePet = viewModel::togglePet,
        onToggleProduct = viewModel::toggleProduct,
        onFinish = { viewModel.complete(nonPilotLabel) },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onStart: () -> Unit,
    onBack: () -> Unit,
    onSelectCity: (String) -> Unit,
    onSelectDistrict: (String) -> Unit,
    onSelectNonPilot: () -> Unit,
    onContinueToStaples: () -> Unit,
    onSetHouseholdSize: (Int) -> Unit,
    onToggleBaby: () -> Unit,
    onTogglePet: () -> Unit,
    onToggleProduct: (String) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            if (state.step != OnboardingStep.WELCOME) {
                TopAppBar(
                    title = {
                        Text(
                            when (state.step) {
                                OnboardingStep.LOCATION -> stringResource(R.string.onb_district_title)
                                OnboardingStep.STAPLES -> stringResource(R.string.onb_staples_title)
                                OnboardingStep.WELCOME -> ""
                            },
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.onb_back))
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (state.step != OnboardingStep.WELCOME) {
                Surface(tonalElevation = 3.dp) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (state.step) {
                            OnboardingStep.LOCATION -> {
                                Button(
                                    onClick = onContinueToStaples,
                                    enabled = state.canContinueFromLocation,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        if (state.isNonPilotSelected) stringResource(R.string.onb_district_non_pilot_cta)
                                        else stringResource(R.string.onb_next),
                                    )
                                }
                            }
                            OnboardingStep.STAPLES -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.onb_staples_counter, state.selectedProductIds.size, state.maxItems),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (state.selectedProductIds.isEmpty()) {
                                        Text(
                                            stringResource(R.string.onb_staples_min_hint),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                Button(
                                    onClick = onFinish,
                                    enabled = state.canFinish,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (state.saving) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(stringResource(R.string.onb_staples_cta))
                                    }
                                }
                            }
                            OnboardingStep.WELCOME -> Unit
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state.step) {
                OnboardingStep.WELCOME -> WelcomeStep(onStart = onStart)
                OnboardingStep.LOCATION -> LocationStep(
                    state = state,
                    onSelectCity = onSelectCity,
                    onSelectDistrict = onSelectDistrict,
                    onSelectNonPilot = onSelectNonPilot,
                )
                OnboardingStep.STAPLES -> StaplesStep(
                    state = state,
                    onSetHouseholdSize = onSetHouseholdSize,
                    onToggleBaby = onToggleBaby,
                    onTogglePet = onTogglePet,
                    onToggleProduct = onToggleProduct,
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep(onStart: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.large,
            ) {
                Icon(
                    Icons.Filled.ShoppingBasket,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp).size(40.dp),
                )
            }
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.onb_welcome_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.onb_welcome_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.compare_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.onb_welcome_cta))
            }
        }
    }
}

@Composable
private fun LocationStep(
    state: OnboardingUiState,
    onSelectCity: (String) -> Unit,
    onSelectDistrict: (String) -> Unit,
    onSelectNonPilot: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.onb_district_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DistrictPickerContent(
            cities = state.cities,
            selectedCityId = state.selectedCityId,
            districts = state.districts,
            selectedDistrictId = state.selectedDistrictId,
            isNonPilotSelected = state.isNonPilotSelected,
            onSelectCity = onSelectCity,
            onSelectDistrict = onSelectDistrict,
            onSelectNonPilot = onSelectNonPilot,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaplesStep(
    state: OnboardingUiState,
    onSetHouseholdSize: (Int) -> Unit,
    onToggleBaby: () -> Unit,
    onTogglePet: () -> Unit,
    onToggleProduct: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val tr = remember { Locale.forLanguageTag("tr-TR") }
    val filtered = remember(query, selectedCategoryId, state.products) {
        val q = query.trim().lowercase(tr)
        state.products.filter { product ->
            (selectedCategoryId == null || product.categoryId == selectedCategoryId) &&
                (q.isEmpty() || q in product.nameTr.lowercase(tr))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.onb_staples_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.onb_household_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = state.householdSize <= 2,
                        onClick = { onSetHouseholdSize(2) },
                        label = { Text(stringResource(R.string.onb_household_opt_small)) },
                    )
                    FilterChip(
                        selected = state.householdSize in 3..4,
                        onClick = { onSetHouseholdSize(4) },
                        label = { Text(stringResource(R.string.onb_household_opt_mid)) },
                    )
                    FilterChip(
                        selected = state.householdSize >= 5,
                        onClick = { onSetHouseholdSize(5) },
                        label = { Text(stringResource(R.string.onb_household_opt_large)) },
                    )
                    FilterChip(
                        selected = state.hasBaby,
                        onClick = onToggleBaby,
                        label = { Text(stringResource(R.string.onb_household_baby)) },
                    )
                    FilterChip(
                        selected = state.hasPet,
                        onClick = onTogglePet,
                        label = { Text(stringResource(R.string.onb_household_pet)) },
                    )
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text(stringResource(R.string.onb_staples_search_hint)) },
                    singleLine = true,
                )
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text(stringResource(R.string.onb_staples_all_categories)) },
                    )
                }
                items(state.categories, key = { it.id }) { category ->
                    FilterChip(
                        selected = selectedCategoryId == category.id,
                        onClick = { selectedCategoryId = if (selectedCategoryId == category.id) null else category.id },
                        label = { Text(category.nameTr) },
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { product ->
            val checked = product.id in state.selectedProductIds
            val atLimit = !checked && state.selectedProductIds.size >= state.maxItems
            ListItem(
                headlineContent = { Text(product.nameTr) },
                supportingContent = { Text(formatQuantity(product.baseUnit, product.defaultQty)) },
                trailingContent = {
                    Checkbox(
                        checked = checked,
                        enabled = !atLimit,
                        onCheckedChange = { onToggleProduct(product.id) },
                    )
                },
                modifier = Modifier.clickable(enabled = !atLimit) { onToggleProduct(product.id) },
            )
            HorizontalDivider()
        }
    }
}
