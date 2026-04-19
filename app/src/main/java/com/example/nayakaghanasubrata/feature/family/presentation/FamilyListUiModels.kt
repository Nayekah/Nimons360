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
    val isMember: Boolean = false,
    val isPinned: Boolean = false,
    val liveCount: Int = 0,
    val liveHosts: List<LiveHostUiState> = emptyList(),
    val isCurrentUserLive: Boolean = false,
)

data class LiveHostUiState(
    val userId: String,
    val displayName: String,
    val startedAtMs: Long,
    val isCurrentUser: Boolean,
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
