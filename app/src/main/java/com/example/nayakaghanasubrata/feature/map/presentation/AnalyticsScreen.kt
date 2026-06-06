package com.example.nayakaghanasubrata.feature.map.presentation

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.core.content.FileProvider
import com.example.nayakaghanasubrata.feature.map.analytics.DailyDistancePoint
import com.example.nayakaghanasubrata.feature.map.analytics.RecentLocationItem
import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max

private val ScreenBackground = Color(0xFFF6F9FC)
private val PrimaryBlue = Color(0xFF1976D2)
private val PrimaryBlueDark = Color(0xFF176CC1)
private val TextPrimary = Color(0xFF22202A)
private val TextSecondary = Color(0xFF74717D)
private val DividerColor = Color(0xFFE2E8F0)

@Composable
fun AnalyticsScreen(
    state: MapToolsUiState,
    onRefresh: () -> Unit,
    onExportAnalytics: () -> Unit,
    onExportHistory: () -> Unit,
    onShareFileConsumed: () -> Unit,
) {
    val context = LocalContext.current

    LaunchedEffect(state.pendingShareFilePath) {
        val path = state.pendingShareFilePath ?: return@LaunchedEffect
        val file = File(path)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share CSV export"))
        onShareFileConsumed()
    }

    if (state.loadingAnalytics && state.analytics == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ScreenBackground),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = PrimaryBlue)
        }
        return
    }

    val summary = state.analytics
    if (summary == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ScreenBackground),
            contentAlignment = Alignment.Center,
        ) {
            OutlinedButton(onClick = onRefresh) {
                Text("Retry analytics")
            }
        }
        return
    }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var showAllLocations by remember { mutableStateOf(false) }
    var monthPickerVisible by remember { mutableStateOf(false) }
    val selectedGraphPoints = summary.allGraphPoints[selectedMonth].orEmpty()
    val visibleRecentLocations = if (showAllLocations) {
        summary.recentLocations
    } else {
        summary.recentLocations.take(5)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }

        item {
            MonthlyHeroCard(
                monthlyDistanceKm = summary.monthlyDistanceAverageKm,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = "ruler",
                    value = summary.totalDistanceKm.formatKm(),
                    label = "Total km",
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = "calendar",
                    value = summary.dailyDistanceAverageKm.formatKm(),
                    label = "Avg/day km",
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = "flame",
                    value = summary.activeDays.toString(),
                    label = "Active days",
                )
            }
        }

        item {
            DailyDistanceCard(
                points = selectedGraphPoints,
                selectedMonth = selectedMonth,
                onPreviousMonth = { selectedMonth = selectedMonth.minusMonths(1) },
                onNextMonth = { selectedMonth = selectedMonth.plusMonths(1) },
                onOpenPicker = { monthPickerVisible = true },
            )
        }

        item {
            RecentLocationsCard(
                locations = visibleRecentLocations,
                showAll = showAllLocations,
                totalLocations = summary.recentLocations.size,
                onSeeAllClick = { showAllLocations = !showAllLocations },
            )
        }

        item {
            OutlinedButton(
                onClick = onExportAnalytics,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.4.dp, PrimaryBlue),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryBlue),
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Export to CSV",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }

    if (monthPickerVisible) {
        MonthYearPickerDialog(
            initialMonth = selectedMonth,
            onDismiss = { monthPickerVisible = false },
            onConfirm = { month ->
                selectedMonth = month
                monthPickerVisible = false
            },
        )
    }
}

