package com.mutfaksepeti.core.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mutfaksepeti.core.data.remote.SupabaseConfig
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.UserLocation
import com.mutfaksepeti.core.model.UserProfile
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class DataStoreUserSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    supabaseConfig: SupabaseConfig,
) : UserSettingsRepository {

    override val isDemoData: Boolean = !supabaseConfig.isConfigured

    override fun observeProfile(): Flow<UserProfile> = dataStore.data.map { prefs ->
        val districtId = prefs[KEY_DISTRICT_ID] ?: UserLocation.DefaultPilot.districtId
        val cityId = prefs[KEY_CITY_ID] ?: UserLocation.DefaultPilot.cityId
        val label = prefs[KEY_DISTRICT_LABEL] ?: UserLocation.DefaultPilot.label
        val isPilot = prefs[KEY_IS_PILOT] ?: UserLocation.DefaultPilot.isPilot
        UserProfile(
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            location = UserLocation(districtId = districtId, cityId = cityId, label = label, isPilot = isPilot),
            householdSize = prefs[KEY_HOUSEHOLD_SIZE] ?: 2,
            hasBaby = prefs[KEY_HAS_BABY] ?: false,
            hasPet = prefs[KEY_HAS_PET] ?: false,
            sharePricesByDefault = prefs[KEY_SHARE_PRICES_BY_DEFAULT] ?: true,
        )
    }.distinctUntilChanged()

    override fun observeDistrictId(): Flow<String> =
        observeProfile().map { it.location.districtId }.distinctUntilChanged()

    override fun observeDistrictLabel(): Flow<String> =
        observeProfile().map { it.location.label }.distinctUntilChanged()

    override fun observeOnboardingCompleted(): Flow<Boolean> =
        observeProfile().map { it.onboardingCompleted }.distinctUntilChanged()

    override suspend fun completeOnboarding(
        location: UserLocation,
        householdSize: Int,
        hasBaby: Boolean,
        hasPet: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = true
            prefs[KEY_DISTRICT_ID] = location.districtId
            prefs[KEY_CITY_ID] = location.cityId
            prefs[KEY_DISTRICT_LABEL] = location.label
            prefs[KEY_IS_PILOT] = location.isPilot
            prefs[KEY_HOUSEHOLD_SIZE] = householdSize
            prefs[KEY_HAS_BABY] = hasBaby
            prefs[KEY_HAS_PET] = hasPet
        }
    }

    override suspend fun updateLocation(location: UserLocation) {
        dataStore.edit { prefs ->
            prefs[KEY_DISTRICT_ID] = location.districtId
            prefs[KEY_CITY_ID] = location.cityId
            prefs[KEY_DISTRICT_LABEL] = location.label
            prefs[KEY_IS_PILOT] = location.isPilot
        }
    }

    override suspend fun setSharePricesByDefault(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SHARE_PRICES_BY_DEFAULT] = enabled
        }
    }

    private companion object {
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_DISTRICT_ID = stringPreferencesKey("district_id")
        val KEY_CITY_ID = stringPreferencesKey("city_id")
        val KEY_DISTRICT_LABEL = stringPreferencesKey("district_label")
        val KEY_IS_PILOT = booleanPreferencesKey("is_pilot")
        val KEY_HOUSEHOLD_SIZE = intPreferencesKey("household_size")
        val KEY_HAS_BABY = booleanPreferencesKey("has_baby")
        val KEY_HAS_PET = booleanPreferencesKey("has_pet")
        val KEY_SHARE_PRICES_BY_DEFAULT = booleanPreferencesKey("share_prices_by_default")
    }
}
