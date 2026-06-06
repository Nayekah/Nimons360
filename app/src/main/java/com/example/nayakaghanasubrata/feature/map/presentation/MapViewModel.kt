package com.example.nayakaghanasubrata.feature.map.presentation

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.core.websocket.WebSocketManager
import com.example.nayakaghanasubrata.core.websocket.WsUpdatePresencePayload
import com.example.nayakaghanasubrata.feature.family.data.FamilyRepository
import com.example.nayakaghanasubrata.feature.map.data.local.FavoriteLocationRepository
import com.example.nayakaghanasubrata.feature.profile.data.ProfilePreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "MapViewModel"
private const val PRESENCE_INTERVAL_MS = 1000L
private const val STALE_THRESHOLD_MS = 5000L

class MapViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {

    private val context: Context get() = getApplication()
    private val sessionManager = SessionManager(context)
    private val wsManager = WebSocketManager.getInstance()
    private val familyRepository = FamilyRepository(sessionManager)
    private val favoriteLocationRepository = FavoriteLocationRepository(context)
    private val profilePreferences = ProfilePreferences(context)

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private var presenceJob: Job? = null
    private var staleCleanupJob: Job? = null
    private var sessionInitialized = false

    var currentUserName: String = "Me"
    var currentUserEmail: String = ""
    var token: String? = null

    init {
        loadFamilyChips()
        loadFavoriteLocations()
        observePresenceUpdates()
        startStaleCleanup()
    }

    fun onPermissionGranted() {
        _uiState.update { it.copy(locationPermissionGranted = true) }
    }

    fun onLocationUpdated(lat: Double, lng: Double) {
        _uiState.update {
            it.copy(
                currentLat = lat,
                currentLng = lng,
                hasLocationFix = true,
            )
        }
    }

    fun onFamilyChipSelected(familyId: Int) {
        _uiState.update { state ->
            val selectedMarkerStillVisible = state.selectedMarker?.let { marker ->
                marker.isCurrentUser ||
                    familyId == 0 ||
                    state.memberFamilyIds[marker.userId]?.contains(familyId) == true
            } ?: true

            state.copy(
                selectedFamilyId = familyId,
                selectedMarker = if (selectedMarkerStillVisible) state.selectedMarker else null,
            )
        }
    }

    fun onMarkerTapped(marker: MemberMarker) {
        _uiState.update { it.copy(selectedMarker = marker) }
    }

    fun onDismissMarkerInfo() {
        _uiState.update { it.copy(selectedMarker = null) }
    }

    fun addFavoriteLocation(
        criteria: String,
        name: String,
        description: String,
        latitude: Double,
        longitude: Double,
    ) {
        viewModelScope.launch {
            try {
                favoriteLocationRepository.insert(
                    criteria = criteria,
                    name = name,
                    description = description,
                    latitude = latitude,
                    longitude = longitude,
                )
                loadFavoriteLocations()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to insert favorite location", e)
            }
        }
    }

    fun updateFavoriteLocation(
        id: Long,
        criteria: String,
        name: String,
        description: String,
        latitude: Double,
        longitude: Double,
    ) {
        viewModelScope.launch {
            try {
                favoriteLocationRepository.update(
                    id = id,
                    criteria = criteria,
                    name = name,
                    description = description,
                    latitude = latitude,
                    longitude = longitude,
                )
                loadFavoriteLocations()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update favorite location", e)
            }
        }
    }

    fun removeFavoriteLocation(id: Long) {
        viewModelScope.launch {
            try {
                favoriteLocationRepository.deleteById(id)
                loadFavoriteLocations()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete favorite location", e)
            }
        }
    }

    fun initSession() {
        if (sessionInitialized) return
        sessionInitialized = true

        viewModelScope.launch {
            currentUserName = sessionManager.getUserName() ?: "Me"
            currentUserEmail = sessionManager.getUserEmail() ?: ""
            token = sessionManager.getTokenOnce()
            ensureWebSocketConnected()
        }
    }

