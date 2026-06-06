package com.example.nayakaghanasubrata.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.nayakaghanasubrata.core.network.ConnectionType
import com.example.nayakaghanasubrata.core.network.NetworkMonitor
import com.example.nayakaghanasubrata.core.network.NetworkStatus
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.network.UserDto
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.feature.auth.data.AuthRepository
import com.example.nayakaghanasubrata.feature.profile.data.ProfilePreferences
import com.example.nayakaghanasubrata.feature.profile.data.ProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.ByteArrayOutputStream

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
    val profilePhotoSheetVisible: Boolean = false,
    val editNameInput: String = "",
    val notificationsEnabled: Boolean = true,
    val shareLocationEnabled: Boolean = true,
    val feedbackMessage: String? = null,
    val networkStatus: NetworkStatus = NetworkStatus(isConnected = false, type = ConnectionType.NONE),
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application.applicationContext)
    private val authRepository = AuthRepository(sessionManager)
    private val profileRepository = ProfileRepository(sessionManager)
    private val profilePreferences = ProfilePreferences(application.applicationContext)
    private val networkMonitor = NetworkMonitor(application.applicationContext)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        observeNetwork()
        observeProfilePreferences()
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

    fun openProfilePhotoSheet() {
        _uiState.update { it.copy(profilePhotoSheetVisible = true) }
    }

    fun closeProfilePhotoSheet() {
        _uiState.update { it.copy(profilePhotoSheetVisible = false) }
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

    fun setNotificationsEnabled(enabled: Boolean) {
        profilePreferences.setNotificationsEnabled(enabled)
        setFeedback(if (enabled) "Notifications enabled" else "Notifications disabled")
    }

    fun setShareLocationEnabled(enabled: Boolean) {
        profilePreferences.setShareLocationEnabled(enabled)
        setFeedback(if (enabled) "Location sharing enabled" else "Location sharing disabled")
    }

    fun uploadProfilePhotoFromUri(uri: Uri) {
        uploadProfilePhoto {
            val resolver = getApplication<Application>().contentResolver
            resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: throw IllegalArgumentException("Unable to read selected image")
        }
    }

    fun uploadProfilePhotoFromBitmap(bitmap: Bitmap) {
        uploadProfilePhoto { bitmap }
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

    private fun observeProfilePreferences() {
        viewModelScope.launch {
            profilePreferences.notificationsEnabledFlow.collectLatest { enabled ->
                _uiState.update { it.copy(notificationsEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            profilePreferences.shareLocationEnabledFlow.collectLatest { enabled ->
                _uiState.update { it.copy(shareLocationEnabled = enabled) }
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

    private fun uploadProfilePhoto(bitmapProvider: suspend () -> Bitmap) {
        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null, profilePhotoSheetVisible = false) }
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    bitmapProvider().toProfileUploadBytes()
                }
                profileRepository.uploadProfilePhoto(bytes)
            }.onSuccess { user ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = user,
                        feedbackMessage = "Profile photo updated",
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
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

    private fun Bitmap.toProfileUploadBytes(): ByteArray {
        val scaled = scaleForUpload()
        var quality = 88
        var bytes = scaled.toJpegBytes(quality)
        while (bytes.size > MAX_PROFILE_PHOTO_BYTES && quality > 35) {
            quality -= 8
            bytes = scaled.toJpegBytes(quality)
        }
        if (bytes.size > MAX_PROFILE_PHOTO_BYTES) {
            throw IllegalArgumentException("Photo is too large. Please choose a smaller image.")
        }
        return bytes
    }

    private fun Bitmap.scaleForUpload(): Bitmap {
        val longestSide = maxOf(width, height)
        if (longestSide <= MAX_PROFILE_PHOTO_SIDE_PX) return this

        val scale = MAX_PROFILE_PHOTO_SIDE_PX.toFloat() / longestSide.toFloat()
        val targetWidth = (width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
    }

    private fun Bitmap.toJpegBytes(quality: Int): ByteArray {
        val output = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, quality, output)
        return output.toByteArray()
    }

    companion object {
        private const val MAX_PROFILE_PHOTO_BYTES = 500 * 1024
        private const val MAX_PROFILE_PHOTO_SIDE_PX = 1024
    }
}
