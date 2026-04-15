package com.example.nayakaghanasubrata.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.nayakaghanasubrata.feature.auth.presentation.AuthScreen
import com.example.nayakaghanasubrata.feature.family.presentation.CreateFamilyScreen
import com.example.nayakaghanasubrata.feature.profile.presentation.ProfileScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Nimons360NGSApp(viewModel: AppViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var signOutDialogVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeError()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(hostState = snackbarHostState) }) { rootPadding ->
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
                    onRequestSignOut = { signOutDialogVisible = true },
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

            if (signOutDialogVisible) {
                SignOutDialog(
                    onDismiss = { signOutDialogVisible = false },
                    onConfirm = {
                        signOutDialogVisible = false
                        viewModel.logout()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppScreen(
    uiState: UiState,
    viewModel: AppViewModel,
    onRequestSignOut: () -> Unit,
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
                            AppScreen.HOME -> "Nimons360"
                            AppScreen.MAP -> "Map"
                            AppScreen.FAMILIES -> "Families"
                            AppScreen.PROFILE -> "Profile"
                            AppScreen.CREATE_FAMILY -> "Create Family"
                            AppScreen.AUTH -> "Auth"
                        },
                        color = Color(0xFF1E1D26),
                        fontWeight = FontWeight.Bold,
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
                        IconButton(onClick = viewModel::openProfile) {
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
                    containerColor = Color(0xFFF8F7FA),
                    titleContentColor = Color(0xFF1E1D26),
                ),
            )
        },
        bottomBar = {
            if (isMainTabScreen) {
                AppBottomBar(
                    selectedTab = uiState.selectedTab,
                    onTabClick = viewModel::selectTab,
                )
            }
        },
        floatingActionButton = {
            if (isMainTabScreen) {
                FloatingActionButton(
                    onClick = viewModel::openCreateFamily,
                    shape = RoundedCornerShape(18.dp),
                    containerColor = Color(0xFFD7E4F5),
                    contentColor = Color(0xFF1E6DC5),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create Family")
                }
            }
        },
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
                    AppScreen.HOME -> EmptyHomeScreen()
                    AppScreen.MAP -> PlaceholderScreen("Map screen")
                    AppScreen.FAMILIES -> PlaceholderScreen("Families screen")
                    AppScreen.PROFILE -> ProfileScreen(
                        name = uiState.user?.fullName.orEmpty(),
                        email = uiState.user?.email.orEmpty(),
                        onEditClick = viewModel::openEditNameSheet,
                        onSignOutClick = onRequestSignOut,
                    )
                    AppScreen.CREATE_FAMILY -> CreateFamilyScreen(
                        familyName = uiState.createFamilyName,
                        onFamilyNameChanged = viewModel::onCreateFamilyNameChanged,
                    )
                    AppScreen.AUTH -> Unit
                }
            }
        }
    }
}

// TODO Pindahin ke Profile (?)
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

// TODO Pindahin ke Profile (?)
@Composable
private fun SignOutDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(Color(0xFFF7DDE0), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = Color(0xFFD01624),
                )
            }
        },
        title = {
            Text(
                text = "Sign Out",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = "Are you sure you want to sign out?",
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(24.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD01624),
                    contentColor = Color.White,
                ),
            ) {
                Text("Sign Out")
            }
        },
        containerColor = Color(0xFFF6F4F8),
    )
}

@Composable
private fun AppBottomBar(
    selectedTab: MainTab,
    onTabClick: (MainTab) -> Unit,
) {
    Surface(
        color = Color(0xFFF2F1F6),
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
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

@Composable
private fun EmptyHomeScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF2F1F6)),
    ) {
        // Tolong diimplement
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