    fun startSendingPresence() {
        presenceJob?.cancel()
        presenceJob = viewModelScope.launch {
            while (isActive) {
                val state = _uiState.value
                val battery = readBatteryLevel()
                val internet = readInternetStatus()
                _uiState.update { it.copy(batteryLevel = battery.first, isCharging = battery.second, internetStatus = internet) }

                if (!state.hasLocationFix) {
                    delay(PRESENCE_INTERVAL_MS)
                    continue
                }

                if (!profilePreferences.isShareLocationEnabled()) {
                    delay(PRESENCE_INTERVAL_MS)
                    continue
                }

                if (ensureWebSocketConnected()) {
                    val payload = WsUpdatePresencePayload(
                        name = currentUserName.ifBlank { "Me" },
                        latitude = state.currentLat,
                        longitude = state.currentLng,
                        rotation = state.currentRotation,
                        batteryLevel = battery.first,
                        isCharging = battery.second,
                        internetStatus = internet
                    )
                    val sent = wsManager.sendPresence(payload)
                    if (!sent && ensureWebSocketConnected()) {
                        wsManager.sendPresence(payload)
                    }
                }
                delay(PRESENCE_INTERVAL_MS)
            }
        }
    }

    fun stopSendingPresence() {
        presenceJob?.cancel()
        presenceJob = null
    }

    fun registerOrientationSensor() {
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun unregisterOrientationSensor() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientationAngles)
            val azimuth = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
            val normalized = (azimuth + 360f) % 360f
            _uiState.update { it.copy(currentRotation = normalized) }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    private fun loadFamilyChips() {
        viewModelScope.launch {
            try {
                val families = familyRepository.getMyFamilies()
                val chips = mutableListOf(FamilyChip(0, "All Families"))
                chips.addAll(families.map { FamilyChip(it.id, it.name) })

                val memberFamilyIds = mutableMapOf<Int, MutableSet<Int>>()
                families.forEach { family ->
                    family.members.forEach { member ->
                        val memberId = member.id ?: return@forEach
                        memberFamilyIds.getOrPut(memberId) { mutableSetOf() }.add(family.id)
                    }
                }

                _uiState.update {
                    it.copy(
                        familyChips = chips,
                        memberFamilyIds = memberFamilyIds.mapValues { (_, familyIds) -> familyIds.toSet() },
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load family chips", e)
            }
        }
    }

    private fun loadFavoriteLocations() {
        viewModelScope.launch {
            try {
                val favorites = favoriteLocationRepository.getAll().map { entity ->
                    FavoriteLocation(
                        id = entity.id,
                        criteria = entity.criteria,
                        name = entity.name,
                        description = entity.description,
                        latitude = entity.latitude,
                        longitude = entity.longitude,
                    )
                }
                _uiState.update { it.copy(favoriteLocations = favorites) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load favorite locations", e)
            }
        }
    }

    private fun observePresenceUpdates() {
        viewModelScope.launch {
            wsManager.presenceUpdates.collect { payload ->
                if (
                    payload.email.isNotBlank() &&
                    currentUserEmail.isNotBlank() &&
                    payload.email.equals(currentUserEmail, ignoreCase = true)
                ) {
                    return@collect
                }
                val marker = MemberMarker(
                    userId = payload.userId,
                    fullName = payload.fullName,
                    email = payload.email,
                    latitude = payload.latitude,
                    longitude = payload.longitude,
                    rotation = payload.rotation,
                    batteryLevel = payload.batteryLevel,
                    isCharging = payload.isCharging,
                    internetStatus = payload.internetStatus,
                    profileImageUrl = payload.profileImageUrl,
                    lastUpdatedMs = System.currentTimeMillis()
                )
                _uiState.update { state ->
                    val updated = state.memberMarkers.toMutableMap()
                    updated[payload.userId] = marker
                    state.copy(memberMarkers = updated)
                }
            }
        }
    }

    private suspend fun ensureWebSocketConnected(): Boolean {
        val resolvedToken = token ?: sessionManager.getTokenOnce()
        if (resolvedToken.isNullOrBlank()) {
            Log.w(TAG, "Skipping websocket connect: missing token")
            return false
        }

        token = resolvedToken
        wsManager.connect(resolvedToken)
        return true
    }

    private fun startStaleCleanup() {
        staleCleanupJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val now = System.currentTimeMillis()
                _uiState.update { state ->
                    val fresh = state.memberMarkers.filterValues {
                        (now - it.lastUpdatedMs) < STALE_THRESHOLD_MS
                    }
                    state.copy(memberMarkers = fresh)
                }
            }
        }
    }

    private fun readBatteryLevel(): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return Pair(pct, plugged != 0)
    }

    private fun readInternetStatus(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "mobile"
        return if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) "wifi" else "mobile"
    }

    override fun onCleared() {
        super.onCleared()
        presenceJob?.cancel()
        staleCleanupJob?.cancel()
        unregisterOrientationSensor()
        wsManager.disconnect()
    }
}
