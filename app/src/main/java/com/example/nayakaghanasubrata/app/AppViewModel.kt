package com.example.nayakaghanasubrata.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.nayakaghanasubrata.core.network.ConnectionType
import com.example.nayakaghanasubrata.core.network.FamilyDetailDto
import com.example.nayakaghanasubrata.core.network.NetworkMonitor
import com.example.nayakaghanasubrata.core.network.NetworkStatus
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.network.UserDto
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.feature.auth.data.AuthRepository
import com.example.nayakaghanasubrata.feature.family.data.FamilyRepository
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyIconCatalog
import com.example.nayakaghanasubrata.feature.profile.data.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val title: String) {
    HOME("Home"),
    MAP("Map"),
    FAMILIES("Families"),
}

enum class AppScreen {
    AUTH,
    HOME,
    MAP,
    FAMILIES,
    PROFILE,
    CREATE_FAMILY,
    FAMILY_DETAIL,
}

data class UiState(
    val loading: Boolean = false,
    val tokenChecked: Boolean = false,
    val user: UserDto? = null,
    val screen: AppScreen = AppScreen.AUTH,
    val selectedTab: MainTab = MainTab.HOME,
    val emailInput: String = "",
    val passwordInput: String = "",
    val createFamilyName: String = "",
    val selectedFamilyIconId: Int = FamilyIconCatalog.default.id,
    val currentFamilyDetail: FamilyDetailDto? = null,
    val editNameSheetVisible: Boolean = false,
    val editNameInput: String = "",
    val feedbackMessage: String? = null,
    val networkStatus: NetworkStatus = NetworkStatus(isConnected = false ,type = ConnectionType.NONE),
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application.applicationContext)
    private val authRepository = AuthRepository(sessionManager)
    private val profileRepository = ProfileRepository(sessionManager)
    private val familyRepository = FamilyRepository(sessionManager)
    private val networkMonitor = NetworkMonitor(application.applicationContext)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        observeNetwork()
        observeSession()
    }

    fun onEmailChanged(value: String) {
        _uiState.update { it.copy(emailInput = value) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(passwordInput = value) }
    }

    fun onCreateFamilyNameChanged(value: String) {
        _uiState.update { it.copy(createFamilyName = value) }
    }

    fun onCreateFamilyIconSelected(iconId: Int) {
        _uiState.update { it.copy(selectedFamilyIconId = iconId) }
    }

    fun login() {
        val email = uiState.value.emailInput.trim()
        val password = uiState.value.passwordInput

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (!isValidCampusEmail(email)) {
            setFeedback("Email must use format NIM@std.stei.itb.ac.id")
            return
        }

        if (password.isBlank()) {
            setFeedback("Password must not be empty")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                authRepository.login(email = email, password = password)
            }.onSuccess { user ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = user,
                        screen = AppScreen.HOME,
                        selectedTab = MainTab.HOME,
                        emailInput = "",
                        passwordInput = "",
                        feedbackMessage = "Login successful",
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        feedbackMessage = throwable.message ?: "Login failed",
                    )
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _uiState.update {
                it.copy(
                    user = null,
                    screen = AppScreen.AUTH,
                    selectedTab = MainTab.HOME,
                    createFamilyName = "",
                    selectedFamilyIconId = FamilyIconCatalog.default.id,
                    currentFamilyDetail = null,
                )
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                screen = when (tab) {
                    MainTab.HOME -> AppScreen.HOME
                    MainTab.MAP -> AppScreen.MAP
                    MainTab.FAMILIES -> AppScreen.FAMILIES
                },
            )
        }
    }

    fun openProfile() {
        _uiState.update { it.copy(screen = AppScreen.PROFILE) }
    }

    fun openCreateFamily() {
        _uiState.update { it.copy(screen = AppScreen.CREATE_FAMILY) }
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
                        screen = AppScreen.FAMILY_DETAIL,
                        currentFamilyDetail = family,
                        createFamilyName = "",
                        selectedFamilyIconId = FamilyIconCatalog.default.id,
                        feedbackMessage = "Family created successfully",
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun backToMainFromSubScreen() {
        val tab = uiState.value.selectedTab
        selectTab(tab)
    }

    fun openEditNameSheet() {
        val currentName = uiState.value.user?.fullName.orEmpty()
        _uiState.update {
            it.copy(
                editNameSheetVisible = true,
                editNameInput = currentName,
            )
        }
    }

    fun closeEditNameSheet() {
        _uiState.update { it.copy(editNameSheetVisible = false) }
    }

    fun onEditNameInputChanged(value: String) {
        _uiState.update { it.copy(editNameInput = value) }
    }

    fun saveName() {
        val name = uiState.value.editNameInput.trim()

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (name.isBlank()) {
            setFeedback("Name must not be empty")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                profileRepository.updateName(name)
            }.onSuccess { user ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = user,
                        editNameSheetVisible = false,
                        feedbackMessage = "Profile updated",
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    fun consumeError() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun observeSession() {
        viewModelScope.launch {
            sessionManager.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            tokenChecked = true,
                            user = null,
                            screen = AppScreen.AUTH,
                        )
                    }
                } else {
                    _uiState.update { it.copy(tokenChecked = true) }
                    fetchMe()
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

    private fun fetchMe() {
        if (!isOnline()) {
            _uiState.update {
                it.copy(
                    screen = AppScreen.HOME,
                    selectedTab = MainTab.HOME,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                profileRepository.getMe()
            }.onSuccess { user ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = user,
                        screen = AppScreen.HOME,
                        selectedTab = MainTab.HOME,
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
    }

    private fun handleFailure(throwable: Throwable) {
        when (throwable) {
            is SessionExpiredException -> {
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = null,
                        screen = AppScreen.AUTH,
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

    private fun isValidCampusEmail(email: String): Boolean {
        val regex = Regex("^[0-9]+@std\\.stei\\.itb\\.ac\\.id$")
        return regex.matches(email)
    }
}
