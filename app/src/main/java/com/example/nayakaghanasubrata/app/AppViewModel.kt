package com.example.nayakaghanasubrata.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.nayakaghanasubrata.core.network.ConnectionType
import com.example.nayakaghanasubrata.core.network.NetworkMonitor
import com.example.nayakaghanasubrata.core.network.NetworkStatus
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.network.UserDto
import com.example.nayakaghanasubrata.core.preferences.AppPreferencesRepository
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.feature.auth.data.AuthRepository
import com.example.nayakaghanasubrata.feature.auth.data.LoginRateLimiter
import com.example.nayakaghanasubrata.feature.map.background.PresenceSyncCoordinator
import com.example.nayakaghanasubrata.feature.notification.data.NotificationSubscriptionCoordinator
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
    ANALYTICS,
    CUSTOMIZE_PIN,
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
    val emailInputError: String? = null,
    val passwordInputError: String? = null,
    val signOutDialogVisible: Boolean = false,
    val editNameSheetVisible: Boolean = false,
    val profilePhotoSheetVisible: Boolean = false,
    val editNameInput: String = "",
    val editNameInputError: String? = null,
    val notificationsEnabled: Boolean = true,
    val shareLocationEnabled: Boolean = true,
    val profileImageCacheBust: Long = 0L,
    val feedbackMessage: String? = null,
    val networkStatus: NetworkStatus = NetworkStatus(isConnected = false, type = ConnectionType.NONE),
    val pendingDeepLinkFamilyId: Int? = null,
    val pendingDeepLinkFamilyCode: String = "",
    val previousScreen: AppScreen? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application.applicationContext)
    private val authRepository = AuthRepository(sessionManager)
    private val loginRateLimiter = LoginRateLimiter(application.applicationContext)
    private val profileRepository = ProfileRepository(sessionManager)
    private val networkMonitor = NetworkMonitor(application.applicationContext)
    private val preferencesRepository = AppPreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        observeNetwork()
        observeSession()
        observePreferences()
    }

    fun onEmailChanged(value: String) {
        _uiState.update { it.copy(emailInput = value, emailInputError = null, feedbackMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(passwordInput = value, passwordInputError = null, feedbackMessage = null) }
    }

    fun login() {
        val email = uiState.value.emailInput.trim()
        val password = uiState.value.passwordInput

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (!isValidCampusEmail(email)) {
            _uiState.update { it.copy(emailInputError = "Email tidak valid") }
            return
        }

        if (password.isBlank()) {
            _uiState.update { it.copy(passwordInputError = "Password must not be empty") }
            return
        }

        val rateLimitState = loginRateLimiter.currentState()
        if (rateLimitState.isLocked) {
            _uiState.update {
                it.copy(
                    emailInputError = null,
                    passwordInputError = null,
                    feedbackMessage = loginLockoutMessage(rateLimitState.remainingMillis),
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                authRepository.login(email = email, password = password)
            }.onSuccess { user ->
                loginRateLimiter.reset()
                PresenceSyncCoordinator.sync(getApplication())
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = user,
                        screen = AppScreen.HOME,
                        selectedTab = MainTab.HOME,
                        previousScreen = null,
                        emailInput = "",
                        passwordInput = "",
                        emailInputError = null,
                        passwordInputError = null,
                        feedbackMessage = "Login successful",
                    )
                }
            }.onFailure { throwable ->
                val invalidCredentials = isInvalidCredentials(throwable)
                val feedbackMessage = if (invalidCredentials) {
                    val updatedRateLimitState = loginRateLimiter.recordFailedAttempt()
                    if (updatedRateLimitState.isLocked) {
                        loginLockoutMessage(updatedRateLimitState.remainingMillis)
                    } else {
                        "Email atau password salah. Sisa kesempatan: ${updatedRateLimitState.remainingAttempts}."
                    }
                } else {
                    resolveLoginErrorMessage(throwable)
                }
                _uiState.update {
                    it.copy(
                        loading = false,
                        emailInputError = if (invalidCredentials) "Email atau password salah." else null,
                        passwordInputError = if (invalidCredentials) "Email atau password salah." else null,
                        feedbackMessage = feedbackMessage,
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
            NotificationSubscriptionCoordinator.unsubscribeBeforeLogout(getApplication())
            authRepository.logout()
            PresenceSyncCoordinator.sync(getApplication())
            _uiState.update {
                it.copy(
                    user = null,
                    screen = AppScreen.AUTH,
                    selectedTab = MainTab.HOME,
                    previousScreen = null,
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
                previousScreen = null,
            )
        }
    }

    fun openProfile() {
        _uiState.update { it.copy(screen = AppScreen.PROFILE, previousScreen = it.screen) }
    }

    fun openAnalytics() {
        _uiState.update { it.copy(screen = AppScreen.ANALYTICS, previousScreen = it.screen) }
    }

    fun openCustomizePin() {
        _uiState.update { it.copy(screen = AppScreen.CUSTOMIZE_PIN, previousScreen = it.screen) }
    }

    fun openCreateFamily() {
        _uiState.update { it.copy(screen = AppScreen.CREATE_FAMILY, previousScreen = it.screen) }
    }

    fun openFamilyDetail() {
        _uiState.update { it.copy(screen = AppScreen.FAMILY_DETAIL, previousScreen = it.screen) }
    }

    fun handleDeepLink(familyId: Int, code: String) {
        _uiState.update {
            it.copy(
                pendingDeepLinkFamilyId = familyId,
                pendingDeepLinkFamilyCode = code,
                screen = AppScreen.FAMILY_DETAIL,
                previousScreen = it.screen,
            )
        }
    }

    fun consumeDeepLink() {
        _uiState.update {
            it.copy(pendingDeepLinkFamilyId = null, pendingDeepLinkFamilyCode = "")
        }
    }

    fun backToMainFromSubScreen() {
        val prev = uiState.value.previousScreen
        if (prev != null) {
            _uiState.update { it.copy(screen = prev, previousScreen = null) }
        } else {
            selectTab(uiState.value.selectedTab)
        }
    }

    fun openEditNameSheet() {
        val currentName = uiState.value.user?.fullName.orEmpty()
        _uiState.update {
            it.copy(
                editNameSheetVisible = true,
                editNameInput = currentName,
                editNameInputError = null,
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
        _uiState.update { it.copy(editNameSheetVisible = false, editNameInputError = null) }
    }

    fun onEditNameInputChanged(value: String) {
        _uiState.update { it.copy(editNameInput = value, editNameInputError = null) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        preferencesRepository.setNotificationEnabled(enabled)
        _uiState.update { it.copy(notificationsEnabled = enabled) }
        NotificationSubscriptionCoordinator.sync(getApplication())
    }

    fun setShareLocationEnabled(enabled: Boolean) {
        preferencesRepository.setShareLocationEnabled(enabled)
        _uiState.update { it.copy(shareLocationEnabled = enabled) }
        viewModelScope.launch {
            PresenceSyncCoordinator.sync(getApplication())
        }
    }

    fun saveName() {
        val name = uiState.value.editNameInput.trim()

        if (!isOnline()) {
            setFeedback("No internet connection. Please reconnect and try again.")
            return
        }

        if (name.isBlank()) {
            _uiState.update { it.copy(editNameInputError = "Name must not be empty") }
            return
        }

        if (name.length !in 3..60) {
            _uiState.update { it.copy(editNameInputError = "Display name must be between 3 and 60 characters.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, feedbackMessage = null) }
            runCatching {
                profileRepository.updateName(name)
            }.onSuccess { user ->
                NotificationSubscriptionCoordinator.sync(getApplication())
                PresenceSyncCoordinator.sync(getApplication())
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = user,
                        editNameSheetVisible = false,
                        editNameInputError = null,
                        feedbackMessage = "Profile updated",
                    )
                }
            }.onFailure { throwable ->
                handleFailure(throwable)
            }
        }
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
                    PresenceSyncCoordinator.sync(getApplication())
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
                        PresenceSyncCoordinator.sync(getApplication())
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

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.notificationEnabledFlow.collectLatest { enabled ->
                _uiState.update { it.copy(notificationsEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            preferencesRepository.shareLocationEnabledFlow.collectLatest { enabled ->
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
                  val targetScreen = if (uiState.value.screen == AppScreen.FAMILY_DETAIL) {
                      AppScreen.FAMILY_DETAIL
                  } else {
                      AppScreen.HOME
                  }
                  NotificationSubscriptionCoordinator.sync(getApplication())
                  PresenceSyncCoordinator.sync(getApplication())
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
                Log.e(TAG, "AppViewModel request failed", throwable)
                _uiState.update {
                    it.copy(
                        loading = false,
                        feedbackMessage = "We couldn't finish that request right now. Please try again.",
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
                val bitmap = withContext(Dispatchers.IO) { bitmapProvider() }
                    ?: throw IllegalArgumentException("Unable to decode the selected image")
                val bytes = withContext(Dispatchers.IO) {
                    bitmap.toProfileUploadBytes()
                }
                profileRepository.uploadProfilePhoto(bytes)
            }.onSuccess { user ->
                val cacheBust = System.currentTimeMillis()
                PresenceSyncCoordinator.sync(getApplication())
                _uiState.update {
                    it.copy(
                        loading = false,
                        user = user,
                        profileImageCacheBust = cacheBust,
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
        return if (isInvalidCredentials(throwable)) {
            "Email atau password salah. Silakan coba lagi."
        } else {
            Log.e(TAG, "Login failed", throwable)
            "Login failed. Please try again."
        }
    }

    private fun isInvalidCredentials(throwable: Throwable): Boolean {
        return throwable is HttpException && throwable.code() == 401
    }

    private fun loginLockoutMessage(remainingMillis: Long): String {
        val minutes = ((remainingMillis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE).coerceAtLeast(1)
        return "Terlalu banyak percobaan gagal. Coba lagi dalam $minutes menit."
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
        private const val TAG = "AppViewModel"
        private const val MAX_PROFILE_PHOTO_BYTES = 500 * 1024
        private const val MAX_PROFILE_PHOTO_SIDE_PX = 1024
        private const val MILLIS_PER_MINUTE = 60 * 1000L
    }
}
