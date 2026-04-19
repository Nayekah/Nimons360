package com.example.nayakaghanasubrata.feature.family.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.nayakaghanasubrata.R

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun FamiliesScreen(
    selectedFilter: FamiliesFilter,
    searchQuery: String,
    appliedSearchQuery: String,
    allFamilies: List<FamilyListItemUiState>,
    myFamilies: List<FamilyListItemUiState>,
    isRefreshing: Boolean,
    onSearchQueryChanged: (String) -> Unit,
    onFilterSelected: (FamiliesFilter) -> Unit,
    onFamilySelected: (Int) -> Unit,
    onOpenLivePicker: (Int) -> Unit,
    onToggleMyLivestream: (Int) -> Unit,
    onTogglePin: (Int) -> Unit,
    onRefresh: () -> Unit,
) {
    val currentFamilies = if (selectedFilter == FamiliesFilter.ALL) allFamilies else myFamilies
    val pinnedFamilies = currentFamilies.filter { it.isPinned }
    val otherFamilies = currentFamilies.filterNot { it.isPinned }
    var unpinnedPage by rememberSaveable(selectedFilter, appliedSearchQuery) { mutableIntStateOf(1) }
    val unpinnedPageSize = 8
    val visibleOtherFamilies = otherFamilies.take(unpinnedPage * unpinnedPageSize)
    val canLoadMore = otherFamilies.size > visibleOtherFamilies.size
    val pullRefreshState = rememberPullRefreshState(refreshing = isRefreshing, onRefresh = onRefresh)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F3F8))
            .pullRefresh(pullRefreshState),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column {
                    TextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChanged,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search families...") },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_search),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFEDEAF3),
                            unfocusedContainerColor = Color(0xFFEDEAF3),
                            disabledContainerColor = Color(0xFFEDEAF3),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FamiliesFilterPill(
                            label = "All",
                            selected = selectedFilter == FamiliesFilter.ALL,
                            onClick = { onFilterSelected(FamiliesFilter.ALL) },
                        )
                        FamiliesFilterPill(
                            label = "My Families",
                            selected = selectedFilter == FamiliesFilter.MY,
                            onClick = { onFilterSelected(FamiliesFilter.MY) },
                        )
                    }
                }
            }

            if (currentFamilies.isEmpty()) {
                item {
                    EmptyFamiliesState(buildFamiliesEmptyMessage(selectedFilter, appliedSearchQuery))
                }
            } else {
                if (pinnedFamilies.isNotEmpty()) {
                    item {
                        FamiliesSectionHeader(
                            title = "Pinned",
                            caption = "Your quick-access families",
                            count = pinnedFamilies.size,
                        )
                    }
                    items(items = pinnedFamilies, key = { family -> "pinned-${family.id}" }) { family ->
                        FamilyRow(
                            family = family,
                            onFamilySelected = { onFamilySelected(family.id) },
                            onOpenLivePicker = { onOpenLivePicker(family.id) },
                            onToggleMyLivestream = { onToggleMyLivestream(family.id) },
                            onTogglePin = { onTogglePin(family.id) },
                        )
                    }
                }

                if (visibleOtherFamilies.isNotEmpty()) {
                    item {
                        FamiliesSectionHeader(
                            title = if (selectedFilter == FamiliesFilter.ALL) "All Families" else "My Families",
                            caption = if (selectedFilter == FamiliesFilter.ALL) {
                                "Browse the wider family network"
                            } else {
                                "Everything else you're part of"
                            },
                            count = otherFamilies.size,
                        )
                    }
                    items(items = visibleOtherFamilies, key = { family -> "other-${family.id}" }) { family ->
                        FamilyRow(
                            family = family,
                            onFamilySelected = { onFamilySelected(family.id) },
                            onOpenLivePicker = { onOpenLivePicker(family.id) },
                            onToggleMyLivestream = { onToggleMyLivestream(family.id) },
                            onTogglePin = { onTogglePin(family.id) },
                        )
                    }
                    if (canLoadMore) {
                        item {
                            LoadMoreFamiliesButton(onClick = { unpinnedPage += 1 })
                        }
                    }
                }
            }
        }

        PullRefreshIndicator(
            refreshing = isRefreshing,
            state = pullRefreshState,
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundColor = Color.White,
            contentColor = Color(0xFF2A78CF),
        )

    }
}

@Composable
private fun FamiliesSectionHeader(
    title: String,
    caption: String,
    count: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1E1D26),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF7A7787),
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFF2A78CF),
        )
    }
}

@Composable
private fun FamilyRow(
    family: FamilyListItemUiState,
    onFamilySelected: () -> Unit,
    onOpenLivePicker: () -> Unit,
    onToggleMyLivestream: () -> Unit,
    onTogglePin: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, Color(0xFFE5E1EC)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onFamilySelected)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFFEAF1FB), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(
                        FamilyIconCatalog.fromUrl(family.iconUrl)?.drawableResId ?: R.drawable.family_icon_1,
                    ),
                    contentDescription = family.name,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.size(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = family.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF1E1D26),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = family.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666373),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (family.liveCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFFFECEC),
                            border = BorderStroke(1.dp, Color(0xFFFFB7B7)),
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .clickable(onClick = onOpenLivePicker),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(Color(0xFFE42D2D), CircleShape),
                                )
                                Text(
                                    text = "LIVE ${family.liveCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF9C1D1D),
                                )
                            }
                        }
                    }

                    IconButton(onClick = onTogglePin) {
                        Icon(
                            painter = painterResource(
                                if (family.isPinned) R.drawable.ic_family_pin_filled else R.drawable.ic_family_pin_outline,
                            ),
                            contentDescription = if (family.isPinned) "Unpin family" else "Pin family",
                            tint = Color(0xFF2A78CF),
                        )
                    }
                }

                if (family.isMember) {
                    OutlinedButton(
                        onClick = onToggleMyLivestream,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (family.isCurrentUserLive) "Stop Live" else "Go Live",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FamiliesFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f))
        },
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun EmptyFamiliesState(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5E1EC)),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 22.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF666373),
        )
    }
}

@Composable
private fun LoadMoreFamiliesButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color(0xFFD6D3DF)),
            modifier = Modifier.clickable(onClick = onClick),
        ) {
            Text(
                text = "Show more families",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF2A78CF),
            )
        }
    }
}
private fun buildFamiliesEmptyMessage(
    selectedFilter: FamiliesFilter,
    appliedSearchQuery: String,
): String {
    val trimmedQuery = appliedSearchQuery.trim()
    return when {
        trimmedQuery.isNotBlank() -> "No families matched \"$trimmedQuery\"."
        selectedFilter == FamiliesFilter.ALL -> "No families to explore just yet."
        else -> "You haven't joined any families yet."
    }
}
