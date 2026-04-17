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
