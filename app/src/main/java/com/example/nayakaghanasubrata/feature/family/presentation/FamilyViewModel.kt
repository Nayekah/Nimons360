package com.example.nayakaghanasubrata.feature.family.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.nayakaghanasubrata.core.network.ConnectionType
import com.example.nayakaghanasubrata.core.network.FamilyDetailDto
import com.example.nayakaghanasubrata.core.network.FamilyMemberDto
import com.example.nayakaghanasubrata.core.network.FamilySummaryDto
import com.example.nayakaghanasubrata.core.network.MyFamilyDto
import com.example.nayakaghanasubrata.core.network.NetworkMonitor
import com.example.nayakaghanasubrata.core.network.NetworkStatus
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.feature.family.data.FamilyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FamilyUiState(
    val loading: Boolean = false,
    val createFamilyName: String = "",
    val selectedFamilyIconId: Int = FamilyIconCatalog.default.id,
    val createFamilyDialogVisible: Boolean = false,
    val currentFamilyDetail: FamilyDetailDto? = null,
    val joinDialogVisible: Boolean = false,
    val leaveDialogVisible: Boolean = false,
    val joinFamilyCodeInput: String = "",
    val familiesFilter: FamiliesFilter = FamiliesFilter.ALL,
    val allFamilies: List<FamilyListItemUiState> = emptyList(),
    val myFamilies: List<FamilyListItemUiState> = emptyList(),
    val feedbackMessage: String? = null,
    val shouldNavigateToFamilyDetail: Boolean = false,
    val networkStatus: NetworkStatus = NetworkStatus(isConnected = false, type = ConnectionType.NONE),
)

class FamilyViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application.applicationContext)
    private val familyRepository = FamilyRepository(sessionManager)
    private val networkMonitor = NetworkMonitor(application.applicationContext)

    private val _uiState = MutableStateFlow(FamilyUiState())
    val uiState: StateFlow<FamilyUiState> = _uiState.asStateFlow()

    init {
        observeSession()
        observeNetwork()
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
                _uiState.update {
                    it.copy(
                        loading = false,
                        createFamilyName = "",
                        selectedFamilyIconId = FamilyIconCatalog.default.id,
                        createFamilyDialogVisible = false,
                        currentFamilyDetail = family,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        joinFamilyCodeInput = "",
                        shouldNavigateToFamilyDetail = true,
                        myFamilies = mergeFamilyIntoList(family.toMyFamilyUiState(), it.myFamilies),
                        allFamilies = mergeFamilyIntoList(family.toAllFamilyUiState(), it.allFamilies),
                        feedbackMessage = "Family created. You're in.",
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
                _uiState.update {
                    it.copy(
                        loading = false,
                        currentFamilyDetail = refreshedFamily,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        joinFamilyCodeInput = "",
                        myFamilies = mergeFamilyIntoList(refreshedFamily.toMyFamilyUiState(), it.myFamilies),
                        allFamilies = mergeFamilyIntoList(refreshedFamily.toAllFamilyUiState(), it.allFamilies),
                        feedbackMessage = "You're now part of this family.",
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
                _uiState.update {
                    it.copy(
                        loading = false,
                        currentFamilyDetail = refreshedFamily,
                        joinDialogVisible = false,
                        leaveDialogVisible = false,
                        joinFamilyCodeInput = "",
                        myFamilies = removeFamilyFromList(family.id, it.myFamilies),
                        allFamilies = mergeFamilyIntoList(refreshedFamily.toAllFamilyUiState(), it.allFamilies),
                        feedbackMessage = "You left the family.",
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun refreshFamilies() {
        if (!isOnline()) {
            if (uiState.value.allFamilies.isEmpty() && uiState.value.myFamilies.isEmpty()) {
                setFeedback("No internet connection. Please reconnect and try again.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                val allFamilies = familyRepository.getAllFamilies().map { family -> family.toUiState() }
                val myFamilies = familyRepository.getMyFamilies().map { family -> family.toUiState() }
                allFamilies to myFamilies
            }.onSuccess { (allFamilies, myFamilies) ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        allFamilies = allFamilies,
                        myFamilies = myFamilies,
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

    private fun observeSession() {
        viewModelScope.launch {
            sessionManager.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    _uiState.value = FamilyUiState(networkStatus = _uiState.value.networkStatus)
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
        return listOf(newFamily) + currentFamilies.filterNot { it.id == newFamily.id }
    }

    private fun removeFamilyFromList(
        familyId: Int,
        currentFamilies: List<FamilyListItemUiState>,
    ): List<FamilyListItemUiState> {
        return currentFamilies.filterNot { it.id == familyId }
    }

    private fun FamilySummaryDto.toUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = "Open for new members",
            badgeText = "Explore",
        )
    }

    private fun MyFamilyDto.toUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = members.toMembersSubtitle(),
            badgeText = "Code $familyCode",
        )
    }

    private fun FamilyDetailDto.toMyFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = members.toMembersSubtitle(),
            badgeText = familyCode?.let { "Code $it" } ?: "You're in",
        )
    }

    private fun FamilyDetailDto.toAllFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = if (members.isEmpty()) "Open for new members" else members.toMembersSubtitle(),
            badgeText = "Explore",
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
}
