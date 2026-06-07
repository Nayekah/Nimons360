package com.example.nayakaghanasubrata.feature.map.presentation

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.nayakaghanasubrata.core.battery.BatteryStatusMonitor
import com.example.nayakaghanasubrata.core.network.ConnectionType
import com.example.nayakaghanasubrata.core.network.NetworkMonitor
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.core.websocket.WebSocketManager
import com.example.nayakaghanasubrata.feature.family.data.FamilyRepository
import com.example.nayakaghanasubrata.feature.map.background.PresenceSyncCoordinator
import com.example.nayakaghanasubrata.feature.map.data.local.LocationHistoryRepository
import com.example.nayakaghanasubrata.feature.map.data.local.MarkedLocationEntity
import com.example.nayakaghanasubrata.feature.map.data.local.MarkedLocationRepository
import com.example.nayakaghanasubrata.feature.notification.data.NotificationRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MapViewModel"
private const val STALE_THRESHOLD_MS = 5000L

class MapViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {

    private val context: Context get() = getApplication()
    private val sessionManager = SessionManager(context)
    private val wsManager = WebSocketManager.getInstance()
    private val familyRepository = FamilyRepository(sessionManager)
    private val markedLocationRepository = MarkedLocationRepository(context)
    private val locationHistoryRepository = LocationHistoryRepository(context)
    private val batteryStatusMonitor = BatteryStatusMonitor(context)
    private val networkMonitor = NetworkMonitor(context)
    private val notificationRepository = NotificationRepository(sessionManager)

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private var staleCleanupJob: Job? = null
    private var sessionInitialized = false

    var currentUserName: String = "Me"
    var currentUserEmail: String = ""
    var currentUserProfileImageUrl: String? = null
    var currentUserProfileImageVersion: String? = null
    var token: String? = null

    var draftName: String = ""
    var draftDescription: String = ""
    var draftLat: Double? = null
    var draftLng: Double? = null
    val draftPhotoPaths = mutableListOf<String>()

    init {
        loadFamilyChips()
        observeMarkedLocations()
        observePresenceUpdates()
        startStaleCleanup()
        observeBatteryStatus()
        observeNetworkStatus()
    }

    fun onPermissionGranted() {
        _uiState.update { it.copy(locationPermissionGranted = true) }
        viewModelScope.launch {
            PresenceSyncCoordinator.sync(context)
        }
    }

