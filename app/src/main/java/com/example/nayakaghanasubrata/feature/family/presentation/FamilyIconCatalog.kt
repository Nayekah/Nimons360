package com.example.nayakaghanasubrata.feature.family.presentation

import com.example.nayakaghanasubrata.R

data class FamilyIconOption(
    val id: Int,
    val iconUrl: String,
    val drawableResId: Int,
)

object FamilyIconCatalog {
    private const val ASSET_BASE_URL = "https://mad.labpro.hmif.dev/assets"

    val options = listOf(
        FamilyIconOption(
            id = 1,
            iconUrl = "$ASSET_BASE_URL/family_icon_1.png",
            drawableResId = R.drawable.family_icon_1,
        ),
        FamilyIconOption(
            id = 2,
            iconUrl = "$ASSET_BASE_URL/family_icon_2.png",
            drawableResId = R.drawable.family_icon_2,
        ),
        FamilyIconOption(
            id = 3,
            iconUrl = "$ASSET_BASE_URL/family_icon_3.png",
            drawableResId = R.drawable.family_icon_3,
        ),
        FamilyIconOption(
            id = 4,
            iconUrl = "$ASSET_BASE_URL/family_icon_4.png",
            drawableResId = R.drawable.family_icon_4,
        ),
        FamilyIconOption(
            id = 5,
            iconUrl = "$ASSET_BASE_URL/family_icon_5.png",
            drawableResId = R.drawable.family_icon_5,
        ),
        FamilyIconOption(
            id = 6,
            iconUrl = "$ASSET_BASE_URL/family_icon_6.png",
            drawableResId = R.drawable.family_icon_6,
        ),
        FamilyIconOption(
            id = 7,
            iconUrl = "$ASSET_BASE_URL/family_icon_7.png",
            drawableResId = R.drawable.family_icon_7,
        ),
        FamilyIconOption(
            id = 8,
            iconUrl = "$ASSET_BASE_URL/family_icon_8.png",
            drawableResId = R.drawable.family_icon_8,
        ),
    )

    private val optionsById = options.associateBy(FamilyIconOption::id)
    private val optionsByUrl = options.associateBy(FamilyIconOption::iconUrl)

    val default = options.first()

    fun fromId(id: Int): FamilyIconOption = optionsById[id] ?: default

    fun fromUrl(iconUrl: String): FamilyIconOption? = optionsByUrl[iconUrl]
}
