package com.example.nayakaghanasubrata.feature.home.presentation

import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.databinding.ItemHomeDiscoverFamilyBinding
import com.example.nayakaghanasubrata.databinding.ItemHomeMyFamilyBinding
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyIconCatalog
import com.example.nayakaghanasubrata.feature.family.presentation.HomeDiscoverFamilyUiState
import com.example.nayakaghanasubrata.feature.family.presentation.HomeMyFamilyUiState

@Composable
fun HomeScreen(
    myFamilies: List<HomeMyFamilyUiState>,
    discoverFamilies: List<HomeDiscoverFamilyUiState>,
    isRefreshing: Boolean,
    onMyFamilyClick: (Int) -> Unit,
    onDiscoverFamilyClick: (Int) -> Unit,
    onRefresh: () -> Unit,
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    key(isLandscape) {
        AndroidView(
            factory = { context ->
                LayoutInflater.from(context).inflate(R.layout.view_home, null, false)
            },
            update = { view ->
                val root = view as SwipeRefreshLayout
                root.setOnRefreshListener { onRefresh() }
                root.isRefreshing = isRefreshing

                val myFamiliesScroll = root.findViewById<View>(R.id.myFamiliesScroll)
                val myFamiliesEmptyText = root.findViewById<View>(R.id.myFamiliesEmptyText)
                val myFamiliesContainer = root.findViewById<LinearLayout>(R.id.myFamiliesContainer)

                myFamiliesScroll.isVisible = myFamilies.isNotEmpty()
                myFamiliesEmptyText.isVisible = myFamilies.isEmpty()
                myFamiliesContainer.removeAllViews()

            val inflater = LayoutInflater.from(root.context)

            myFamilies.forEachIndexed { index, family ->
                val itemBinding = ItemHomeMyFamilyBinding.inflate(inflater, myFamiliesContainer, false)
                bindFamilyIcon(itemBinding.familyIconImage, family.iconUrl)
                itemBinding.familyNameText.text = family.name
                itemBinding.memberCountText.text = family.memberCountLabel
                bindMemberBadges(itemBinding.memberBadgeContainer, family.memberInitials)
                itemBinding.root.setOnClickListener { onMyFamilyClick(family.id) }

                val params = if (isLandscape) {
                    val verticalSpacing = if (index == myFamilies.lastIndex) 0 else root.context.dp(12)
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = verticalSpacing
                    }
                } else {
                    val cardSpacing = if (index == myFamilies.lastIndex) 0 else root.context.dp(12)
                    LinearLayout.LayoutParams(
                        root.context.dp(164),
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = cardSpacing
                    }
                }
                itemBinding.root.layoutParams = params
                myFamiliesContainer.addView(itemBinding.root)
            }

            val discoverFamiliesContainer = root.findViewById<LinearLayout>(R.id.discoverFamiliesContainer)
            val discoverFamiliesEmptyText = root.findViewById<View>(R.id.discoverFamiliesEmptyText)

            discoverFamiliesEmptyText.isVisible = discoverFamilies.isEmpty()
            discoverFamiliesContainer.isVisible = discoverFamilies.isNotEmpty()
            discoverFamiliesContainer.removeAllViews()

            discoverFamilies.forEachIndexed { index, family ->
                val itemBinding = ItemHomeDiscoverFamilyBinding.inflate(inflater, discoverFamiliesContainer, false)
                bindFamilyIcon(itemBinding.familyIconImage, family.iconUrl)
                itemBinding.familyNameText.text = family.name
                bindMemberBadges(itemBinding.memberBadgeContainer, family.memberInitials)
                itemBinding.root.setOnClickListener { onDiscoverFamilyClick(family.id) }
                itemBinding.actionText.setOnClickListener { onDiscoverFamilyClick(family.id) }
                itemBinding.actionText.contentDescription = "View ${family.name}"
                discoverFamiliesContainer.addView(itemBinding.root)

                if (index != discoverFamilies.lastIndex) {
                    discoverFamiliesContainer.addView(createDivider(root.context))
                }
            }
        },
    )
}
}

private fun createDivider(context: android.content.Context): View {
    return View(context).apply {
        setBackgroundColor(0xFFE7E3ED.toInt())
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            context.dp(1),
        ).apply {
            marginStart = context.dp(16)
            marginEnd = context.dp(16)
        }
    }
}

private fun bindFamilyIcon(imageView: android.widget.ImageView, iconUrl: String) {
    val drawableRes = FamilyIconCatalog.fromUrl(iconUrl)?.drawableResId ?: R.drawable.family_icon_1
    imageView.setImageResource(drawableRes)
}

private fun bindMemberBadges(container: LinearLayout, initials: List<String>) {
    container.removeAllViews()
    container.isVisible = initials.isNotEmpty()

    initials.forEachIndexed { index, initial ->
        val size = container.context.dp(22)
        val badge = TextView(container.context).apply {
            text = initial
            contentDescription = "${initial} ${index}"
            setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM)
            setTextColor(ContextCompat.getColor(context, android.R.color.white))
            setAutoSizeTextTypeUniformWithConfiguration(
                8,
                12,
                1,
                TypedValue.COMPLEX_UNIT_SP
            )
            gravity = android.view.Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD

            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(BADGE_COLORS[index % BADGE_COLORS.size])
            }
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginStart = if (index == 0) 0 else container.context.dp(-6)
            }
        }
        container.addView(badge)
    }
}

private fun android.content.Context.dp(value: Int): Int {
    return (value * resources.displayMetrics.density).toInt()
}

private val BADGE_COLORS = listOf(
    0xFF1A5FA8.toInt(),
    0xFFD64545.toInt(),
    0xFF3A9158.toInt(),
    0xFFF28C28.toInt(),
    0xFF7E57C2.toInt(),
)
