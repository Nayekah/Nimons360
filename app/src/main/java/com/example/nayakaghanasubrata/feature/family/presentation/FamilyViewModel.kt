package com.example.nayakaghanasubrata.feature.family.presentation

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.nayakaghanasubrata.feature.notification.data.NotificationRepository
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
    val createFamilyNameError: String? = null,
    val selectedFamilyIconId: Int = FamilyIconCatalog.default.id,
    val createFamilyDialogVisible: Boolean = false,
    val currentFamilyDetail: FamilyDetailDto? = null,
    val joinDialogVisible: Boolean = false,
    val leaveDialogVisible: Boolean = false,
    val joinFamilyCodeInput: String = "",
    val joinFamilyCodeError: String? = null,
    val pendingDeepLinkJoinCode: String = "",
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
    val networkStatus: NetworkStatus = NetworkStatus(isConnected = false, type = ConnectionType.NONE),
)

class FamilyViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application.applicationContext)
    private val familyRepository = FamilyRepository(sessionManager)
    private val pinnedFamilyRepository = PinnedFamilyRepository(application.applicationContext)
    private val networkMonitor = NetworkMonitor(application.applicationContext)
    private val notificationRepository = NotificationRepository(sessionManager)

    private val _uiState = MutableStateFlow(FamilyUiState())
    val uiState: StateFlow<FamilyUiState> = _uiState.asStateFlow()

    private var searchDebounceJob: Job? = null
    private var lastHomeRefreshAtMillis: Long = 0L
    private var lastFamiliesRefreshAtMillis: Long = 0L

    init {
        observeSession()
        observeNetwork()
        loadPinnedFamilies()
    }

    fun onCreateFamilyNameChanged(value: String) {
        _uiState.update { it.copy(createFamilyName = value, createFamilyNameError = null, feedbackMessage = null) }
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
            _uiState.update { it.copy(createFamilyNameError = "Please give your family a name.") }
            return
        }

        if (name.length !in 3..40 || !name.matches(Regex("^[A-Za-z0-9 ]+$"))) {
            _uiState.update { it.copy(createFamilyNameError = "Family name must be 3-40 characters and use letters, numbers, or spaces only.") }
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
        val pendingCode = uiState.value.pendingDeepLinkJoinCode
        val sanitized = pendingCode.uppercase().filter { it.isLetterOrDigit() }.take(6)
        _uiState.update {
            it.copy(
                joinDialogVisible = true,
                leaveDialogVisible = false,
                joinFamilyCodeInput = sanitized.ifBlank { "" },
                joinFamilyCodeError = null,
                pendingDeepLinkJoinCode = "",
            )
        }
    }

    fun dismissJoinDialog() {
        _uiState.update {
            it.copy(
                joinDialogVisible = false,
                joinFamilyCodeInput = "",
                joinFamilyCodeError = null,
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
        _uiState.update { it.copy(joinFamilyCodeInput = sanitized, joinFamilyCodeError = null, feedbackMessage = null) }
    }

    fun confirmCreateFamily() {
        val name = uiState.value.createFamilyName.trim()
        val selectedIcon = FamilyIconCatalog.fromId(uiState.value.selectedFamilyIconId)

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (name.isBlank()) {
            _uiState.update { it.copy(createFamilyNameError = "Please give your family a name.") }
            return
        }

        if (name.length !in 3..40 || !name.matches(Regex("^[A-Za-z0-9 ]+$"))) {
            _uiState.update { it.copy(createFamilyNameError = "Family name must be 3-40 characters and use letters, numbers, or spaces only.") }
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
                        createFamilyNameError = null,
                        selectedFamilyIconId = FamilyIconCatalog.default.id,
                        createFamilyDialogVisible = false,
                        currentFamilyDetail = family,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        joinFamilyCodeInput = "",
                        joinFamilyCodeError = null,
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
            _uiState.update { it.copy(joinFamilyCodeError = "Please enter the 6-character family code.") }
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
                        joinFamilyCodeError = null,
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
                if (throwable is SessionExpiredException) {
                    handleFailure(throwable)
                } else {
                    Log.e(TAG, "Join family failed", throwable)
                    _uiState.update {
                        it.copy(
                            loading = false,
                            joinFamilyCodeError = "Wrong Family Code!",
                            feedbackMessage = null,
                        )
                    }
                }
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
                        joinFamilyCodeError = null,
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

    fun openFamilyDetailFromDeepLink(familyId: Int, code: String) {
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
                        pendingDeepLinkJoinCode = code,
                        shouldNavigateToFamilyDetail = false,
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun sendFamilyBroadcast(message: String) {
        val family = uiState.value.currentFamilyDetail
        val sanitizedMessage = message.trim()

        if (family == null || !family.isMember) {
            setFeedback("Kamu harus menjadi anggota family untuk mengirim pesan.")
            return
        }

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (sanitizedMessage.length !in 3..200) {
            setFeedback("Pesan harus berisi 3 sampai 200 karakter.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                notificationRepository.sendFamilyNotification(family.id, sanitizedMessage)
            }.onSuccess { sent ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        feedbackMessage = if (sent) "Pesan family berhasil dikirim." else "Pesan belum berhasil dikirim.",
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun sendGreetingToMember(targetUserId: Int, message: String) {
        val family = uiState.value.currentFamilyDetail
        val sanitizedMessage = message.trim()

        if (family == null || !family.isMember) {
            setFeedback("Kamu harus menjadi anggota family untuk mengirim greeting.")
            return
        }

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (sanitizedMessage.length !in 3..200) {
            setFeedback("Greeting harus berisi 3 sampai 200 karakter.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                notificationRepository.sendGreeting(
                    familyId = family.id,
                    targetUserId = targetUserId,
                    message = sanitizedMessage,
                )
            }.onSuccess { sent ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        feedbackMessage = if (sent) "Greeting berhasil dikirim." else "Greeting belum berhasil dikirim.",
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
                Log.e(TAG, "FamilyViewModel request failed", throwable)
                _uiState.update {
                    it.copy(
                        loading = false,
                        homeRefreshing = false,
                        familiesRefreshing = false,
                        feedbackMessage = "We couldn't finish that request right now. Please try again.",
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
        )
    }

    private fun MyFamilyDto.toMyFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = members.toMembersSubtitle(),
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
        )
    }

    private fun FamilyDetailDto.toAllFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = if (members.isEmpty()) "Open for new members" else members.toMembersSubtitle(),
        )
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

    companion object {
        private const val TAG = "FamilyViewModel"
    }
}
