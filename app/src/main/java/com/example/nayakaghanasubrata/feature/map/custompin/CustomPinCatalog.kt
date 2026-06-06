package com.example.nayakaghanasubrata.feature.map.custompin

import android.content.Context
import java.io.File

data class CustomPinOption(
    val id: String,
    val title: String,
    val url: String,
)

object CustomPinCatalog {
    val options = listOf(
        CustomPinOption("redpin", "Pin Point", "https://mad.labpro.hmif.dev/assets/pin/redpin.png"),
        CustomPinOption("lizard", "Lizard", "https://mad.labpro.hmif.dev/assets/pin/lizard.png"),
        CustomPinOption("star", "Star", "https://mad.labpro.hmif.dev/assets/pin/star.png"),
        CustomPinOption("moon", "Moon", "https://mad.labpro.hmif.dev/assets/pin/moon.png"),
        CustomPinOption("smile", "Smile", "https://mad.labpro.hmif.dev/assets/pin/smile.png"),
    )

    fun fromId(id: String): CustomPinOption? = options.firstOrNull { it.id == id }

    fun resolveFile(context: Context, pinId: String): File {
        val directory = File(context.filesDir, "custom_pins").apply { mkdirs() }
        return File(directory, "$pinId.png")
    }
}
