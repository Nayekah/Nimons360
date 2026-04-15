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
    val currentFamilyDetail: FamilyDetailDto? = null,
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

    fun onFamiliesFilterSelected(filter: FamiliesFilter) {
        _uiState.update { it.copy(familiesFilter = filter) }
    }

    fun createFamily() {
        val name = uiState.value.createFamilyName.trim()
        val selectedIcon = FamilyIconCatalog.fromId(uiState.value.selectedFamilyIconId)

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (name.isBlank()) {
            setFeedback("Family name must not be empty")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                familyRepository.createFamily(name = name, iconUrl = selectedIcon.iconUrl)
            }.onSuccess { family ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        createFamilyName = "",
                        selectedFamilyIconId = FamilyIconCatalog.default.id,
                        currentFamilyDetail = family,
                        shouldNavigateToFamilyDetail = true,
                        myFamilies = mergeFamilyIntoList(family.toMyFamilyUiState(), it.myFamilies),
                        allFamilies = mergeFamilyIntoList(family.toAllFamilyUiState(), it.allFamilies),
                        feedbackMessage = "Family created successfully",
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

    private fun FamilySummaryDto.toUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = "Available family",
            badgeText = "All",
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
            badgeText = familyCode?.let { "Code $it" } ?: "Joined",
        )
    }

    private fun FamilyDetailDto.toAllFamilyUiState(): FamilyListItemUiState {
        return FamilyListItemUiState(
            id = id,
            name = name,
            iconUrl = iconUrl,
            subtitle = if (members.isEmpty()) "Available family" else members.toMembersSubtitle(),
            badgeText = "All",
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
