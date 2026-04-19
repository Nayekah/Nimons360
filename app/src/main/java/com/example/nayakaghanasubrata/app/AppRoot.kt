package com.example.nayakaghanasubrata.app

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.nayakaghanasubrata.core.ui.AppConfirmationDialog
import com.example.nayakaghanasubrata.core.ui.AppStatusDialog
import com.example.nayakaghanasubrata.feature.auth.presentation.AuthScreen
import com.example.nayakaghanasubrata.feature.family.presentation.CreateFamilyScreen
import com.example.nayakaghanasubrata.feature.family.presentation.FamiliesScreen
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyDetailScreen
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyIconCatalog
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyUiState
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyViewModel
import com.example.nayakaghanasubrata.feature.home.presentation.HomeScreen
import com.example.nayakaghanasubrata.feature.livestream.presentation.LivestreamHubScreen
import com.example.nayakaghanasubrata.feature.livestream.presentation.LivestreamWatchScreen
import com.example.nayakaghanasubrata.feature.profile.presentation.ProfileScreen
import android.view.View
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentContainerView
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.LocalContext
import com.example.nayakaghanasubrata.feature.map.presentation.MapFragment

private val AppTopBarColor = Color(0xFFF8F7FA)
private val AppBottomBarColor = Color(0xFFF2F1F6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Nimons360NGSApp(
    appViewModel: AppViewModel,
    familyViewModel: FamilyViewModel,
) {
    val uiState by appViewModel.uiState.collectAsState()
    val familyUiState by familyViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            appViewModel.consumeError()
        }
    }

    LaunchedEffect(familyUiState.feedbackMessage) {
        val message = familyUiState.feedbackMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            familyViewModel.consumeFeedback()
        }
    }

    LaunchedEffect(familyUiState.shouldNavigateToFamilyDetail) {
        if (familyUiState.shouldNavigateToFamilyDetail) {
            appViewModel.openFamilyDetail()
            familyViewModel.consumeFamilyDetailNavigation()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { rootPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(rootPadding),
        ) {
            if (!uiState.tokenChecked) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (uiState.screen == AppScreen.AUTH) {
                AuthScreen(
                    loading = uiState.loading,
                    email = uiState.emailInput,
                    password = uiState.passwordInput,
                    feedbackMessage = uiState.feedbackMessage,
                    onEmailChanged = appViewModel::onEmailChanged,
                    onPasswordChanged = appViewModel::onPasswordChanged,
                    onLoginClick = appViewModel::login,
                )
            } else {
                MainAppScreen(
                    uiState = uiState,
                    familyUiState = familyUiState,
                    appViewModel = appViewModel,
                    familyViewModel = familyViewModel,
                )
            }

            if (uiState.loading || familyUiState.loading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            if (!uiState.networkStatus.isConnected) {
                AppStatusDialog(
                    title = "You're offline",
                    message = "Some features need an internet connection. We'll reconnect automatically as soon as you're back online.",
                    badgeLabel = "Offline",
                    footerText = "Trying again in the background",
                )
            }

            if (familyUiState.createFamilyDialogVisible) {
                AppConfirmationDialog(
                    title = "Create this family?",
                    message = "You'll become the first member, and we'll generate a code you can share with others.",
                    confirmLabel = "Create family",
                    onConfirm = familyViewModel::confirmCreateFamily,
                    onDismiss = familyViewModel::dismissCreateFamilyDialog,
                    badgeLabel = "New family",
                )
            }

            if (uiState.signOutDialogVisible) {
                AppConfirmationDialog(
                    title = "Sign out now?",
                    message = "You'll need to sign in again to get back to your families.",
                    confirmLabel = "Sign out",
                    onConfirm = appViewModel::confirmSignOut,
                    onDismiss = appViewModel::dismissSignOutDialog,
                    isDestructive = true,
                    badgeLabel = "Account",
                )
            }

            if (uiState.editNameSheetVisible) {
                ModalBottomSheet(onDismissRequest = appViewModel::closeEditNameSheet) {
                    EditNameSheet(
                        editNameInput = uiState.editNameInput,
                        onEditNameInputChanged = appViewModel::onEditNameInputChanged,
                        onDismiss = appViewModel::closeEditNameSheet,
                        onSave = appViewModel::saveName,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppScreen(
    uiState: UiState,
    familyUiState: FamilyUiState,
    appViewModel: AppViewModel,
    familyViewModel: FamilyViewModel,
) {
    val isMainTabScreen = uiState.screen in setOf(
        AppScreen.HOME,
        AppScreen.MAP,
        AppScreen.FAMILIES,
    )
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(uiState.screen) {
        when (uiState.screen) {
            AppScreen.HOME -> familyViewModel.ensureHomeLoaded()
            AppScreen.FAMILIES -> familyViewModel.ensureFamiliesLoaded()
            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (uiState.screen) {
                            AppScreen.HOME -> "Nimons360"
                            AppScreen.MAP -> "Map"
                            AppScreen.FAMILIES -> "Families"
                            AppScreen.PROFILE -> "Profile"
                            AppScreen.CREATE_FAMILY -> "Create Family"
                            AppScreen.FAMILY_DETAIL -> familyUiState.currentFamilyDetail?.name ?: "Family Detail"
                            AppScreen.AUTH -> "Auth"
                        },
                        color = Color(0xFF1E1D26),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    if (!isMainTabScreen) {
                        IconButton(onClick = appViewModel::backToMainFromSubScreen) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (isMainTabScreen) {
                        IconButton(onClick = appViewModel::openProfile) {
                            val initial = uiState.user?.fullName?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        color = Color(0xFF2A78CF),
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(initial, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppTopBarColor,
                    titleContentColor = Color(0xFF1E1D26),
                ),
            )
        },
        bottomBar = {
            if (isMainTabScreen) {
                AppBottomBar(
                    selectedTab = uiState.selectedTab,
                    isLandscape = isLandscape,
                    onTabClick = appViewModel::selectTab,
                )
            }
        },
        floatingActionButton = {
            if (isMainTabScreen && uiState.screen != AppScreen.MAP) {
                FloatingActionButton(
                    onClick = appViewModel::openCreateFamily,
                    modifier = Modifier
                        .then(if (isLandscape) Modifier.navigationBarsPadding() else Modifier)
                        .padding(end = if (isLandscape) 8.dp else 4.dp, bottom = if (isLandscape) 8.dp else 0.dp),
                    shape = RoundedCornerShape(18.dp),
                    containerColor = Color(0xFFD7E4F5),
                    contentColor = Color(0xFF1E6DC5),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create Family")
                }
            }
        },
        floatingActionButtonPosition = FabPosition.End,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFDCD9E5)),
            )

            Box(modifier = Modifier.fillMaxSize()) {
                when (uiState.screen) {
                    AppScreen.HOME -> HomeScreen(
                        myFamilies = familyUiState.homeMyFamilies,
                        discoverFamilies = familyUiState.discoverFamilies,
                        isRefreshing = familyUiState.homeRefreshing,
                        onMyFamilyClick = familyViewModel::openFamilyDetail,
                        onDiscoverFamilyClick = familyViewModel::openFamilyDetail,
                        onRefresh = { familyViewModel.refreshHome(showLoading = false) },
                    )
                    AppScreen.MAP -> MapFragmentContainer()
                    AppScreen.FAMILIES -> FamiliesScreen(
                        selectedFilter = familyUiState.familiesFilter,
                        searchQuery = familyUiState.familySearchQuery,
                        appliedSearchQuery = familyUiState.appliedFamilySearchQuery,
                        allFamilies = familyUiState.visibleAllFamilies,
                        myFamilies = familyUiState.visibleMyFamilies,
                        isRefreshing = familyUiState.familiesRefreshing,
                        onSearchQueryChanged = familyViewModel::onFamilySearchQueryChanged,
                        onFilterSelected = familyViewModel::onFamiliesFilterSelected,
                        onFamilySelected = familyViewModel::openFamilyDetail,
                        onOpenLivePicker = familyViewModel::openLivePicker,
                        onToggleMyLivestream = familyViewModel::toggleMyLivestream,
                        onTogglePin = familyViewModel::toggleFamilyPin,
                        onRefresh = { familyViewModel.refreshFamilies(showLoading = false) },
                    )
                    AppScreen.PROFILE -> ProfileScreen(
                        name = uiState.user?.fullName.orEmpty(),
                        email = uiState.user?.email.orEmpty(),
                        onEditClick = appViewModel::openEditNameSheet,
                        onSignOutClick = appViewModel::requestSignOut,
                    )
                    AppScreen.CREATE_FAMILY -> CreateFamilyScreen(
                        familyName = familyUiState.createFamilyName,
                        iconOptions = FamilyIconCatalog.options,
                        selectedIconId = familyUiState.selectedFamilyIconId,
                        onFamilyNameChanged = familyViewModel::onCreateFamilyNameChanged,
                        onIconSelected = familyViewModel::onCreateFamilyIconSelected,
                        onCreateFamily = familyViewModel::requestCreateFamily,
                    )
                    AppScreen.FAMILY_DETAIL -> familyUiState.currentFamilyDetail?.let { family ->
                        val familyLiveHosts = familyUiState.visibleAllFamilies.firstOrNull { it.id == family.id }?.liveHosts
                            ?: familyUiState.visibleMyFamilies.firstOrNull { it.id == family.id }?.liveHosts
                            ?: familyUiState.allFamilies.firstOrNull { it.id == family.id }?.liveHosts
                            ?: familyUiState.myFamilies.firstOrNull { it.id == family.id }?.liveHosts
                            ?: emptyList()

                        FamilyDetailScreen(
                            family = family,
                            liveHostUserIds = familyLiveHosts.map { it.userId }.toSet(),
                            joinDialogVisible = familyUiState.joinDialogVisible,
                            leaveDialogVisible = familyUiState.leaveDialogVisible,
                            joinFamilyCodeInput = familyUiState.joinFamilyCodeInput,
                            onJoinFamilyCodeChanged = familyViewModel::onJoinFamilyCodeChanged,
                            onOpenJoinDialog = familyViewModel::openJoinDialog,
                            onDismissJoinDialog = familyViewModel::dismissJoinDialog,
                            onJoinFamily = familyViewModel::joinCurrentFamily,
                            onOpenLeaveDialog = familyViewModel::openLeaveDialog,
                            onDismissLeaveDialog = familyViewModel::dismissLeaveDialog,
                            onLeaveFamily = familyViewModel::leaveCurrentFamily,
                            onOpenLivePicker = familyViewModel::openLivePicker,
                            onWatchMemberLivestream = { hostUserId, hostDisplayName ->
                                familyViewModel.openWatchLivestream(
                                    familyId = family.id,
                                    hostUserId = hostUserId,
                                    hostDisplayName = hostDisplayName,
                                )
                            },
                        )
                    } ?: PlaceholderScreen("Family detail unavailable")
                    AppScreen.AUTH -> Unit
                }

                if (familyUiState.livestreamPanelVisible) {
                    val liveFamilyId = familyUiState.livestreamFamilyId
                    val livestreamFamily = familyUiState.visibleAllFamilies.firstOrNull { it.id == liveFamilyId }
                        ?: familyUiState.visibleMyFamilies.firstOrNull { it.id == liveFamilyId }
                        ?: familyUiState.allFamilies.firstOrNull { it.id == liveFamilyId }
                        ?: familyUiState.myFamilies.firstOrNull { it.id == liveFamilyId }

                    val canControlOwnLivestream = liveFamilyId != null && (
                        familyUiState.myFamilies.any { it.id == liveFamilyId } ||
                            familyUiState.visibleMyFamilies.any { it.id == liveFamilyId } ||
                            (familyUiState.currentFamilyDetail?.id == liveFamilyId && familyUiState.currentFamilyDetail.isMember)
                        )

                    val isCurrentUserLive = liveFamilyId != null && (
                        familyUiState.myFamilies.firstOrNull { it.id == liveFamilyId }?.isCurrentUserLive == true ||
                            familyUiState.visibleMyFamilies.firstOrNull { it.id == liveFamilyId }?.isCurrentUserLive == true ||
                            familyUiState.visibleAllFamilies.firstOrNull { it.id == liveFamilyId }?.isCurrentUserLive == true ||
                            familyUiState.allFamilies.firstOrNull { it.id == liveFamilyId }?.isCurrentUserLive == true
                        )

                    LivestreamHubScreen(
                        familyName = familyUiState.livePickerFamilyName ?: livestreamFamily?.name.orEmpty(),
                        family = livestreamFamily,
                        livestreamFamilyId = liveFamilyId,
                        canControlOwnLivestream = canControlOwnLivestream,
                        isCurrentUserLive = isCurrentUserLive,
                        selectedHostId = familyUiState.livestreamSelectedHostId,
                        hosts = familyUiState.livePickerHosts,
                        cameraPermissionGranted = familyUiState.livestreamCameraPermissionGranted,
                        microphonePermissionGranted = familyUiState.livestreamMicrophonePermissionGranted,
                        livestreamAccessLoading = familyUiState.livestreamAccessLoading,
                        livestreamAccessReady = familyUiState.livestreamAccessReady,
                        livestreamAccessError = familyUiState.livestreamAccessError,
                        livestreamAccessRoomName = familyUiState.livestreamAccessRoomName,
                        livestreamAccessParticipant = familyUiState.livestreamAccessParticipant,
                        livestreamRtcState = familyUiState.livestreamRtcState,
                        livestreamRtcMessage = familyUiState.livestreamRtcMessage,
                        livestreamRemoteVideoTrack = familyUiState.livestreamRemoteVideoTrack,
                        onDismiss = familyViewModel::dismissLivePicker,
                        onSelectHost = familyViewModel::selectLivestreamHost,
                        onGrantCameraPermission = familyViewModel::grantLivestreamCameraPermission,
                        onGrantMicrophonePermission = familyViewModel::grantLivestreamMicrophonePermission,
                        onToggleMyLivestream = familyViewModel::toggleMyLivestream,
                        onRetryLivestreamAccess = familyViewModel::retryLivestreamAccess,
                        onAttachRemoteRenderer = familyViewModel::attachLivestreamRenderer,
                        onDetachRemoteRenderer = familyViewModel::detachLivestreamRenderer,
                    )
                }

                if (familyUiState.livestreamWatchPanelVisible) {
                    LivestreamWatchScreen(
                        hostDisplayName = familyUiState.livestreamWatchHostDisplayName ?: "Family member",
                        livestreamAccessLoading = familyUiState.livestreamAccessLoading,
                        livestreamAccessReady = familyUiState.livestreamAccessReady,
                        livestreamAccessError = familyUiState.livestreamAccessError,
                        livestreamAccessRoomName = familyUiState.livestreamAccessRoomName,
                        livestreamAccessParticipant = familyUiState.livestreamAccessParticipant,
                        livestreamRtcState = familyUiState.livestreamRtcState,
                        livestreamRtcMessage = familyUiState.livestreamRtcMessage,
                        livestreamRemoteVideoTrack = familyUiState.livestreamRemoteVideoTrack,
                        onDismiss = familyViewModel::dismissWatchLivestream,
                        onRetry = familyViewModel::retryWatchLivestream,
                        onAttachRemoteRenderer = familyViewModel::attachLivestreamRenderer,
                        onDetachRemoteRenderer = familyViewModel::detachLivestreamRenderer,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditNameSheet(
    editNameInput: String,
    onEditNameInputChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 46.dp, height = 4.dp)
                .background(Color(0xFFC7C5D1), RoundedCornerShape(50)),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Edit Name",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF191822),
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = editNameInput,
            onValueChange = onEditNameInputChanged,
            label = { Text("Display Name") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "This name is visible to your family members",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF5F5C6C),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                border = null,
            ) { Text("Cancel") }
            Button(
                onClick = onSave,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
            ) { Text("Save") }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun AppBottomBar(
    selectedTab: MainTab,
    isLandscape: Boolean,
    onTabClick: (MainTab) -> Unit,
) {
    Surface(
        color = AppBottomBarColor,
        tonalElevation = 1.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = if (isLandscape) 12.dp else 24.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = if (isLandscape) {
                    Modifier.widthIn(max = 520.dp).fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth()
                },
                horizontalArrangement = if (isLandscape) Arrangement.SpaceEvenly else Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppDestinations.entries.forEach { destination ->
                    val selected = destination.tab == selectedTab
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onTabClick(destination.tab) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) Color(0xFFD7E4F5) else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label,
                                tint = if (selected) Color(0xFF1E6DC5) else Color(0xFF5A5866),
                            )
                        }
                        Text(
                            text = destination.label,
                            color = Color(0xFF33313C),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

private enum class AppDestinations(
    val label: String,
    val icon: ImageVector,
    val tab: MainTab,
) {
    HOME("Home", Icons.Default.Home, MainTab.HOME),
    MAP("Map", Icons.Default.LocationOn, MainTab.MAP),
    FAMILIES("Families", Icons.Default.AccountBox, MainTab.FAMILIES),
}

@Composable
private fun PlaceholderScreen(label: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun MapFragmentContainer() {
    val context = LocalContext.current
    val fragmentManager = (context as AppCompatActivity).supportFragmentManager
    val containerId = remember { View.generateViewId() }

    AndroidView(
        factory = {
            FragmentContainerView(it).apply {
                id = containerId

                if (fragmentManager.findFragmentById(containerId) == null) {
                    fragmentManager.beginTransaction()
                        .replace(containerId, MapFragment())
                        .commit()
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}