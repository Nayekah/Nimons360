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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

@Composable
fun FamiliesScreen(
    selectedFilter: FamiliesFilter,
    searchQuery: String,
    appliedSearchQuery: String,
    allFamilies: List<FamilyListItemUiState>,
    myFamilies: List<FamilyListItemUiState>,
    onSearchQueryChanged: (String) -> Unit,
    onFilterSelected: (FamiliesFilter) -> Unit,
    onFamilySelected: (Int) -> Unit,
    onTogglePin: (Int) -> Unit,
) {
    val currentFamilies = if (selectedFilter == FamiliesFilter.ALL) allFamilies else myFamilies
    val pinnedFamilies = currentFamilies.filter { it.isPinned }
    val otherFamilies = currentFamilies.filterNot { it.isPinned }
    var unpinnedPage by rememberSaveable(selectedFilter, appliedSearchQuery) { mutableIntStateOf(1) }
    val unpinnedPageSize = 8
    val visibleOtherFamilies = otherFamilies.take(unpinnedPage * unpinnedPageSize)
    val canLoadMore = otherFamilies.size > visibleOtherFamilies.size

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F3F8)),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFFF8F7FA),
                    shape = RoundedCornerShape(26.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                    ) {
                        Text(
                            text = "Families",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1E1D26),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = buildFamiliesSummary(selectedFilter, appliedSearchQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF575565),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search families by name") },
                    shape = RoundedCornerShape(16.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = selectedFilter == FamiliesFilter.ALL,
                        onClick = { onFilterSelected(FamiliesFilter.ALL) },
                        label = { Text("All Families") },
                    )
                    FilterChip(
                        selected = selectedFilter == FamiliesFilter.MY,
                        onClick = { onFilterSelected(FamiliesFilter.MY) },
                        label = { Text("My Families") },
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
                items(
                    items = pinnedFamilies,
                    key = { family -> "pinned-${family.id}" },
                ) { family ->
                    FamilyRow(
                        family = family,
                        onFamilySelected = { onFamilySelected(family.id) },
                        onTogglePin = { onTogglePin(family.id) },
                    )
                }
            }

            if (visibleOtherFamilies.isNotEmpty()) {
                item {
                    FamiliesSectionHeader(
                        title = if (selectedFilter == FamiliesFilter.ALL) "All Families" else "More Families",
                        caption = if (selectedFilter == FamiliesFilter.ALL) {
                            "Browse the wider family network"
                        } else {
                            "Everything else you're part of"
                        },
                        count = otherFamilies.size,
                    )
                }
                items(
                    items = visibleOtherFamilies,
                    key = { family -> "other-${family.id}" },
                ) { family ->
                    FamilyRow(
                        family = family,
                        onFamilySelected = { onFamilySelected(family.id) },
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

private fun buildFamiliesSummary(
    selectedFilter: FamiliesFilter,
    appliedSearchQuery: String,
): String {
    val trimmedQuery = appliedSearchQuery.trim()
    return when {
        trimmedQuery.isNotBlank() -> "Showing families that match \"$trimmedQuery\"."
        selectedFilter == FamiliesFilter.ALL -> "Find a family you'd like to be part of."
        else -> "The families you're already part of."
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
