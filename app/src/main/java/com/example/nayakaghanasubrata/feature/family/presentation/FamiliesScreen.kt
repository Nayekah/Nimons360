package com.example.nayakaghanasubrata.feature.family.presentation

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Families",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = buildFamiliesSummary(
                        selectedFilter = selectedFilter,
                        appliedSearchQuery = appliedSearchQuery,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search families by name") },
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
                EmptyFamiliesState(
                    message = buildFamiliesEmptyMessage(
                        selectedFilter = selectedFilter,
                        appliedSearchQuery = appliedSearchQuery,
                    ),
                )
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
                item {
                    FamiliesGroup(
                        families = pinnedFamilies,
                        onFamilySelected = onFamilySelected,
                        onTogglePin = onTogglePin,
                    )
                }
            }

            if (otherFamilies.isNotEmpty()) {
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
                item {
                    FamiliesGroup(
                        families = otherFamilies,
                        onFamilySelected = onFamilySelected,
                        onTogglePin = onTogglePin,
                    )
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
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun FamiliesGroup(
    families: List<FamilyListItemUiState>,
    onFamilySelected: (Int) -> Unit,
    onTogglePin: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
        ),
    ) {
        Column {
            families.forEachIndexed { index, family ->
                key(family.id) {
                    FamilyRow(
                        family = family,
                        onFamilySelected = { onFamilySelected(family.id) },
                        onTogglePin = { onTogglePin(family.id) },
                    )
                    if (index != families.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyRow(
    family: FamilyListItemUiState,
    onFamilySelected: () -> Unit,
    onTogglePin: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onFamilySelected)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(Color(0xFFEFF4FF), CircleShape),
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
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = family.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onTogglePin) {
            Icon(
                painter = painterResource(
                    if (family.isPinned) R.drawable.ic_family_pin_filled else R.drawable.ic_family_pin_outline,
                ),
                contentDescription = if (family.isPinned) "Unpin family" else "Pin family",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun EmptyFamiliesState(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFF6F8FC),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 22.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
