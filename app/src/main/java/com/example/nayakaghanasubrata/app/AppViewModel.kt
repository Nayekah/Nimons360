package com.example.nayakaghanasubrata.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.nayakaghanasubrata.core.network.ConnectionType
import com.example.nayakaghanasubrata.core.network.NetworkMonitor
import com.example.nayakaghanasubrata.core.network.NetworkStatus
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.network.UserDto
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.feature.auth.data.AuthRepository
import com.example.nayakaghanasubrata.feature.profile.data.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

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
    val signOutDialogVisible: Boolean = false,
    val editNameSheetVisible: Boolean = false,
    val editNameInput: String = "",
    val feedbackMessage: String? = null,
    val networkStatus: NetworkStatus = NetworkStatus(isConnected = false, type = ConnectionType.NONE),
    val pendingDeepLinkFamilyId: Int? = null,
    val pendingDeepLinkFamilyCode: String = "",
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application.applicationContext)
    private val authRepository = AuthRepository(sessionManager)
    private val profileRepository = ProfileRepository(sessionManager)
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

    fun login() {
        val email = uiState.value.emailInput.trim()
        val password = uiState.value.passwordInput

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (!isValidCampusEmail(email)) {
            setFeedback("Email tidak valid")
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
                        feedbackMessage = resolveLoginErrorMessage(throwable),
                    )
                }
            }
        }
    }

    fun requestSignOut() {
        _uiState.update { it.copy(signOutDialogVisible = true) }
    }

    fun dismissSignOutDialog() {
        _uiState.update { it.copy(signOutDialogVisible = false) }
    }

    fun confirmSignOut() {
        viewModelScope.launch {
            authRepository.logout()
            _uiState.update {
                it.copy(
                    user = null,
                    screen = AppScreen.AUTH,
                    selectedTab = MainTab.HOME,
                    signOutDialogVisible = false,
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

    fun openFamilyDetail() {
        _uiState.update { it.copy(screen = AppScreen.FAMILY_DETAIL) }
    }

    fun handleDeepLink(familyId: Int, code: String) {
        _uiState.update {
            it.copy(
                pendingDeepLinkFamilyId = familyId,
                pendingDeepLinkFamilyCode = code,
                screen = AppScreen.FAMILY_DETAIL,
            )
        }
    }

    fun consumeDeepLink() {
        _uiState.update {
            it.copy(pendingDeepLinkFamilyId = null, pendingDeepLinkFamilyCode = "")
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
                            signOutDialogVisible = false,
                        )
                    }
                } else {
                    if (sessionManager.isSessionExpiredNow()) {
                        sessionManager.clearSession()
                        _uiState.update {
                            it.copy(
                                tokenChecked = true,
                                user = null,
                                loading = false,
                                screen = AppScreen.AUTH,
                                signOutDialogVisible = false,
                                feedbackMessage = "Session expired. Please login again.",
                            )
                        }
                        return@collectLatest
                    }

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
                val targetScreen = if (uiState.value.screen == AppScreen.FAMILY_DETAIL) {
                    AppScreen.FAMILY_DETAIL
                } else {
                    AppScreen.HOME
                }
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = user,
                        screen = targetScreen,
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
                        signOutDialogVisible = false,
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

    private fun resolveLoginErrorMessage(throwable: Throwable): String {
        return if (throwable is HttpException && throwable.code() == 401) {
            "Email atau password salah. Silakan coba lagi."
        } else {
            throwable.message ?: "Login failed"
        }
    }

    private fun isOnline(): Boolean = uiState.value.networkStatus.isConnected

    private fun isValidCampusEmail(email: String): Boolean {
        val regex = Regex("^[0-9]+@std\\.stei\\.itb\\.ac\\.id$")
        return regex.matches(email)
    }
}
