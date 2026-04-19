package com.example.nayakaghanasubrata.feature.family.presentation

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.core.content.ContextCompat
import com.example.nayakaghanasubrata.BuildConfig
import io.livekit.android.renderer.SurfaceViewRenderer
import io.livekit.android.room.track.VideoTrack
import com.example.nayakaghanasubrata.core.network.ConnectionType
import com.example.nayakaghanasubrata.core.network.DiscoverFamilyDto
import com.example.nayakaghanasubrata.core.network.DiscoverFamilyMemberDto
import com.example.nayakaghanasubrata.core.network.FamilyDetailDto
import com.example.nayakaghanasubrata.core.network.FamilyMemberDto
import com.example.nayakaghanasubrata.core.network.FamilySummaryDto
import com.example.nayakaghanasubrata.core.network.MyFamilyDto
import com.example.nayakaghanasubrata.core.network.NetworkMonitor
import com.example.nayakaghanasubrata.core.network.NetworkStatus
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.feature.family.data.FamilyRepository
import com.example.nayakaghanasubrata.feature.family.data.local.PinnedFamilyRepository
import com.example.nayakaghanasubrata.feature.livestream.data.BackendLivestreamRepository
import com.example.nayakaghanasubrata.feature.livestream.data.LivestreamRole
import com.example.nayakaghanasubrata.feature.livestream.data.LivestreamRepository
import com.example.nayakaghanasubrata.feature.livestream.data.LiveStreamSession
import com.example.nayakaghanasubrata.feature.livestream.rtc.LiveKitSessionManager
import com.example.nayakaghanasubrata.feature.livestream.rtc.LivestreamConnectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FamilyUiState(
    val loading: Boolean = false,
    val homeRefreshing: Boolean = false,
    val familiesRefreshing: Boolean = false,
    val createFamilyName: String = "",
    val selectedFamilyIconId: Int = FamilyIconCatalog.default.id,
    val createFamilyDialogVisible: Boolean = false,
    val currentFamilyDetail: FamilyDetailDto? = null,
    val joinDialogVisible: Boolean = false,
    val leaveDialogVisible: Boolean = false,
    val joinFamilyCodeInput: String = "",
    val familiesFilter: FamiliesFilter = FamiliesFilter.ALL,
    val familySearchQuery: String = "",
    val appliedFamilySearchQuery: String = "",
    val homeMyFamilies: List<HomeMyFamilyUiState> = emptyList(),
    val discoverFamilies: List<HomeDiscoverFamilyUiState> = emptyList(),
    val allFamilies: List<FamilyListItemUiState> = emptyList(),
    val myFamilies: List<FamilyListItemUiState> = emptyList(),
    val visibleAllFamilies: List<FamilyListItemUiState> = emptyList(),
    val visibleMyFamilies: List<FamilyListItemUiState> = emptyList(),
    val pinnedFamilyIds: Set<Int> = emptySet(),
    val homeLoadedOnce: Boolean = false,
    val familiesLoadedOnce: Boolean = false,
    val feedbackMessage: String? = null,
    val shouldNavigateToFamilyDetail: Boolean = false,
    val livestreamPanelVisible: Boolean = false,
    val livestreamFamilyId: Int? = null,
    val livePickerFamilyName: String? = null,
    val livePickerHosts: List<LiveHostUiState> = emptyList(),
    val livestreamSelectedHostId: String? = null,
    val livestreamCameraPermissionGranted: Boolean = false,
    val livestreamMicrophonePermissionGranted: Boolean = false,
    val livestreamAccessLoading: Boolean = false,
    val livestreamAccessReady: Boolean = false,
    val livestreamAccessError: String? = null,
    val livestreamAccessRoomName: String? = null,
    val livestreamAccessParticipant: String? = null,
    val livestreamRtcState: LivestreamConnectionState = LivestreamConnectionState.IDLE,
    val livestreamRtcMessage: String? = null,
    val livestreamRemoteVideoTrack: VideoTrack? = null,
    val livestreamWatchPanelVisible: Boolean = false,
    val livestreamWatchHostUserId: String? = null,
    val livestreamWatchHostDisplayName: String? = null,
    val networkStatus: NetworkStatus = NetworkStatus(isConnected = false, type = ConnectionType.NONE),
)

class FamilyViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application.applicationContext)
    private val familyRepository = FamilyRepository(sessionManager)
    private val pinnedFamilyRepository = PinnedFamilyRepository(application.applicationContext)
    private val networkMonitor = NetworkMonitor(application.applicationContext)
    private val livestreamRepository: LivestreamRepository = BackendLivestreamRepository(
        sessionManager = sessionManager,
        livestreamBaseUrl = BuildConfig.LIVESTREAM_BACKEND_URL,
    )
    private val liveKitSessionManager = LiveKitSessionManager.getInstance(application.applicationContext)

    private val _uiState = MutableStateFlow(FamilyUiState())
    val uiState: StateFlow<FamilyUiState> = _uiState.asStateFlow()

    private var searchDebounceJob: Job? = null
    private var lastHomeRefreshAtMillis: Long = 0L
    private var lastFamiliesRefreshAtMillis: Long = 0L
    private var currentUserId: String = "guest-user"
    private var currentUserDisplayName: String = "Me"

    init {
        observeSession()
        observeNetwork()
        observeLivestreams()
        observeLivestreamRtcState()
        observeRemoteVideoTrack()
        loadPinnedFamilies()
        loadCurrentUserIdentity()
    }

    fun openLivePicker(familyId: Int) {
        val family = uiState.value.visibleAllFamilies.firstOrNull { it.id == familyId }
            ?: uiState.value.visibleMyFamilies.firstOrNull { it.id == familyId }

        if (family == null) {
            setFeedback("Family not found.")
            return
        }

        val livestreamPermissionsGranted = hasLivestreamPermissions()

        _uiState.update {
            it.copy(
                livestreamPanelVisible = true,
                livestreamWatchPanelVisible = false,
                livestreamFamilyId = family.id,
                livePickerFamilyName = family.name,
                livePickerHosts = emptyList(),
                livestreamSelectedHostId = currentUserId,
                livestreamCameraPermissionGranted = livestreamPermissionsGranted,
                livestreamMicrophonePermissionGranted = livestreamPermissionsGranted,
                livestreamAccessLoading = false,
                livestreamAccessReady = false,
                livestreamAccessError = null,
                livestreamAccessRoomName = null,
                livestreamAccessParticipant = null,
            )
        }
    }

    fun openWatchLivestream(
        familyId: Int,
        hostUserId: String,
        hostDisplayName: String,
    ) {
        if (hostUserId == currentUserId) {
            setFeedback("Kamu tidak bisa watch livestream diri sendiri.")
            return
        }

        _uiState.update {
            it.copy(
                livestreamPanelVisible = false,
                livestreamWatchPanelVisible = true,
                livestreamFamilyId = familyId,
                livestreamWatchHostUserId = hostUserId,
                livestreamWatchHostDisplayName = hostDisplayName,
                livestreamAccessLoading = false,
                livestreamAccessReady = false,
                livestreamAccessError = null,
                livestreamAccessRoomName = null,
                livestreamAccessParticipant = null,
            )
        }

        requestLivestreamAccess(
            familyId = familyId,
            role = LivestreamRole.VIEWER,
            hostUserId = hostUserId,
        )
    }

    fun dismissWatchLivestream() {
        liveKitSessionManager.disconnect()
        _uiState.update {
            it.copy(
                livestreamWatchPanelVisible = false,
                livestreamWatchHostUserId = null,
                livestreamWatchHostDisplayName = null,
                livestreamAccessLoading = false,
                livestreamAccessReady = false,
                livestreamAccessError = null,
                livestreamAccessRoomName = null,
                livestreamAccessParticipant = null,
            )
        }
    }

    fun retryWatchLivestream() {
        val state = uiState.value
        val familyId = state.livestreamFamilyId ?: return
        val hostUserId = state.livestreamWatchHostUserId ?: return
        requestLivestreamAccess(
            familyId = familyId,
            role = LivestreamRole.VIEWER,
            hostUserId = hostUserId,
        )
    }

    fun dismissLivePicker() {
        _uiState.update {
            it.copy(
                livestreamPanelVisible = false,
                livestreamFamilyId = null,
                livePickerFamilyName = null,
                livePickerHosts = emptyList(),
                livestreamSelectedHostId = null,
                livestreamAccessLoading = false,
                livestreamAccessReady = false,
                livestreamAccessError = null,
                livestreamAccessRoomName = null,
                livestreamAccessParticipant = null,
                livestreamRtcState = LivestreamConnectionState.IDLE,
                livestreamRtcMessage = null,
            )
        }
    }

    fun watchLiveHost(hostUserId: String) {
        val host = uiState.value.livePickerHosts.firstOrNull { it.userId == hostUserId }
        if (host == null) {
            setFeedback("Livestream host tidak ditemukan.")
            return
        }

        _uiState.update {
            it.copy(
                livestreamPanelVisible = true,
                livestreamSelectedHostId = hostUserId,
                livePickerFamilyName = it.livePickerFamilyName ?: host.displayName,
            )
        }

        val familyId = uiState.value.livestreamFamilyId ?: return
        requestLivestreamAccess(
            familyId = familyId,
            role = LivestreamRole.VIEWER,
            hostUserId = hostUserId,
        )
    }

    fun toggleMyLivestream(familyId: Int) {
        val family = uiState.value.myFamilies.firstOrNull { it.id == familyId }
        if (family == null) {
            setFeedback("Kamu harus join family dulu untuk livestream.")
            return
        }

        val permissionsGranted =
            (uiState.value.livestreamCameraPermissionGranted && uiState.value.livestreamMicrophonePermissionGranted) ||
            hasLivestreamPermissions()

        if (!family.isCurrentUserLive && !permissionsGranted) {
            setFeedback("Grant camera and microphone permissions first.")
            return
        }

        if (family.isCurrentUserLive) {
            liveKitSessionManager.disconnect()
            livestreamRepository.stopStream(
                familyId = familyId,
                hostUserId = currentUserId,
            )
            _uiState.update {
                it.copy(
                    livestreamSelectedHostId = it.livePickerHosts.firstOrNull()?.userId,
                    livestreamPanelVisible = true,
                    livestreamFamilyId = familyId,
                    livePickerFamilyName = family.name,
                    livePickerHosts = it.livePickerHosts,
                    livestreamAccessLoading = false,
                    livestreamAccessReady = false,
                    livestreamAccessError = null,
                    livestreamAccessRoomName = null,
                    livestreamAccessParticipant = null,
                    livestreamRtcState = LivestreamConnectionState.IDLE,
                    livestreamRtcMessage = null,
                )
            }
            setFeedback("Livestream kamu dihentikan.")
        } else {
            livestreamRepository.startStream(
                familyId = familyId,
                hostUserId = currentUserId,
                hostDisplayName = currentUserDisplayName,
            )
            _uiState.update {
                it.copy(
                    livestreamPanelVisible = true,
                    livestreamFamilyId = familyId,
                    livePickerFamilyName = family.name,
                    livestreamSelectedHostId = currentUserId,
                    livestreamCameraPermissionGranted = hasLivestreamPermissions(),
                    livestreamMicrophonePermissionGranted = hasLivestreamPermissions(),
                )
            }
            setFeedback("Kamu sekarang live di ${family.name}.")
            requestLivestreamAccess(
                familyId = familyId,
                role = LivestreamRole.HOST,
                hostUserId = currentUserId,
            )
        }
    }

    fun grantLivestreamCameraPermission() {
        _uiState.update { it.copy(livestreamCameraPermissionGranted = true) }
    }

    fun grantLivestreamMicrophonePermission() {
        _uiState.update { it.copy(livestreamMicrophonePermissionGranted = true) }
    }

    private fun hasLivestreamPermissions(): Boolean {
        val context = getApplication<Application>().applicationContext
        return ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    fun selectLivestreamHost(hostUserId: String) {
        _uiState.update { state ->
            if (state.livePickerHosts.any { it.userId == hostUserId }) {
                state.copy(livestreamSelectedHostId = hostUserId, livestreamPanelVisible = true)
            } else {
                state
            }
        }

        val familyId = uiState.value.livestreamFamilyId ?: return
        requestLivestreamAccess(
            familyId = familyId,
            role = LivestreamRole.VIEWER,
            hostUserId = hostUserId,
        )
    }

    fun retryLivestreamAccess() {
        val state = uiState.value
        val familyId = state.livestreamFamilyId ?: return
        val selectedHostId = state.livestreamSelectedHostId
        val currentFamily = state.visibleMyFamilies.firstOrNull { it.id == familyId }
            ?: state.myFamilies.firstOrNull { it.id == familyId }

        val role = if (currentFamily?.isCurrentUserLive == true || selectedHostId == currentUserId) {
            LivestreamRole.HOST
        } else {
            LivestreamRole.VIEWER
        }

        requestLivestreamAccess(
            familyId = familyId,
            role = role,
            hostUserId = selectedHostId,
        )
    }

    fun attachLivestreamRenderer(renderer: SurfaceViewRenderer, videoTrack: VideoTrack) {
        liveKitSessionManager.attachRemoteRenderer(renderer, videoTrack)
    }

    fun detachLivestreamRenderer(renderer: SurfaceViewRenderer, videoTrack: VideoTrack) {
        liveKitSessionManager.detachRemoteRenderer(renderer, videoTrack)
    }

    private fun requestLivestreamAccess(
        familyId: Int,
        role: LivestreamRole,
        hostUserId: String?,
    ) {
        val preferredParticipantName = if (role == LivestreamRole.VIEWER) {
            uiState.value.livestreamWatchHostDisplayName
        } else {
            null
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    livestreamAccessLoading = true,
                    livestreamAccessReady = false,
                    livestreamAccessError = null,
                    livestreamAccessRoomName = null,
                    livestreamAccessParticipant = null,
                )
            }

            val access = livestreamRepository.requestLivestreamAccess(
                familyId = familyId,
                role = role,
                hostUserId = hostUserId,
            )

            if (access == null || access.token.isBlank() || access.rtcUrl.isBlank()) {
                val backendError = livestreamRepository.lastAccessError.value
                val friendlyError = if (backendError?.contains("(401)") == true) {
                    "401 invalid/expired token. Login ulang dulu. Kalau masih 401, backend livestream belum pakai JWT secret/issuer yang sama dengan backend login."
                } else {
                    backendError
                }
                _uiState.update {
                    it.copy(
                        livestreamAccessLoading = false,
                        livestreamAccessReady = false,
                        livestreamAccessError = friendlyError
                            ?: "Media token belum tersedia. Coba lagi setelah backend livestream siap.",
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    livestreamAccessLoading = false,
                    livestreamAccessReady = true,
                    livestreamAccessError = null,
                    livestreamAccessRoomName = access.roomName,
                    livestreamAccessParticipant = access.participantName,
                )
            }

            liveKitSessionManager.connect(
                rtcUrl = access.rtcUrl,
                token = access.token,
                asHost = role == LivestreamRole.HOST,
                preferredParticipantName = preferredParticipantName ?: access.participantName,
            )
        }
    }

    private fun observeLivestreamRtcState() {
        viewModelScope.launch {
            liveKitSessionManager.connectionState.collectLatest { rtcState ->
                _uiState.update {
                    it.copy(
                        livestreamRtcState = rtcState.state,
                        livestreamRtcMessage = rtcState.message,
                    )
                }
            }
        }
    }

    private fun observeRemoteVideoTrack() {
        viewModelScope.launch {
            liveKitSessionManager.remoteVideoTrack.collectLatest { track ->
                _uiState.update { it.copy(livestreamRemoteVideoTrack = track) }
            }
        }
    }

    fun onCreateFamilyNameChanged(value: String) {
        _uiState.update { it.copy(createFamilyName = value) }
    }

    fun onCreateFamilyIconSelected(iconId: Int) {
        _uiState.update { it.copy(selectedFamilyIconId = iconId) }
    }

    fun requestCreateFamily() {
        val name = uiState.value.createFamilyName.trim()

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (name.isBlank()) {
            setFeedback("Please give your family a name.")
            return
        }

        _uiState.update { it.copy(createFamilyDialogVisible = true) }
    }

    fun dismissCreateFamilyDialog() {
        _uiState.update { it.copy(createFamilyDialogVisible = false) }
    }

    fun onFamiliesFilterSelected(filter: FamiliesFilter) {
        _uiState.update { it.copy(familiesFilter = filter) }
    }

    fun onFamilySearchQueryChanged(value: String) {
        _uiState.update { it.copy(familySearchQuery = value) }

        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            delay(300)
            _uiState.update { state ->
                state.withVisibleFamilies(appliedFamilySearchQuery = value)
            }
        }
    }

    fun toggleFamilyPin(familyId: Int) {
        val previousPinnedIds = uiState.value.pinnedFamilyIds
        val updatedPinnedIds = if (familyId in previousPinnedIds) {
            previousPinnedIds - familyId
        } else {
            previousPinnedIds + familyId
        }

        _uiState.update { state ->
            state.withVisibleFamilies(pinnedFamilyIds = updatedPinnedIds)
        }

        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                pinnedFamilyRepository.setPinned(familyId = familyId, pinned = familyId in updatedPinnedIds)
            }.onFailure {
                _uiState.update { state ->
                    state.withVisibleFamilies(pinnedFamilyIds = previousPinnedIds).copy(
                        feedbackMessage = "Couldn't update that pin right now.",
                    )
                }
            }
        }
    }

    fun openJoinDialog() {
        if (uiState.value.currentFamilyDetail?.isMember != false) {
            return
        }
        _uiState.update {
            it.copy(
                joinDialogVisible = true,
                leaveDialogVisible = false,
                joinFamilyCodeInput = "",
            )
        }
    }

    fun dismissJoinDialog() {
        _uiState.update {
            it.copy(
                joinDialogVisible = false,
                joinFamilyCodeInput = "",
            )
        }
    }

    fun openLeaveDialog() {
        if (uiState.value.currentFamilyDetail?.isMember != true) {
            return
        }
        _uiState.update {
            it.copy(
                leaveDialogVisible = true,
                joinDialogVisible = false,
            )
        }
    }

    fun dismissLeaveDialog() {
        _uiState.update { it.copy(leaveDialogVisible = false) }
    }

    fun onJoinFamilyCodeChanged(value: String) {
        val sanitized = value.uppercase().filter { it.isLetterOrDigit() }.take(6)
        _uiState.update { it.copy(joinFamilyCodeInput = sanitized) }
    }

    fun confirmCreateFamily() {
        val name = uiState.value.createFamilyName.trim()
        val selectedIcon = FamilyIconCatalog.fromId(uiState.value.selectedFamilyIconId)

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (name.isBlank()) {
            setFeedback("Please give your family a name.")
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    loading = true,
                    createFamilyDialogVisible = false,
                    feedbackMessage = null,
                )
            }
            runCatching {
                familyRepository.createFamily(name = name, iconUrl = selectedIcon.iconUrl)
            }.onSuccess { family ->
                lastHomeRefreshAtMillis = System.currentTimeMillis()
                _uiState.update { state ->
                    state.copy(
                        loading = false,
                        createFamilyName = "",
                        selectedFamilyIconId = FamilyIconCatalog.default.id,
                        createFamilyDialogVisible = false,
                        currentFamilyDetail = family,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        joinFamilyCodeInput = "",
                        shouldNavigateToFamilyDetail = true,
                        feedbackMessage = "Family created. You're in.",
                        homeLoadedOnce = true,
                    ).withVisibleFamilies(
                        allFamilies = mergeFamilyIntoList(family.toAllFamilyUiState(), state.allFamilies),
                        myFamilies = mergeFamilyIntoList(family.toMyFamilyUiState(), state.myFamilies),
                    ).copy(
                        homeMyFamilies = mergeHomeMyFamilyIntoList(family.toHomeMyFamilyUiState(), state.homeMyFamilies),
                        discoverFamilies = state.discoverFamilies.filterNot { it.id == family.id },
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun joinCurrentFamily() {
        val family = uiState.value.currentFamilyDetail
        val code = uiState.value.joinFamilyCodeInput.trim()

        if (family == null) {
            setFeedback("Couldn't load this family right now.")
            return
        }

        if (family.isMember) {
            dismissJoinDialog()
            return
        }

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (code.length != 6) {
            setFeedback("Please enter the 6-character family code.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                val joined = familyRepository.joinFamily(
                    familyId = family.id,
                    familyCode = code,
                )
                if (!joined) {
                    error("Join family failed")
                }
                familyRepository.getFamilyDetail(family.id)
            }.onSuccess { refreshedFamily ->
                lastHomeRefreshAtMillis = System.currentTimeMillis()
                _uiState.update { state ->
                    state.copy(
                        loading = false,
                        currentFamilyDetail = refreshedFamily,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        joinFamilyCodeInput = "",
                        feedbackMessage = "You're now part of this family.",
                        homeLoadedOnce = true,
                    ).withVisibleFamilies(
                        allFamilies = mergeFamilyIntoList(refreshedFamily.toAllFamilyUiState(), state.allFamilies),
                        myFamilies = mergeFamilyIntoList(refreshedFamily.toMyFamilyUiState(), state.myFamilies),
                    ).copy(
                        homeMyFamilies = mergeHomeMyFamilyIntoList(
                            refreshedFamily.toHomeMyFamilyUiState(),
                            state.homeMyFamilies,
                        ),
                        discoverFamilies = state.discoverFamilies.filterNot { it.id == refreshedFamily.id },
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun leaveCurrentFamily() {
        val family = uiState.value.currentFamilyDetail

        if (family == null) {
            setFeedback("Couldn't load this family right now.")
            return
        }

        if (!family.isMember) {
            dismissLeaveDialog()
            return
        }

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    loading = true,
                    leaveDialogVisible = false,
                    feedbackMessage = null,
                )
            }
            runCatching {
                val left = familyRepository.leaveFamily(family.id)
                if (!left) {
                    error("Leave family failed")
                }
                familyRepository.getFamilyDetail(family.id)
            }.onSuccess { refreshedFamily ->
                lastHomeRefreshAtMillis = System.currentTimeMillis()
                _uiState.update { state ->
                    state.copy(
                        loading = false,
                        currentFamilyDetail = refreshedFamily,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        joinFamilyCodeInput = "",
                        feedbackMessage = "You left the family.",
                        homeLoadedOnce = true,
                    ).withVisibleFamilies(
                        allFamilies = mergeFamilyIntoList(refreshedFamily.toAllFamilyUiState(), state.allFamilies),
                        myFamilies = removeFamilyFromList(family.id, state.myFamilies),
                    ).copy(
                        homeMyFamilies = removeHomeMyFamilyFromList(family.id, state.homeMyFamilies),
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun ensureFamiliesLoaded() {
        val state = uiState.value
        val hasCachedFamilies = state.allFamilies.isNotEmpty() || state.myFamilies.isNotEmpty()
        val cacheStillFresh = System.currentTimeMillis() - lastFamiliesRefreshAtMillis < 60_000L

        if (hasCachedFamilies && cacheStillFresh) {
            return
        }

        refreshFamilies(showLoading = !hasCachedFamilies)
    }

    fun ensureHomeLoaded() {
        val state = uiState.value
        val hasCachedHomeData = state.homeMyFamilies.isNotEmpty() || state.discoverFamilies.isNotEmpty()
        val cacheStillFresh = System.currentTimeMillis() - lastHomeRefreshAtMillis < 60_000L

        if (hasCachedHomeData && cacheStillFresh) {
            return
        }

        refreshHome(showLoading = !hasCachedHomeData)
    }

    fun refreshHome(showLoading: Boolean = true) {
        if (uiState.value.loading || uiState.value.homeRefreshing) {
            return
        }

        if (!isOnline()) {
            if (uiState.value.homeMyFamilies.isEmpty() && uiState.value.discoverFamilies.isEmpty()) {
                setFeedback("No internet connection. Please reconnect and try again.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                if (showLoading) {
                    it.copy(loading = true, homeRefreshing = false, feedbackMessage = null)
                } else {
                    it.copy(homeRefreshing = true, feedbackMessage = null)
                }
            }
            runCatching {
                val myFamilies = familyRepository.getMyFamilies()
                val discoverFamilies = familyRepository.getDiscoverFamilies()
                myFamilies to discoverFamilies
            }.onSuccess { (myFamilies, discoverFamilies) ->
                livestreamRepository.ensureSeedData(myFamilies.map { it.id })
                lastHomeRefreshAtMillis = System.currentTimeMillis()
                _uiState.update { state ->
                    state.copy(
                        loading = false,
                        homeRefreshing = false,
                        homeLoadedOnce = true,
                        homeMyFamilies = myFamilies.map { it.toHomeMyFamilyUiState() },
                        discoverFamilies = discoverFamilies.map { it.toHomeDiscoverFamilyUiState() },
                    ).withVisibleFamilies(
                        myFamilies = myFamilies.map { it.toMyFamilyUiState() },
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun refreshFamilies(showLoading: Boolean = true) {
        if (uiState.value.loading || uiState.value.familiesRefreshing) {
            return
        }

        if (!isOnline()) {
            if (uiState.value.allFamilies.isEmpty() && uiState.value.myFamilies.isEmpty()) {
                setFeedback("No internet connection. Please reconnect and try again.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                if (showLoading) {
                    it.copy(loading = true, familiesRefreshing = false, feedbackMessage = null)
                } else {
                    it.copy(familiesRefreshing = true, feedbackMessage = null)
                }
            }
            runCatching {
                val allFamilies = familyRepository.getAllFamilies()
                val myFamilies = familyRepository.getMyFamilies()
                allFamilies to myFamilies
            }.onSuccess { (allFamilies, myFamilies) ->
                livestreamRepository.ensureSeedData((allFamilies.map { it.id } + myFamilies.map { it.id }))
                lastFamiliesRefreshAtMillis = System.currentTimeMillis()
                _uiState.update { state ->
                    state.copy(
                        loading = false,
                        familiesRefreshing = false,
                        homeMyFamilies = myFamilies.map { it.toHomeMyFamilyUiState() },
                        homeLoadedOnce = state.homeLoadedOnce || myFamilies.isNotEmpty() || state.discoverFamilies.isNotEmpty(),
                        familiesLoadedOnce = true,
                    ).withVisibleFamilies(
                        allFamilies = allFamilies.map { it.toAllFamilyUiState() },
                        myFamilies = myFamilies.map { it.toMyFamilyUiState() },
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun openFamilyDetail(familyId: Int) {
        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                familyRepository.getFamilyDetail(familyId)
            }.onSuccess { family ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        currentFamilyDetail = family,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        joinFamilyCodeInput = "",
                        shouldNavigateToFamilyDetail = true,
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun consumeFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun consumeFamilyDetailNavigation() {
        _uiState.update { it.copy(shouldNavigateToFamilyDetail = false) }
    }

    private fun loadPinnedFamilies() {
        viewModelScope.launch {
            runCatching {
                pinnedFamilyRepository.getPinnedFamilyIds()
            }.onSuccess { pinnedIds ->
                _uiState.update { state ->
                    state.withVisibleFamilies(pinnedFamilyIds = pinnedIds)
                }
            }
        }
    }

    private fun observeSession() {
        viewModelScope.launch {
            sessionManager.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    val currentState = _uiState.value
                    _uiState.value = FamilyUiState(
                        networkStatus = currentState.networkStatus,
                        pinnedFamilyIds = currentState.pinnedFamilyIds,
                        homeLoadedOnce = currentState.homeLoadedOnce,
                        familiesLoadedOnce = currentState.familiesLoadedOnce,
                    ).withVisibleFamilies(pinnedFamilyIds = currentState.pinnedFamilyIds)
                }
            }
        }
    }

    private fun observeNetwork() {
        viewModelScope.launch {
            networkMonitor.status.collectLatest { status ->
                _uiState.update { it.copy(networkStatus = status) }
            }
        }
    }

    private fun observeLivestreams() {
        viewModelScope.launch {
            livestreamRepository.activeStreamsByFamily.collectLatest { streamsByFamily ->
                _uiState.update { state ->
                    state.withVisibleFamilies(
                        allFamilies = state.allFamilies.enrichWithLiveData(
                            streamsByFamily = streamsByFamily,
                            currentUserId = currentUserId,
                        ),
                        myFamilies = state.myFamilies.enrichWithLiveData(
                            streamsByFamily = streamsByFamily,
                            currentUserId = currentUserId,
                        ),
                    )
                }
            }
        }
    }

    private fun loadCurrentUserIdentity() {
        viewModelScope.launch {
            val userId = sessionManager.getUserId().orEmpty()
            val email = sessionManager.getUserEmail().orEmpty()
            val name = sessionManager.getUserName().orEmpty()

            currentUserId = userId.ifBlank {
                email.ifBlank { "guest-${System.currentTimeMillis()}" }
            }
            currentUserDisplayName = name.ifBlank { "Me" }

            _uiState.update { state ->
                state.withVisibleFamilies(
                    allFamilies = state.allFamilies.map { family ->
                        family.copy(
                            liveHosts = family.liveHosts.map { host ->
                                host.copy(isCurrentUser = host.userId == currentUserId)
                            },
                            isCurrentUserLive = family.liveHosts.any { it.userId == currentUserId },
                        )
                    },
                    myFamilies = state.myFamilies.map { family ->
                        family.copy(
                            liveHosts = family.liveHosts.map { host ->
                                host.copy(isCurrentUser = host.userId == currentUserId)
                            },
                            isCurrentUserLive = family.liveHosts.any { it.userId == currentUserId },
                        )
                    },
                )
            }
        }
    }

    private fun handleFailure(throwable: Throwable) {
        when (throwable) {
            is SessionExpiredException -> {
                _uiState.update {
                    it.copy(
                        loading = false,
                        homeRefreshing = false,
                        familiesRefreshing = false,
                        createFamilyDialogVisible = false,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        feedbackMessage = "Session expired. Please login again.",
                    )
                }
            }

            else -> {
                _uiState.update {
                    it.copy(
                        loading = false,
                        homeRefreshing = false,
                        familiesRefreshing = false,
                        feedbackMessage = throwable.message ?: "Request failed",
                    )
                }
            }
        }
    }

    private fun setFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    private fun isOnline(): Boolean = uiState.value.networkStatus.isConnected

    private fun mergeFamilyIntoList(
        newFamily: FamilyListItemUiState,
        currentFamilies: List<FamilyListItemUiState>,
    ): List<FamilyListItemUiState> {
        return listOf(newFamily.copy(isPinned = false)) + currentFamilies.filterNot { it.id == newFamily.id }
    }

    private fun removeFamilyFromList(
        familyId: Int,
        currentFamilies: List<FamilyListItemUiState>,
    ): List<FamilyListItemUiState> {
        return currentFamilies.filterNot { it.id == familyId }
    }

    private fun mergeHomeMyFamilyIntoList(
        newFamily: HomeMyFamilyUiState,
        currentFamilies: List<HomeMyFamilyUiState>,
    ): List<HomeMyFamilyUiState> {
        return listOf(newFamily) + currentFamilies.filterNot { it.id == newFamily.id }
    }

    private fun removeHomeMyFamilyFromList(
        familyId: Int,
        currentFamilies: List<HomeMyFamilyUiState>,
    ): List<HomeMyFamilyUiState> {
        return currentFamilies.filterNot { it.id == familyId }
    }

    private fun FamilyUiState.withVisibleFamilies(
        allFamilies: List<FamilyListItemUiState> = this.allFamilies,
        myFamilies: List<FamilyListItemUiState> = this.myFamilies,
        pinnedFamilyIds: Set<Int> = this.pinnedFamilyIds,
        appliedFamilySearchQuery: String = this.appliedFamilySearchQuery,
    ): FamilyUiState {
        return copy(
            allFamilies = allFamilies,
            myFamilies = myFamilies,
            visibleAllFamilies = allFamilies.prepareForDisplay(pinnedFamilyIds, appliedFamilySearchQuery),
            visibleMyFamilies = myFamilies.prepareForDisplay(pinnedFamilyIds, appliedFamilySearchQuery),
            pinnedFamilyIds = pinnedFamilyIds,
            appliedFamilySearchQuery = appliedFamilySearchQuery,
        )
    }

    private fun List<FamilyListItemUiState>.prepareForDisplay(
        pinnedFamilyIds: Set<Int>,
        query: String,
    ): List<FamilyListItemUiState> {
        val trimmedQuery = query.trim()
        val prepared = map { family -> family.copy(isPinned = family.id in pinnedFamilyIds) }
            .filter { family ->
                trimmedQuery.isBlank() || family.name.contains(trimmedQuery, ignoreCase = true)
            }

        val (pinned, unpinned) = prepared.partition { it.isPinned }
        return pinned + unpinned
    }

    private fun FamilySummaryDto.toAllFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = "Open for new members",
            isMember = false,
        )
    }

    private fun MyFamilyDto.toMyFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = members.toMembersSubtitle(),
            isMember = true,
        )
    }

    private fun MyFamilyDto.toHomeMyFamilyUiState(): HomeMyFamilyUiState {
        return HomeMyFamilyUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            memberCountLabel = members.toMemberCountLabel(),
            memberInitials = members.toMemberInitials(),
        )
    }

    private fun FamilyDetailDto.toMyFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = members.toMembersSubtitle(),
            isMember = true,
        )
    }

    private fun FamilyDetailDto.toAllFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = if (members.isEmpty()) "Open for new members" else members.toMembersSubtitle(),
            isMember = isMember,
        )
    }

    private fun List<FamilyListItemUiState>.enrichWithLiveData(
        streamsByFamily: Map<Int, List<LiveStreamSession>>,
        currentUserId: String,
    ): List<FamilyListItemUiState> {
        return map { family ->
            val sessions = streamsByFamily[family.id].orEmpty()
            val selfIsLive = sessions.any { it.hostUserId == currentUserId }
            val hosts = sessions
                .sortedByDescending { it.startedAtMs }
                .distinctBy { it.hostUserId }
                .filterNot { it.hostUserId == currentUserId }
                .map { session ->
                    LiveHostUiState(
                        userId = session.hostUserId,
                        displayName = session.hostDisplayName,
                        startedAtMs = session.startedAtMs,
                        isCurrentUser = session.hostUserId == currentUserId,
                    )
                }

            family.copy(
                liveCount = hosts.size,
                liveHosts = hosts,
                isCurrentUserLive = selfIsLive,
            )
        }
    }

    private fun FamilyDetailDto.toHomeMyFamilyUiState(): HomeMyFamilyUiState {
        return HomeMyFamilyUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            memberCountLabel = members.toMemberCountLabel(),
            memberInitials = members.toMemberInitials(),
        )
    }

    private fun DiscoverFamilyDto.toHomeDiscoverFamilyUiState(): HomeDiscoverFamilyUiState {
        return HomeDiscoverFamilyUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            memberInitials = members.toDiscoverMemberInitials(),
        )
    }

    private fun List<FamilyMemberDto>.toMembersSubtitle(): String {
        val previewNames = map { it.fullName }.take(3).joinToString(", ")

        return buildString {
            append("${this@toMembersSubtitle.size} member")
            if (this@toMembersSubtitle.size != 1) append("s")
            if (previewNames.isNotBlank()) {
                append(" • ")
                append(previewNames)
            }
        }
    }

    private fun List<FamilyMemberDto>.toMemberCountLabel(): String {
        return "${size} member" + if (size == 1) "" else "s"
    }

    private fun List<FamilyMemberDto>.toMemberInitials(): List<String> {
        return mapNotNull { member -> member.fullName.firstInitialOrNull() }.take(4)
    }

    private fun List<DiscoverFamilyMemberDto>.toDiscoverMemberInitials(): List<String> {
        return mapNotNull { member -> member.fullName.firstInitialOrNull() }.take(4)
    }

    private fun String.firstInitialOrNull(): String? {
        return firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()
    }
}
