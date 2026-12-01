package com.mutfaksepeti.feature.onboarding

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.model.City
import com.mutfaksepeti.core.model.District
import java.util.Locale

/**
 * Reusable pilot city/district selector with non-pilot fallback.
 * Used both in first-launch Onboarding and in the TopAppBar district switcher sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DistrictPickerContent(
    cities: List<City>,
    selectedCityId: String,
    districts: List<District>,
    selectedDistrictId: String?,
    isNonPilotSelected: Boolean,
    onSelectCity: (String) -> Unit,
    onSelectDistrict: (String) -> Unit,
    onSelectNonPilot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember(selectedCityId) { mutableStateOf("") }
    val tr = remember { Locale.forLanguageTag("tr-TR") }
    val filteredDistricts = remember(query, districts) {
        val q = query.trim().lowercase(tr)
        if (q.isEmpty()) districts else districts.filter { q in it.name.lowercase(tr) }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cities.forEach { city ->
                val selected = !isNonPilotSelected && selectedCityId == city.id
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCity(city.id) },
                    label = { Text(city.name) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else null,
                )
            }
            FilterChip(
                selected = isNonPilotSelected,
                onClick = onSelectNonPilot,
                label = { Text(stringResource(R.string.onb_district_other_city)) },
                leadingIcon = if (isNonPilotSelected) {
                    { Icon(Icons.Filled.Check, contentDescription = null) }
                } else null,
            )
        }

        if (isNonPilotSelected) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            stringResource(R.string.onb_district_other_city_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Text(
                        stringResource(R.string.onb_district_non_pilot_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.onb_district_search_hint)) },
                singleLine = true,
            )
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 360.dp)) {
                items(filteredDistricts, key = { it.id }) { district ->
                    val checked = selectedDistrictId == district.id
                    ListItem(
                        headlineContent = { Text(district.name) },
                        trailingContent = {
                            RadioButton(selected = checked, onClick = { onSelectDistrict(district.id) })
                        },
                        modifier = Modifier.clickable { onSelectDistrict(district.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
