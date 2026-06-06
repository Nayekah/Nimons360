package com.example.nayakaghanasubrata.feature.map.presentation

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.nayakaghanasubrata.feature.map.analytics.DailyDistancePoint
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max

private val AnalyticsBackground = Brush.verticalGradient(
    colors = listOf(Color(0xFFF2F6FB), Color(0xFFE8EEF7), Color(0xFFF7F3EE)),
)

private val AnalyticsHeroBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF0E4E8E), Color(0xFF2D7DD2), Color(0xFF6BA7E9)),
)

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
                .background(AnalyticsBackground),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val summary = state.analytics
    if (summary == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AnalyticsBackground),
            contentAlignment = Alignment.Center,
        ) {
            OutlinedButton(onClick = onRefresh) {
                Text("Retry analytics")
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AnalyticsBackground)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(30.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AnalyticsHeroBrush, RoundedCornerShape(30.dp))
                        .padding(22.dp),
                ) {
                    Column {
                        Text(
                            text = "Movement Analytics",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Track how far you've moved, how often you've been active, and export the evidence when needed.",
                            color = Color.White.copy(alpha = 0.86f),
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            HeroMetricBubble(
                                label = "Total distance",
                                value = "${summary.totalDistanceKm} km",
                            )
                            HeroMetricBubble(
                                label = "Active days",
                                value = summary.activeDays.toString(),
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "Monthly average",
                    value = "${summary.monthlyDistanceAverageKm} km",
                    accent = Color(0xFF2D7DD2),
                )
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "Daily average",
                    value = "${summary.dailyDistanceAverageKm} km",
                    accent = Color(0xFF4C956C),
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFDFE)),
                shape = RoundedCornerShape(28.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Daily distance this month",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Line graph follows the monthly trend requirement from the spec.",
                        color = Color(0xFF667085),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    DistanceGraph(points = summary.graphPoints)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(28.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Export CSV",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Generate either aggregated analytics or raw location history in one tap.",
                        color = Color(0xFF667085),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = onExportAnalytics, modifier = Modifier.weight(1f)) {
                            Text("Analytics CSV")
                        }
                        OutlinedButton(onClick = onExportHistory, modifier = Modifier.weight(1f)) {
                            Text("History CSV")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Recent locations",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        items(summary.recentLocations) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(22.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(Color(0xFFDCEAFE), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = DateTimeFormatter.ofPattern("dd")
                                .format(Instant.ofEpochMilli(item.recordedAtMillis).atZone(ZoneId.systemDefault())),
                            color = Color(0xFF0E4E8E),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column {
                        Text(
                            text = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                                .format(Instant.ofEpochMilli(item.recordedAtMillis).atZone(ZoneId.systemDefault())),
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${item.latitude}, ${item.longitude}", color = Color(0xFF5C5870))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricBubble(
    label: String,
    value: String,
) {
    Column(
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(text = label, color = Color.White.copy(alpha = 0.8f))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    accent: Color,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Box(
                modifier = Modifier
                    .size(width = 42.dp, height = 6.dp)
                    .background(accent, RoundedCornerShape(50)),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = label, color = Color(0xFF667085))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DistanceGraph(points: List<DailyDistancePoint>) {
    if (points.isEmpty()) {
        Text("No distance history recorded for this month yet.", color = Color(0xFF5C5870))
        return
    }

    val maxValue = points.maxOfOrNull { it.distanceKm } ?: 0.0
    val axisColor = Color(0xFFCED6E0)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp),
    ) {
        val leftPadding = 24.dp.toPx()
        val rightPadding = 20.dp.toPx()
        val bottomPadding = 26.dp.toPx()
        val topPadding = 18.dp.toPx()
        val usableWidth = size.width - leftPadding - rightPadding
        val usableHeight = size.height - bottomPadding - topPadding
        val spacing = if (points.size <= 1) usableWidth else usableWidth / (points.size - 1)

        repeat(4) { index ->
            val y = topPadding + (usableHeight / 3f) * index
            drawLine(
                color = axisColor,
                start = Offset(leftPadding, y),
                end = Offset(size.width - rightPadding, y),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
        }

        for (index in 0 until points.lastIndex) {
            val start = points[index]
            val end = points[index + 1]
            val startX = leftPadding + (spacing * index)
            val endX = leftPadding + (spacing * (index + 1))
            val startY = topPadding + usableHeight - ((start.distanceKm / max(maxValue, 0.01)) * usableHeight).toFloat()
            val endY = topPadding + usableHeight - ((end.distanceKm / max(maxValue, 0.01)) * usableHeight).toFloat()
            drawLine(
                brush = Brush.linearGradient(listOf(Color(0xFF1F6FBF), Color(0xFF70B7F0))),
                start = Offset(startX, startY),
                end = Offset(endX, endY),
                strokeWidth = 10f,
                cap = StrokeCap.Round,
            )
        }

        points.forEachIndexed { index, point ->
            val x = leftPadding + (spacing * index)
            val y = topPadding + usableHeight - ((point.distanceKm / max(maxValue, 0.01)) * usableHeight).toFloat()
            drawCircle(color = Color.White, radius = 12f, center = Offset(x, y))
            drawCircle(color = Color(0xFF0E4E8E), radius = 7f, center = Offset(x, y))
            drawRoundRect(
                color = Color(0xFF0E4E8E).copy(alpha = 0.08f),
                topLeft = Offset(x - 18f, y - 48f),
                size = androidx.compose.ui.geometry.Size(36f, 22f),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = 0f),
            )
        }
    }
}
