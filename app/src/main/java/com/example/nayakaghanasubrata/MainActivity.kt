package com.example.nayakaghanasubrata

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowLeft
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.nayakaghanasubrata.ui.AppScreen
import com.example.nayakaghanasubrata.ui.AppViewModel
import com.example.nayakaghanasubrata.ui.MainTab
import com.example.nayakaghanasubrata.ui.theme.Nimons360NGSTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Nimons360NGSTheme {
                Nimons360NGSApp(viewModel = viewModel)
            }
        }
    }
}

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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Text(
                            text = "Edit Name",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = uiState.editNameInput,
                            onValueChange = viewModel::onEditNameInputChanged,
                            label = { Text("Full Name") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = viewModel::closeEditNameSheet) {
                                Text("Cancel")
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Button(onClick = viewModel::saveName) {
                                Text("Save")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppScreen(
    uiState: com.example.nayakaghanasubrata.ui.UiState,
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
                            AppScreen.AUTH -> "Auth"
                        },
                    )
                },
                navigationIcon = {
                    if (!isMainTabScreen) {
                        IconButton(onClick = viewModel::backToMainFromSubScreen) {
                            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Back")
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
                    onFamilyNameChanged = viewModel::onCreateFamilyNameChanged,
                )
                AppScreen.AUTH -> Unit
            }
        }
    }
}

@Composable
private fun AuthScreen(
    loading: Boolean,
    email: String,
    password: String,
    feedbackMessage: String?,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onLoginClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Nimons360 Login",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChanged,
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChanged,
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onLoginClick,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Login")
        }
        if (!feedbackMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = feedbackMessage,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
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

@Composable
private fun ProfileScreen(
    name: String,
    email: String,
    onEditClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = onEditClick) {
                Icon(Icons.Default.Edit, contentDescription = "Edit Name")
            }
        }
        Text(text = email, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onSignOutClick, modifier = Modifier.fillMaxWidth()) {
            Text("Sign Out")
        }
    }
}

@Composable
private fun CreateFamilyScreen(
    familyName: String,
    onFamilyNameChanged: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        Text(
            text = "Create Family Form",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = familyName,
            onValueChange = onFamilyNameChanged,
            label = { Text("Family Name") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Form this screen is prepared to satisfy Header/Navbar requirement point #2 (+ button to Create Family).",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AuthPreview() {
    Nimons360NGSTheme {
        AuthScreen(
            loading = false,
            email = "",
            password = "",
            feedbackMessage = "",
            onEmailChanged = {},
            onPasswordChanged = {},
            onLoginClick = {},
        )
    }
}
