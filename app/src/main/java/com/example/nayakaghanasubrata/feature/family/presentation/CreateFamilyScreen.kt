package com.example.nayakaghanasubrata.feature.family.presentation

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.viewinterop.AndroidView
import com.example.nayakaghanasubrata.R

@Composable
fun CreateFamilyScreen(
    familyName: String,
    familyNameError: String?,
    iconOptions: List<FamilyIconOption>,
    selectedIconId: Int,
    onFamilyNameChanged: (String) -> Unit,
    onIconSelected: (Int) -> Unit,
    onCreateFamily: () -> Unit,
) {
    val onFamilyNameChangedState = rememberUpdatedState(onFamilyNameChanged)
    val onIconSelectedState = rememberUpdatedState(onIconSelected)
    val onCreateFamilyState = rememberUpdatedState(onCreateFamily)

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            val root = LayoutInflater.from(context)
                .inflate(R.layout.screen_create_family, null, false)

            val nameInput = root.findViewById<EditText>(R.id.etFamilyName)
            val selectedIconImage = root.findViewById<ImageView>(R.id.ivSelectedFamilyIcon)
            val iconGrid = root.findViewById<GridLayout>(R.id.gridFamilyIcons)
            val createButton = root.findViewById<Button>(R.id.btnCreateFamily)

            createButton.setOnClickListener { onCreateFamilyState.value() }

            populateIconGrid(
                inflater = LayoutInflater.from(context),
                iconGrid = iconGrid,
                iconOptions = iconOptions,
                onIconSelected = { iconId -> onIconSelectedState.value(iconId) },
            )

            nameInput.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

                override fun afterTextChanged(s: Editable?) {
                    if (nameInput.getTag(R.id.tag_skip_text_watcher) == true) {
                        return
                    }
                    onFamilyNameChangedState.value(s?.toString().orEmpty())
                }
            })

            bindCreateFamilyXml(
                root = root,
                familyName = familyName,
                familyNameError = familyNameError,
                selectedIconImage = selectedIconImage,
                iconGrid = iconGrid,
                selectedIconId = selectedIconId,
                createButton = createButton,
            )

            root
        },
        update = { root ->
            bindCreateFamilyXml(
                root = root,
                familyName = familyName,
                familyNameError = familyNameError,
                selectedIconImage = root.findViewById(R.id.ivSelectedFamilyIcon),
                iconGrid = root.findViewById(R.id.gridFamilyIcons),
                selectedIconId = selectedIconId,
                createButton = root.findViewById(R.id.btnCreateFamily),
            )
        },
    )
}

private fun populateIconGrid(
    inflater: LayoutInflater,
    iconGrid: GridLayout,
    iconOptions: List<FamilyIconOption>,
    onIconSelected: (Int) -> Unit,
) {
    iconGrid.removeAllViews()
    iconGrid.columnCount = if (iconGrid.resources.configuration.screenWidthDp < 360) 3 else 4

    val horizontalMargin = iconGrid.dpToPx(6)
    val bottomMargin = iconGrid.dpToPx(12)

    iconOptions.forEach { iconOption ->
        val iconItem = inflater.inflate(R.layout.item_family_icon_option, iconGrid, false)
        val iconImage = iconItem.findViewById<ImageView>(R.id.ivFamilyIconOption)

        iconItem.tag = iconOption.id
        iconImage.setImageResource(iconOption.drawableResId)
        iconImage.contentDescription = "Family icon option ${iconOption.id}"
        iconItem.setOnClickListener { onIconSelected(iconOption.id) }
        

        val layoutParams = GridLayout.LayoutParams().apply {
            width = 0
            height = ViewGroup.LayoutParams.WRAP_CONTENT
            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins(horizontalMargin, 0, horizontalMargin, bottomMargin)
        }

        iconGrid.addView(iconItem, layoutParams)
    }
}

private fun bindCreateFamilyXml(
    root: View,
    familyName: String,
    familyNameError: String?,
    selectedIconImage: ImageView,
    iconGrid: GridLayout,
    selectedIconId: Int,
    createButton: Button,
) {
    val nameInput = root.findViewById<EditText>(R.id.etFamilyName)
    val nameErrorText = root.findViewById<TextView>(R.id.tvFamilyNameError)
    if (nameInput.text.toString() != familyName) {
        nameInput.setTag(R.id.tag_skip_text_watcher, true)
        nameInput.setText(familyName)
        nameInput.setSelection(familyName.length)
        nameInput.setTag(R.id.tag_skip_text_watcher, false)
    }

    createButton.isEnabled = familyName.isNotBlank()
    createButton.alpha = if (familyName.isNotBlank()) 1f else 0.65f
    nameInput.setBackgroundResource(
        if (familyNameError.isNullOrBlank()) R.drawable.bg_family_name_input else R.drawable.bg_family_name_input_error,
    )
    nameErrorText.visibility = if (familyNameError.isNullOrBlank()) View.GONE else View.VISIBLE
    nameErrorText.text = familyNameError.orEmpty()

    val selectedIcon = FamilyIconCatalog.fromId(selectedIconId)
    selectedIconImage.setImageResource(selectedIcon.drawableResId)

    for (index in 0 until iconGrid.childCount) {
        val child = iconGrid.getChildAt(index)
        val childIconId = child.tag as? Int
        val isSelected = childIconId == selectedIconId
        child.setBackgroundResource(
            if (isSelected) R.drawable.bg_family_icon_tile_selected else R.drawable.bg_family_icon_tile,
        )
    }
}

private fun View.dpToPx(value: Int): Int =
    (value * resources.displayMetrics.density).toInt()
