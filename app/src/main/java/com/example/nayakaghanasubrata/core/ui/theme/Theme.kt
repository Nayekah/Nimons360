package com.example.nayakaghanasubrata.core.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = BluePrimary,
    onPrimary = Color.White,
    primaryContainer = BluePrimaryContainer,
    onPrimaryContainer = Color(0xFF0E3B6D),
    secondary = BlueSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F1FD),
    onSecondaryContainer = Color(0xFF11385E),
    tertiary = BlueSurfaceTint,
    onTertiary = Color.White,
    background = AppSurface,
    onBackground = Color(0xFF172033),
    surface = AppSurface,
    onSurface = Color(0xFF172033),
    surfaceVariant = AppSurfaceVariant,
    onSurfaceVariant = Color(0xFF5F6B7A),
    outline = AppOutline,
)

private val AppStatusBarColor = Color(0xFFF6F9FC)
private val AppNavigationBarColor = Color(0xFFEAF1F8)

@Composable
fun Nimons360NGSTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = AppStatusBarColor.toArgb()
            window.navigationBarColor = AppNavigationBarColor.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