    fun onLocationUpdated(lat: Double, lng: Double) {
        _uiState.update {
            it.copy(
                currentLat = lat,
                currentLng = lng,
                hasLocationFix = true,
            )
        }
        viewModelScope.launch {
            runCatching {
                locationHistoryRepository.recordLocation(
                    latitude = lat,
                    longitude = lng,
                    recordedAtMillis = System.currentTimeMillis(),
                )
            }.onFailure { Log.e(TAG, "Failed to record location history", it) }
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

    fun consumeErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun sendGreetingToSelectedMarker(message: String) {
        val state = _uiState.value
        val marker = state.selectedMarker
        val targetUserId = marker?.userId

        if (marker == null || marker.isCurrentUser || targetUserId == null) {
            _uiState.update { it.copy(errorMessage = "Member tujuan tidak valid untuk greeting.") }
            return
        }

        val familyIds = state.memberFamilyIds[targetUserId].orEmpty()
        val familyId = when {
            state.selectedFamilyId != 0 && familyIds.contains(state.selectedFamilyId) -> state.selectedFamilyId
            familyIds.isNotEmpty() -> familyIds.first()
            else -> 0
        }

        if (familyId == 0) {
            _uiState.update { it.copy(errorMessage = "Tidak ada family bersama untuk mengirim greeting.") }
            return
        }

        val sanitizedMessage = message.trim()
        if (sanitizedMessage.length !in 3..200) {
            _uiState.update { it.copy(errorMessage = "Greeting harus berisi 3 sampai 200 karakter.") }
            return
        }

        viewModelScope.launch {
            runCatching {
                notificationRepository.sendGreeting(
                    familyId = familyId,
                    targetUserId = targetUserId,
                    message = sanitizedMessage,
                )
            }.onSuccess { sent ->
                _uiState.update {
                    it.copy(errorMessage = if (sent) "Greeting berhasil dikirim." else "Greeting belum berhasil dikirim.")
                }
            }.onFailure { throwable ->
                Log.e(TAG, "Failed to send map greeting", throwable)
                _uiState.update { it.copy(errorMessage = "Gagal mengirim greeting sekarang.") }
            }
        }
    }

    fun addMarkedLocation(
        name: String,
        description: String,
        latitude: Double,
        longitude: Double,
        photoPaths: List<String>,
    ) {
        viewModelScope.launch {
            try {
                markedLocationRepository.insertLocation(
                    name = name,
                    description = description,
                    latitude = latitude,
                    longitude = longitude,
                    photoPaths = photoPaths,
                )
                clearMarkDraft()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to insert marked location", e)
            }
        }
    }

    fun updateMarkedLocation(
        id: Long,
        name: String,
        description: String,
        latitude: Double,
        longitude: Double,
        createdAt: Long,
        photoPaths: List<String>,
    ) {
        viewModelScope.launch {
            try {
                markedLocationRepository.updateLocation(
                    location = MarkedLocationEntity(
                        id = id,
                        name = name,
                        description = description,
                        latitude = latitude,
                        longitude = longitude,
                        createdAt = createdAt,
                    ),
                    photoPaths = photoPaths,
                )
                clearMarkDraft()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update marked location", e)
            }
        }
    }

    fun removeMarkedLocation(location: MarkedLocation) {
        viewModelScope.launch {
            try {
                markedLocationRepository.deleteLocation(
                    MarkedLocationEntity(
                        id = location.id,
                        name = location.name,
                        description = location.description,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        createdAt = location.createdAt,
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete marked location", e)
            }
        }
    }

    suspend fun getPhotosForLocation(locationId: Long): List<LocationPhoto> {
        return markedLocationRepository.getPhotosForLocation(locationId).map { photo ->
            LocationPhoto(
                id = photo.id,
                locationId = photo.locationId,
                filePath = photo.filePath,
            )
        }
    }

    fun clearMarkDraft() {
        draftName = ""
        draftDescription = ""
        draftLat = null
        draftLng = null
        draftPhotoPaths.clear()
    }

    fun initSession() {
        if (sessionInitialized) return
        sessionInitialized = true

        viewModelScope.launch {
            currentUserName = sessionManager.getUserName() ?: "Me"
            currentUserEmail = sessionManager.getUserEmail() ?: ""
            currentUserProfileImageUrl = sessionManager.getUserProfileImageUrl()
            currentUserProfileImageVersion = sessionManager.getUserProfileImageVersion()
            token = sessionManager.getTokenOnce()
            ensureWebSocketConnected()
        }
    }

    fun startSendingPresence() {
        viewModelScope.launch {
            ensureWebSocketConnected()
            PresenceSyncCoordinator.sync(context)
        }
    }

    fun stopSendingPresence() {
        // Background presence is owned by PresenceSyncService and user preference.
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

    private fun observeMarkedLocations() {
        viewModelScope.launch {
            markedLocationRepository.getAllLocations()
                .map { locations ->
                    locations.map { entity ->
                        MarkedLocation(
                            id = entity.id,
                            name = entity.name,
                            description = entity.description,
                            latitude = entity.latitude,
                            longitude = entity.longitude,
                            createdAt = entity.createdAt,
                        )
                    }
                }
                .collectLatest { locations ->
                    _uiState.update { it.copy(markedLocations = locations) }
                }
        }
    }

    private fun observePresenceUpdates() {
        viewModelScope.launch {
            wsManager.presenceUpdates.collectLatest { payload ->
                if (
                    payload.email.isNotBlank() &&
                    currentUserEmail.isNotBlank() &&
                    payload.email.equals(currentUserEmail, ignoreCase = true)
                ) {
                    return@collectLatest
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
                    profileImageVersion = payload.metadata?.get("profileImageVersion")?.toString(),
                    lastUpdatedMs = System.currentTimeMillis(),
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

    private fun observeBatteryStatus() {
        viewModelScope.launch {
            batteryStatusMonitor.observe().collectLatest { status ->
                _uiState.update {
                    it.copy(
                        batteryLevel = status.levelPercent,
                        isCharging = status.isCharging,
                    )
                }
            }
        }
    }

    private fun observeNetworkStatus() {
        viewModelScope.launch {
            networkMonitor.status.collectLatest { status ->
                _uiState.update {
                    it.copy(
                        internetStatus = if (status.type == ConnectionType.WIFI) "wifi" else "mobile",
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        staleCleanupJob?.cancel()
        unregisterOrientationSensor()
    }
}
