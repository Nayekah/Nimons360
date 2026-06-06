package com.example.nayakaghanasubrata.feature.map.analytics

import android.location.Location
import com.example.nayakaghanasubrata.feature.map.data.local.LocationHistoryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

data class DailyDistancePoint(
    val dayOfMonth: Int,
    val distanceKm: Double,
)

data class RecentLocationItem(
    val recordedAtMillis: Long,
    val latitude: Double,
    val longitude: Double,
)

data class LocationAnalyticsSummary(
    val totalDistanceKm: Double,
    val monthlyDistanceAverageKm: Double,
    val dailyDistanceAverageKm: Double,
    val activeDays: Int,
    val graphPoints: List<DailyDistancePoint>,
    val recentLocations: List<RecentLocationItem>,
)

object LocationAnalyticsCalculator {

    fun buildSummary(
        history: List<LocationHistoryEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): LocationAnalyticsSummary {
        if (history.isEmpty()) {
            return LocationAnalyticsSummary(
                totalDistanceKm = 0.0,
                monthlyDistanceAverageKm = 0.0,
                dailyDistanceAverageKm = 0.0,
                activeDays = 0,
                graphPoints = emptyList(),
                recentLocations = emptyList(),
            )
        }

        val sortedHistory = history.sortedBy { it.recordedAtMillis }
        val totalDistanceKm = sortedHistory.windowed(size = 2, step = 1, partialWindows = false)
            .sumOf { (first, second) -> distanceKm(first, second) }

        val activeDates = sortedHistory.map {
            Instant.ofEpochMilli(it.recordedAtMillis).atZone(zoneId).toLocalDate()
        }.distinct()

        val monthlyGroups = activeDates.groupBy { YearMonth.from(it) }
        val monthlyDistanceAverageKm = if (monthlyGroups.isEmpty()) 0.0 else {
            totalDistanceKm / monthlyGroups.size
        }
        val dailyDistanceAverageKm = if (activeDates.isEmpty()) 0.0 else {
            totalDistanceKm / activeDates.size
        }

        val currentMonth = YearMonth.now(zoneId)
        val graphPoints = buildGraphPoints(sortedHistory, currentMonth, zoneId)
        val recentLocations = sortedHistory.takeLast(10).asReversed().map {
            RecentLocationItem(
                recordedAtMillis = it.recordedAtMillis,
                latitude = it.latitude,
                longitude = it.longitude,
            )
        }

        return LocationAnalyticsSummary(
            totalDistanceKm = totalDistanceKm.roundToTwoDecimals(),
            monthlyDistanceAverageKm = monthlyDistanceAverageKm.roundToTwoDecimals(),
            dailyDistanceAverageKm = dailyDistanceAverageKm.roundToTwoDecimals(),
            activeDays = activeDates.size,
            graphPoints = graphPoints,
            recentLocations = recentLocations,
        )
    }

    private fun buildGraphPoints(
        history: List<LocationHistoryEntity>,
        month: YearMonth,
        zoneId: ZoneId,
    ): List<DailyDistancePoint> {
        val dailyDistance = linkedMapOf<LocalDate, Double>()
        history.windowed(size = 2, step = 1, partialWindows = false).forEach { (first, second) ->
            val date = Instant.ofEpochMilli(second.recordedAtMillis).atZone(zoneId).toLocalDate()
            if (YearMonth.from(date) == month) {
                dailyDistance[date] = (dailyDistance[date] ?: 0.0) + distanceKm(first, second)
            }
        }
        return dailyDistance.entries.map { entry ->
            DailyDistancePoint(
                dayOfMonth = entry.key.dayOfMonth,
                distanceKm = entry.value.roundToTwoDecimals(),
            )
        }
    }

    private fun distanceKm(first: LocationHistoryEntity, second: LocationHistoryEntity): Double {
        val distance = FloatArray(1)
        Location.distanceBetween(
            first.latitude,
            first.longitude,
            second.latitude,
            second.longitude,
            distance,
        )
        return distance.first().toDouble() / 1000.0
    }

    private fun Double.roundToTwoDecimals(): Double = (this * 100.0).roundToInt() / 100.0
}
