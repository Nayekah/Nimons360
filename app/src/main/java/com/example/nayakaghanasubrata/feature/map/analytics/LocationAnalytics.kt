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
    val allGraphPoints: Map<YearMonth, List<DailyDistancePoint>> = emptyMap(),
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
                allGraphPoints = emptyMap(),
            )
        }

        val sortedHistory = history.sortedBy { it.recordedAtMillis }
        val movementSegments = sortedHistory.analyticsMovementSegments()
        val totalDistanceKm = movementSegments.sumOf { it.distanceKm }

        val activeDates = movementSegments.map {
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
        val allGraphPoints = buildAllGraphPoints(movementSegments, zoneId)
        val graphPoints = buildGraphPoints(movementSegments, currentMonth, zoneId)
        val recentLocations = sortedHistory.takeLast(MAX_RECENT_LOCATIONS).asReversed().map {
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
            allGraphPoints = allGraphPoints,
        )
    }

    private fun buildAllGraphPoints(
        movementSegments: List<MovementSegment>,
        zoneId: ZoneId,
    ): Map<YearMonth, List<DailyDistancePoint>> {
        return movementSegments
            .groupBy { segment -> YearMonth.from(Instant.ofEpochMilli(segment.recordedAtMillis).atZone(zoneId)) }
            .mapValues { (month, segments) -> buildGraphPoints(segments, month, zoneId) }
    }

    private fun buildGraphPoints(
        movementSegments: List<MovementSegment>,
        month: YearMonth,
        zoneId: ZoneId,
    ): List<DailyDistancePoint> {
        val dailyDistance = linkedMapOf<LocalDate, Double>()
        movementSegments.forEach { segment ->
            val date = Instant.ofEpochMilli(segment.recordedAtMillis).atZone(zoneId).toLocalDate()
            if (YearMonth.from(date) == month) {
                dailyDistance[date] = (dailyDistance[date] ?: 0.0) + segment.distanceKm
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

    private fun List<LocationHistoryEntity>.analyticsMovementSegments(): List<MovementSegment> {
        return windowed(size = 2, step = 1, partialWindows = false).mapNotNull { (first, second) ->
            val distanceKm = distanceKm(first, second)
            val elapsedSeconds = ((second.recordedAtMillis - first.recordedAtMillis) / 1000.0).coerceAtLeast(0.0)
            val distanceMeters = distanceKm * 1000.0
            val speedMetersPerSecond = if (elapsedSeconds > 0.0) distanceMeters / elapsedSeconds else 0.0

            when {
                elapsedSeconds <= 0.0 -> null
                distanceMeters < MIN_ANALYTICS_SEGMENT_METERS -> null
                speedMetersPerSecond > MAX_REASONABLE_MOVEMENT_METERS_PER_SECOND -> null
                else -> MovementSegment(
                    recordedAtMillis = second.recordedAtMillis,
                    distanceKm = distanceKm,
                )
            }
        }
    }

    private data class MovementSegment(
        val recordedAtMillis: Long,
        val distanceKm: Double,
    )

    private const val MAX_RECENT_LOCATIONS = 20
    private const val MIN_ANALYTICS_SEGMENT_METERS = 15.0
    private const val MAX_REASONABLE_MOVEMENT_METERS_PER_SECOND = 8.0
}
