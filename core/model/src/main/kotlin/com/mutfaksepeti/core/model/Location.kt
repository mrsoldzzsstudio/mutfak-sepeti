package com.mutfaksepeti.core.model

/** A city supported by Mutfak Sepeti (pilot cities: İstanbul, Ankara, Antalya — decision D3). */
data class City(
    val id: String,
    val name: String,
    val isPilot: Boolean,
)

/** A district ("ilçe") within a [City]. District IDs match Postgres (`istanbul-kadikoy`). */
data class District(
    val id: String,
    val cityId: String,
    val name: String,
)

/**
 * The user's chosen shopping area.
 * For non-pilot cities, [isPilot] is false and [districtId] is [NON_PILOT_DISTRICT_ID], which
 * resolves national Aktüel promos and chain-wide baseline prices.
 */
data class UserLocation(
    val districtId: String,
    val cityId: String,
    val label: String,
    val isPilot: Boolean,
) {
    companion object {
        const val NON_PILOT_DISTRICT_ID = "non-pilot"
        const val NON_PILOT_CITY_ID = "other"

        val DefaultPilot = UserLocation(
            districtId = "istanbul-kadikoy",
            cityId = "istanbul",
            label = "Kadıköy, İstanbul",
            isPilot = true,
        )

        fun nonPilot(label: String): UserLocation = UserLocation(
            districtId = NON_PILOT_DISTRICT_ID,
            cityId = NON_PILOT_CITY_ID,
            label = label,
            isPilot = false,
        )
    }
}

/** Local user preferences captured during onboarding and editable later. */
data class UserProfile(
    val onboardingCompleted: Boolean = false,
    val location: UserLocation = UserLocation.DefaultPilot,
    val householdSize: Int = 2,
    val hasBaby: Boolean = false,
    val hasPet: Boolean = false,
    val sharePricesByDefault: Boolean = true,
)

/** Sync status exposed by offline-first repositories so the UI can show subtle feedback. */
enum class SyncState { IDLE, SYNCING, OFFLINE, ERROR }
