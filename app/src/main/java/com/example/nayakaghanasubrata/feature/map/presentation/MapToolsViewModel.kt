package com.example.nayakaghanasubrata.feature.map.presentation

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.nayakaghanasubrata.feature.map.analytics.LocationAnalyticsCalculator
import com.example.nayakaghanasubrata.feature.map.analytics.LocationAnalyticsSummary
import com.example.nayakaghanasubrata.feature.map.custompin.CustomPinCatalog
import com.example.nayakaghanasubrata.feature.map.custompin.CustomPinDownloadService
import com.example.nayakaghanasubrata.feature.map.data.local.LocationHistoryRepository
import com.example.nayakaghanasubrata.core.preferences.AppPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class MapToolsUiState(
    val loadingAnalytics: Boolean = false,
    val analytics: LocationAnalyticsSummary? = null,
    val downloadedPinIds: Set<String> = emptySet(),
    val selectedPinId: String? = null,
    val pendingShareFilePath: String? = null,
    val feedbackMessage: String? = null,
)

class MapToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext get() = getApplication<Application>().applicationContext
    private val historyRepository = LocationHistoryRepository(appContext)
    private val preferencesRepository = AppPreferencesRepository(appContext)

    private val _uiState = MutableStateFlow(MapToolsUiState())
    val uiState: StateFlow<MapToolsUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        refreshAnalytics()
    }

    fun refreshAnalytics() {
        viewModelScope.launch {
            _uiState.update { it.copy(loadingAnalytics = true) }
            runCatching {
                val history = historyRepository.getAll()
                LocationAnalyticsCalculator.buildSummary(history)
            }.onSuccess { summary ->
                _uiState.update { it.copy(loadingAnalytics = false, analytics = summary) }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        loadingAnalytics = false,
                        feedbackMessage = "Analytics belum bisa dimuat sekarang.",
                    )
                }
            }
        }
    }

    fun selectCustomPin(pinId: String?) {
        preferencesRepository.setSelectedCustomPin(pinId)
    }

    fun downloadCustomPin(pinId: String) {
        val pin = CustomPinCatalog.fromId(pinId) ?: return
        val intent = Intent(appContext, CustomPinDownloadService::class.java).apply {
            putExtra(CustomPinDownloadService.EXTRA_PIN_ID, pin.id)
            putExtra(CustomPinDownloadService.EXTRA_PIN_URL, pin.url)
        }
        ContextCompat.startForegroundService(appContext, intent)
        _uiState.update { it.copy(feedbackMessage = "Download pin dimulai. Progres ada di notifikasi Android.") }
    }

    fun exportAnalyticsCsv() {
        viewModelScope.launch {
            runCatching {
                val summary = uiState.value.analytics ?: LocationAnalyticsCalculator.buildSummary(historyRepository.getAll())
                val dir = File(appContext.cacheDir, "cache_exports").apply { mkdirs() }
                val file = File(dir, "analytics_export.csv")
                file.writeText(buildAnalyticsCsv(summary))
                file.absolutePath
            }.onSuccess { path ->
                _uiState.update { it.copy(pendingShareFilePath = path) }
            }.onFailure {
                _uiState.update { it.copy(feedbackMessage = "Gagal menyiapkan export analytics.") }
            }
        }
    }

    fun exportHistoryCsv() {
        viewModelScope.launch {
            runCatching {
                val dir = File(appContext.cacheDir, "cache_exports").apply { mkdirs() }
                val file = File(dir, "location_history_export.csv")
                file.writeText(buildHistoryCsv())
                file.absolutePath
            }.onSuccess { path ->
                _uiState.update { it.copy(pendingShareFilePath = path) }
            }.onFailure {
                _uiState.update { it.copy(feedbackMessage = "Gagal menyiapkan export history.") }
            }
        }
    }

    fun consumeShareFile() {
        _uiState.update { it.copy(pendingShareFilePath = null) }
    }

    fun consumeFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.downloadedCustomPinsFlow.collectLatest { downloadedPins ->
                _uiState.update { it.copy(downloadedPinIds = downloadedPins) }
            }
        }

        viewModelScope.launch {
            preferencesRepository.selectedCustomPinFlow.collectLatest { selectedPinId ->
                _uiState.update { it.copy(selectedPinId = selectedPinId) }
            }
        }
    }

    private suspend fun buildHistoryCsv(): String {
        val formatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME
        val history = historyRepository.getAll()
        return buildString {
            appendLine("timestamp,latitude,longitude")
            history.forEach { item ->
                val timestamp = formatter.format(Instant.ofEpochMilli(item.recordedAtMillis).atZone(ZoneId.systemDefault()))
                appendLine("$timestamp,${item.latitude},${item.longitude}")
            }
        }
    }

    private fun buildAnalyticsCsv(summary: LocationAnalyticsSummary): String {
        return buildString {
            appendLine("metric,value")
            appendLine("total_distance_km,${summary.totalDistanceKm}")
            appendLine("monthly_distance_average_km,${summary.monthlyDistanceAverageKm}")
            appendLine("daily_distance_average_km,${summary.dailyDistanceAverageKm}")
            appendLine("active_days,${summary.activeDays}")
            appendLine()
            appendLine("daily_graph_day,daily_graph_distance_km")
            summary.graphPoints.forEach { point ->
                appendLine("${point.dayOfMonth},${point.distanceKm}")
            }
        }
    }
}
