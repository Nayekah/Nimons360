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
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
                    FamiliesSectionHeader(title = "Pinned")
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
                        title = if (selectedFilter == FamiliesFilter.ALL) "All Families" else "My Families",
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
) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
        border = BorderStroke(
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
                tint = if (family.isPinned) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                },
            )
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
