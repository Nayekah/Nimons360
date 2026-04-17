package com.example.nayakaghanasubrata.feature.family.presentation

enum class FamiliesFilter {
    ALL,
    MY,
}

data class FamilyListItemUiState(
    val id: Int,
    val name: String,
    val iconUrl: String,
    val subtitle: String,
    val isPinned: Boolean = false,
)

data class HomeMyFamilyUiState(
    val id: Int,
    val name: String,
    val iconUrl: String,
    val memberCountLabel: String,
    val memberInitials: List<String>,
)

data class HomeDiscoverFamilyUiState(
    val id: Int,
    val name: String,
    val iconUrl: String,
    val memberInitials: List<String>,
)
