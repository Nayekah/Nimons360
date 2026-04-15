package com.example.nayakaghanasubrata.feature.family.presentation

import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.nayakaghanasubrata.R

@Composable
fun FamiliesScreen(
    selectedFilter: FamiliesFilter,
    allFamilies: List<FamilyListItemUiState>,
    myFamilies: List<FamilyListItemUiState>,
    onFilterSelected: (FamiliesFilter) -> Unit,
    onFamilySelected: (Int) -> Unit,
) {
    val onFilterSelectedState = rememberUpdatedState(onFilterSelected)
    val onFamilySelectedState = rememberUpdatedState(onFamilySelected)

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            val root = LayoutInflater.from(context).inflate(R.layout.screen_families, null, false)

            root.findViewById<TextView>(R.id.btnFilterAll).setOnClickListener {
                onFilterSelectedState.value(FamiliesFilter.ALL)
            }
            root.findViewById<TextView>(R.id.btnFilterMine).setOnClickListener {
                onFilterSelectedState.value(FamiliesFilter.MY)
            }

            bindFamiliesXml(
                root = root,
                selectedFilter = selectedFilter,
                allFamilies = allFamilies,
                myFamilies = myFamilies,
                onFamilySelected = { familyId -> onFamilySelectedState.value(familyId) },
            )

            root
        },
        update = { root ->
            bindFamiliesXml(
                root = root,
                selectedFilter = selectedFilter,
                allFamilies = allFamilies,
                myFamilies = myFamilies,
                onFamilySelected = { familyId -> onFamilySelectedState.value(familyId) },
            )
        },
    )
}

private fun bindFamiliesXml(
    root: View,
    selectedFilter: FamiliesFilter,
    allFamilies: List<FamilyListItemUiState>,
    myFamilies: List<FamilyListItemUiState>,
    onFamilySelected: (Int) -> Unit,
) {
    val allFilterButton = root.findViewById<TextView>(R.id.btnFilterAll)
    val myFilterButton = root.findViewById<TextView>(R.id.btnFilterMine)
    val summaryText = root.findViewById<TextView>(R.id.tvFamiliesSummary)
    val emptyText = root.findViewById<TextView>(R.id.tvFamiliesEmpty)
    val listContainer = root.findViewById<LinearLayout>(R.id.layoutFamiliesList)
    val families = if (selectedFilter == FamiliesFilter.ALL) allFamilies else myFamilies

    bindFilterChip(
        view = allFilterButton,
        selected = selectedFilter == FamiliesFilter.ALL,
    )
    bindFilterChip(
        view = myFilterButton,
        selected = selectedFilter == FamiliesFilter.MY,
    )

    summaryText.text = when (selectedFilter) {
        FamiliesFilter.ALL -> "Browse all families available on the server."
        FamiliesFilter.MY -> "See families that you have already joined."
    }

    emptyText.visibility = if (families.isEmpty()) View.VISIBLE else View.GONE
    emptyText.text = when (selectedFilter) {
        FamiliesFilter.ALL -> "No families available right now."
        FamiliesFilter.MY -> "You have not joined any family yet."
    }

    listContainer.removeAllViews()
    if (families.isEmpty()) {
        return
    }

    val inflater = LayoutInflater.from(root.context)
    families.forEach { family ->
        val itemView = inflater.inflate(R.layout.item_family_list, listContainer, false)
        val iconView = itemView.findViewById<ImageView>(R.id.ivFamilyIcon)
        val nameView = itemView.findViewById<TextView>(R.id.tvFamilyName)
        val subtitleView = itemView.findViewById<TextView>(R.id.tvFamilySubtitle)
        val badgeView = itemView.findViewById<TextView>(R.id.tvFamilyBadge)

        val iconRes = FamilyIconCatalog.fromUrl(family.iconUrl)?.drawableResId ?: R.drawable.family_icon_1
        iconView.setImageResource(iconRes)
        nameView.text = family.name
        subtitleView.text = family.subtitle
        badgeView.text = family.badgeText
        itemView.setOnClickListener { onFamilySelected(family.id) }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        params.bottomMargin = itemView.dpToPx(12)

        listContainer.addView(itemView, params)
    }
}

private fun bindFilterChip(view: TextView, selected: Boolean) {
    view.setBackgroundResource(
        if (selected) R.drawable.bg_filter_chip_selected else R.drawable.bg_filter_chip_unselected,
    )
    view.setTextColor(
        if (selected) 0xFFFFFFFF.toInt() else 0xFF42526B.toInt(),
    )
}

private fun View.dpToPx(value: Int): Int =
    (value * resources.displayMetrics.density).toInt()