@Composable
private fun MonthlyHeroCard(monthlyDistanceKm: Double) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PrimaryBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1774D0), Color(0xFF1D7DD8), Color(0xFF237AD0)),
                    ),
                )
                .padding(horizontal = 28.dp, vertical = 25.dp),
        ) {
            Column {
                Text(
                    text = "THIS MONTH",
                    color = Color.White.copy(alpha = 0.55f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = monthlyDistanceKm.formatKm(),
                        color = Color.White,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "km",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "You've walked ${monthlyDistanceKm.formatKm()} km this month",
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(88.dp)
                    .background(Color.White.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                TrendGlyph()
            }
        }
    }
}

@Composable
private fun TrendGlyph() {
    Canvas(modifier = Modifier.size(48.dp)) {
        val points = listOf(
            Offset(size.width * 0.18f, size.height * 0.76f),
            Offset(size.width * 0.36f, size.height * 0.43f),
            Offset(size.width * 0.55f, size.height * 0.30f),
            Offset(size.width * 0.73f, size.height * 0.22f),
            Offset(size.width * 0.88f, size.height * 0.28f),
        )
        for (index in 0 until points.lastIndex) {
            drawLine(
                color = Color.White,
                start = points[index],
                end = points[index + 1],
                strokeWidth = 5f,
                cap = StrokeCap.Round,
            )
        }
        points.forEach { point ->
            drawCircle(color = Color.White, radius = 4.5f, center = point)
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier,
    icon: String,
    value: String,
    label: String,
) {
    Card(
        modifier = modifier.height(132.dp),
        shape = RoundedCornerShape(13.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            SmallMetricIcon(icon)
            Column {
                Text(
                    text = value,
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun SmallMetricIcon(kind: String) {
    when (kind) {
        "ruler" -> Canvas(modifier = Modifier.size(26.dp)) {
            rotate(-42f) {
                drawRoundRect(
                    color = Color(0xFFD8E5F1),
                    topLeft = Offset(size.width * 0.36f, 0f),
                    size = Size(size.width * 0.28f, size.height),
                    cornerRadius = CornerRadius(3f, 3f),
                )
                drawRoundRect(
                    color = Color(0xFF9DB5C9),
                    topLeft = Offset(size.width * 0.43f, size.height * 0.1f),
                    size = Size(size.width * 0.14f, size.height * 0.8f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }
        }

        "calendar" -> Box(
            modifier = Modifier
                .size(24.dp)
                .background(Color(0xFFF4F0EE), RoundedCornerShape(3.dp))
                .border(1.dp, Color(0xFFE1D9D6), RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("17", color = Color(0xFF7B6E6B), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(Color(0xFFB64B45), RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
            )
        }

        else -> Text(
            text = "!",
            color = Color(0xFFFF6D2D),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
        )
    }
}

@Composable
private fun DailyDistanceCard(
    points: List<DailyDistancePoint>,
    selectedMonth: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenPicker: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Daily Distance",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                MonthSwitcher(
                    selectedMonth = selectedMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onOpenPicker = onOpenPicker,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            DailyDistanceBarChart(points, selectedMonth)
            if (points.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No location distance recorded for this month.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun MonthSwitcher(
    selectedMonth: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenPicker: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = "Previous month",
            tint = PrimaryBlue,
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onPreviousMonth),
        )
        Text(
            text = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH).format(selectedMonth),
            color = PrimaryBlue,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable(onClick = onOpenPicker),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Next month",
            tint = PrimaryBlue,
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onNextMonth),
        )
    }
}

@Composable
private fun MonthYearPickerDialog(
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    onConfirm: (YearMonth) -> Unit,
) {
    var monthInput by remember { mutableStateOf(initialMonth.monthValue.toString()) }
    var yearInput by remember { mutableStateOf(initialMonth.year.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    var monthHasError by remember { mutableStateOf(false) }
    var yearHasError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        textContentColor = TextPrimary,
        titleContentColor = TextPrimary,
        title = { Text("Choose Month") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = monthInput,
                    onValueChange = { value ->
                        monthInput = value.filter { it.isDigit() }.take(2)
                        monthHasError = false
                        error = null
                    },
                    label = { Text("Month (1-12)") },
                    isError = monthHasError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = whiteTextFieldColors(),
                )
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { value ->
                        yearInput = value.filter { it.isDigit() }.take(4)
                        yearHasError = false
                        error = null
                    },
                    label = { Text("Year") },
                    isError = yearHasError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = whiteTextFieldColors(),
                )
                error?.let {
                    Text(
                        text = it,
                        color = Color(0xFFB3261E),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val month = monthInput.toIntOrNull()
                    val year = yearInput.toIntOrNull()
                    when {
                        month == null || month !in 1..12 -> {
                            monthHasError = true
                            yearHasError = false
                            error = "Month must be between 1 and 12."
                        }
                        year == null || year !in 2000..2100 -> {
                            monthHasError = false
                            yearHasError = true
                            error = "Year must be between 2000 and 2100."
                        }
                        else -> onConfirm(YearMonth.of(year, month))
                    }
                },
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun whiteTextFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    disabledContainerColor = Color.White,
    errorContainerColor = Color.White,
    focusedIndicatorColor = PrimaryBlue,
    unfocusedIndicatorColor = Color(0xFFCBD5E1),
    focusedLabelColor = PrimaryBlue,
    unfocusedLabelColor = Color(0xFF667085),
)

@Composable
private fun DailyDistanceBarChart(
    points: List<DailyDistancePoint>,
    selectedMonth: YearMonth,
) {
    val dayMap = points.associateBy { it.dayOfMonth }
    val days = 1..selectedMonth.lengthOfMonth()
    val today = Instant.now().atZone(ZoneId.systemDefault()).dayOfMonth
    val currentMonth = YearMonth.now()
    val maxDistance = max(points.maxOfOrNull { it.distanceKm } ?: 0.0, 0.01)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(145.dp),
    ) {
        val chartTop = 2.dp.toPx()
        val chartBottom = size.height - 24.dp.toPx()
        val chartHeight = chartBottom - chartTop
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (days.count() - 1)) / days.count()).coerceAtLeast(3.dp.toPx())

        days.forEachIndexed { index, day ->
            val distance = dayMap[day]?.distanceKm ?: 0.0
            val normalized = if (distance <= 0.0) 0.0 else (distance / max(maxDistance, 1.2)).coerceIn(0.12, 1.0)
            val barHeight = (chartHeight * normalized).toFloat()
            val x = index * (barWidth + gap)
            val color = if (selectedMonth == currentMonth && day == today) PrimaryBlue else Color(0xFFE3F0FF)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, chartBottom - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
        }

        listOf(1, 5, 10, 15, 20, 25, 30).filter { it <= selectedMonth.lengthOfMonth() }.forEach { label ->
            val index = (label - 1).coerceIn(0, days.count() - 1)
            val x = index * (barWidth + gap) + barWidth / 2f
            drawContext.canvas.nativeCanvas.drawText(
                label.toString(),
                x,
                size.height - 2.dp.toPx(),
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(169, 166, 177)
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = 11.dp.toPx()
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                },
            )
        }
    }
}

@Composable
private fun RecentLocationsCard(
    locations: List<RecentLocationItem>,
    showAll: Boolean,
    totalLocations: Int,
    onSeeAllClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Recent Locations",
                color = TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = if (showAll) "Show Less" else "See All",
                color = PrimaryBlue,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clickable(onClick = onSeeAllClick),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column {
                if (locations.isEmpty()) {
                    Text(
                        text = "No recent locations recorded yet.",
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    locations.forEachIndexed { index, location ->
                        RecentLocationRow(
                            item = location,
                            isFirst = index == 0,
                        )
                        if (index != locations.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(DividerColor),
                            )
                        }
                    }
                    if (showAll) {
                        Text(
                            text = "Showing latest $totalLocations recent locations.",
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentLocationRow(
    item: RecentLocationItem,
    isFirst: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(if (isFirst) Color(0xFF34A853) else PrimaryBlueDark, CircleShape),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = "${item.latitude.formatCoordinate()}, ${item.longitude.formatCoordinate()}",
            modifier = Modifier.weight(1f),
            color = Color(0xFF5E5A68),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = item.recordedAtMillis.relativeTimeLabel(),
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun Double.formatKm(): String = if (this % 1.0 == 0.0) {
    toInt().toString()
} else {
    "%.1f".format(this)
}

private fun Double.formatCoordinate(): String = "%.4f".format(this)

private fun Long.relativeTimeLabel(): String {
    val then = Instant.ofEpochMilli(this)
    val now = Instant.now()
    val minutes = ChronoUnit.MINUTES.between(then, now).coerceAtLeast(0)
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60}h ${minutes % 60}m ago"
        else -> "${minutes / (24 * 60)}d ago"
    }
}
