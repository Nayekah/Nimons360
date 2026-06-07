package com.example.nayakaghanasubrata.feature.map.presentation

data class MemberMarker(
    val userId: Int,
    val fullName: String,
    val email: String,
    val latitude: Double,
    val longitude: Double,
    val rotation: Float,
    val batteryLevel: Int,
    val isCharging: Boolean,
    val internetStatus: String,
    val profileImageUrl: String? = null,
    val profileImageVersion: String? = null,
    val isCurrentUser: Boolean = false,
    val lastUpdatedMs: Long = System.currentTimeMillis()
)

data class FamilyChip(
    val id: Int,
    val name: String
)

data class MarkedLocation(
    val id: Long,
    val name: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
)

data class LocationPhoto(
    val id: Long,
    val locationId: Long,
    val filePath: String,
)

data class MapUiState(
    val isLoading: Boolean = false,
    val locationPermissionGranted: Boolean = false,
    val hasLocationFix: Boolean = false,
    val currentLat: Double = -6.8915,
    val currentLng: Double = 107.6107,
    val currentRotation: Float = 0f,
    val batteryLevel: Int = 0,
    val isCharging: Boolean = false,
    val internetStatus: String = "wifi",
    val memberMarkers: Map<Int, MemberMarker> = emptyMap(),
    val memberFamilyIds: Map<Int, Set<Int>> = emptyMap(),
    val familyChips: List<FamilyChip> = listOf(FamilyChip(0, "All Families")),
    val markedLocations: List<MarkedLocation> = emptyList(),
    val selectedFamilyId: Int = 0,
    val selectedMarker: MemberMarker? = null,
    val errorMessage: String? = null
)
