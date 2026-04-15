package com.example.nayakaghanasubrata.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.nayakaghanasubrata.feature.auth.presentation.AuthScreen
import com.example.nayakaghanasubrata.feature.family.presentation.CreateFamilyScreen
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyDetailScreen
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyIconCatalog
import com.example.nayakaghanasubrata.feature.profile.presentation.ProfileScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Nimons360NGSApp(viewModel: AppViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeError()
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
                    onEmailChanged = viewModel::onEmailChanged,
                    onPasswordChanged = viewModel::onPasswordChanged,
                    onLoginClick = viewModel::login,
                )
            } else {
                MainAppScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                )
            }

            if (uiState.loading) {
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
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text("No Internet") },
                    text = { Text("Your device is currently offline. Reconnect to use API features.") },
                    confirmButton = {},
                )
            }

            if (uiState.editNameSheetVisible) {
                ModalBottomSheet(onDismissRequest = viewModel::closeEditNameSheet) {
                    EditNameSheet(
                        editNameInput = uiState.editNameInput,
                        onEditNameInputChanged = viewModel::onEditNameInputChanged,
                        onDismiss = viewModel::closeEditNameSheet,
                        onSave = viewModel::saveName,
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
    viewModel: AppViewModel,
) {
    val isMainTabScreen = uiState.screen in setOf(
        AppScreen.HOME,
        AppScreen.MAP,
        AppScreen.FAMILIES,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (uiState.screen) {
                            AppScreen.HOME -> "Home"
                            AppScreen.MAP -> "Map"
                            AppScreen.FAMILIES -> "Families"
                            AppScreen.PROFILE -> "Profile"
                            AppScreen.CREATE_FAMILY -> "Create Family"
                            AppScreen.FAMILY_DETAIL -> uiState.currentFamilyDetail?.name ?: "Family Detail"
                            AppScreen.AUTH -> "Auth"
                        },
                    )
                },
                navigationIcon = {
                    if (!isMainTabScreen) {
                        IconButton(onClick = viewModel::backToMainFromSubScreen) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (isMainTabScreen) {
                        Text(
                            text = uiState.networkStatus.type.name,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                        IconButton(onClick = viewModel::openProfile) {
                            val initial = uiState.user?.fullName?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(initial)
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            if (isMainTabScreen) {
                BottomAppBar(
                    actions = {
                        AppDestinations.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = destination.tab == uiState.selectedTab,
                                onClick = { viewModel.selectTab(destination.tab) },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = destination.label,
                                    )
                                },
                                label = { Text(destination.label) },
                            )
                        }
                    },
                    floatingActionButton = {
                        FloatingActionButton(onClick = viewModel::openCreateFamily) {
                            Icon(Icons.Default.Favorite, contentDescription = "Create Family")
                        }
                    },
                    containerColor = BottomAppBarDefaults.containerColor,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            when (uiState.screen) {
                AppScreen.HOME -> PlaceholderScreen("Home screen")
                AppScreen.MAP -> PlaceholderScreen("Map screen")
                AppScreen.FAMILIES -> PlaceholderScreen("Families screen")
                AppScreen.PROFILE -> ProfileScreen(
                    name = uiState.user?.fullName.orEmpty(),
                    email = uiState.user?.email.orEmpty(),
                    onEditClick = viewModel::openEditNameSheet,
                    onSignOutClick = viewModel::logout,
                )
                AppScreen.CREATE_FAMILY -> CreateFamilyScreen(
                    familyName = uiState.createFamilyName,
                    iconOptions = FamilyIconCatalog.options,
                    selectedIconId = uiState.selectedFamilyIconId,
                    onFamilyNameChanged = viewModel::onCreateFamilyNameChanged,
                    onIconSelected = viewModel::onCreateFamilyIconSelected,
                    onCreateFamily = viewModel::createFamily,
                )
                AppScreen.FAMILY_DETAIL -> uiState.currentFamilyDetail?.let { family ->
                    FamilyDetailScreen(family = family)
                } ?: PlaceholderScreen("Family detail unavailable")
                AppScreen.AUTH -> Unit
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
            .padding(16.dp),
    ) {
        Text(
            text = "Edit Name",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = editNameInput,
            onValueChange = onEditNameInputChanged,
            label = { Text("Full Name") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.size(8.dp))
            Button(onClick = onSave) {
                Text("Save")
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
    MAP("Map", Icons.Default.Favorite, MainTab.MAP),
    FAMILIES("Families", Icons.Default.AccountBox, MainTab.FAMILIES),
}

@Composable
private fun PlaceholderScreen(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
    )
}
