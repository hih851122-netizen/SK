package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.example.system.DeviceControlManager
import com.example.ui.components.SkAiBackground
import com.example.ui.navigation.SkAiRoute
import com.example.ui.screens.AgentScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryMemoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ResearchScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.VisionScreen
import com.example.ui.screens.WritingCodingScreen
import com.example.ui.theme.MidnightNavy
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private data class BottomNavTab(
    val route: SkAiRoute,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun SkAiApp() {
    val authUser by AuthRepository.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )

    val user = authUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    key(user.uid) {
        val context = LocalContext.current
        val vm: SkAiViewModel = viewModel(
            key = user.uid,
            factory = SkAiViewModel.provideFactory(context, user.uid)
        )
        AuthenticatedSkAiShell(viewModel = vm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedSkAiShell(viewModel: SkAiViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val pendingVoiceAction by viewModel.pendingVoiceAction.collectAsStateWithLifecycle()

    val profile = (profileState as? DataState.Success)?.data ?: UserProfile()

    if (isLocked) {
        AppLockScreen(
            ownerName = profile.ownerName,
            pinEnabled = profile.pinEnabled,
            biometricEnabled = profile.biometricEnabled,
            onVerifyPin = { pin -> viewModel.verifyPinAndUnlock(pin) },
            onBiometricUnlocked = { viewModel.unlockApp() }
        )
        return
    }

    LaunchedEffect(pendingVoiceAction) {
        val action = pendingVoiceAction ?: return@LaunchedEffect
        when (action.action) {
            "NAVIGATE_CAMERA" -> navController.navigate(SkAiRoute.Vision)
            "NAVIGATE_CHAT" -> navController.navigate(SkAiRoute.Chat())
            "NAVIGATE_TASKS" -> navController.navigate(SkAiRoute.Tasks)
            "OPEN_WIFI" -> DeviceControlManager.openWifiSettings(context)
            "OPEN_BLUETOOTH" -> DeviceControlManager.openBluetoothSettings(context)
            "DIAL_QUERY" -> DeviceControlManager.openDialer(context, action.parameter)
            "SET_ALARM" -> {
                val parts = action.parameter.split(":")
                val hour = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 7
                val min = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
                DeviceControlManager.scheduleAlarm(context, hour, min, "SK AI Voice Alarm")
            }
        }
        viewModel.consumePendingVoiceAction()
    }

    val tabs = listOf(
        BottomNavTab(SkAiRoute.Home, R.string.nav_home, Icons.Filled.Home, "nav_home"),
        BottomNavTab(SkAiRoute.Chat(), R.string.nav_chat, Icons.AutoMirrored.Filled.Chat, "nav_chat"),
        BottomNavTab(SkAiRoute.Vision, R.string.nav_vision, Icons.Filled.CameraAlt, "nav_vision"),
        BottomNavTab(SkAiRoute.HistoryMemory, R.string.nav_history, Icons.Filled.History, "nav_history"),
        BottomNavTab(SkAiRoute.Settings, R.string.nav_settings, Icons.Filled.Settings, "nav_settings")
    )

    val isTopLevelTab = currentDest == null ||
        currentDest.hasRoute<SkAiRoute.Home>() ||
        currentDest.hasRoute<SkAiRoute.Chat>() ||
        currentDest.hasRoute<SkAiRoute.Vision>() ||
        currentDest.hasRoute<SkAiRoute.HistoryMemory>() ||
        currentDest.hasRoute<SkAiRoute.Settings>()

    val secondaryTitle = when {
        currentDest?.hasRoute<SkAiRoute.Studio>() == true -> "Image & Content Studio"
        currentDest?.hasRoute<SkAiRoute.WritingCoding>() == true -> "Writing & Coding Studio"
        currentDest?.hasRoute<SkAiRoute.Study>() == true -> "Study Mode"
        currentDest?.hasRoute<SkAiRoute.Tasks>() == true -> "Secretary & Tasks"
        currentDest?.hasRoute<SkAiRoute.Research>() == true -> "Web Research"
        currentDest?.hasRoute<SkAiRoute.Agent>() == true -> "Autonomous Agent"
        currentDest?.hasRoute<SkAiRoute.ToolsHub>() == true -> "Files, Business & Calls"
        currentDest?.hasRoute<SkAiRoute.Security>() == true -> "Security & Matrix"
        else -> stringResource(R.string.app_name)
    }

    fun navigateTopTab(route: SkAiRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        SkAiBackground {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    if (!isTopLevelTab) {
                        TopAppBar(
                            title = { Text(secondaryTitle, style = MaterialTheme.typography.titleLarge) },
                            navigationIcon = {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("top_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MidnightNavy.copy(alpha = 0.72f)
                            )
                        )
                    }
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MidnightNavy.copy(alpha = 0.94f),
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            tabs.forEach { tab ->
                                val selected = when (tab.route) {
                                    is SkAiRoute.Home -> currentDest?.hasRoute<SkAiRoute.Home>() == true
                                    is SkAiRoute.Chat -> currentDest?.hasRoute<SkAiRoute.Chat>() == true
                                    is SkAiRoute.Vision -> currentDest?.hasRoute<SkAiRoute.Vision>() == true
                                    is SkAiRoute.HistoryMemory -> currentDest?.hasRoute<SkAiRoute.HistoryMemory>() == true
                                    is SkAiRoute.Settings -> currentDest?.hasRoute<SkAiRoute.Settings>() == true
                                    else -> false
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(containerColor = MidnightNavy.copy(alpha = 0.88f)) {
                            tabs.forEach { tab ->
                                val selected = when (tab.route) {
                                    is SkAiRoute.Home -> currentDest?.hasRoute<SkAiRoute.Home>() == true
                                    is SkAiRoute.Chat -> currentDest?.hasRoute<SkAiRoute.Chat>() == true
                                    is SkAiRoute.Vision -> currentDest?.hasRoute<SkAiRoute.Vision>() == true
                                    is SkAiRoute.HistoryMemory -> currentDest?.hasRoute<SkAiRoute.HistoryMemory>() == true
                                    is SkAiRoute.Settings -> currentDest?.hasRoute<SkAiRoute.Settings>() == true
                                    else -> false
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("${tab.testTag}_rail")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = SkAiRoute.Home,
                        modifier = Modifier.weight(1f).fillMaxSize()
                    ) {
                        composable<SkAiRoute.Home> {
                            HomeScreen(
                                viewModel = viewModel,
                                onOpenChat = { navigateTopTab(SkAiRoute.Chat()) },
                                onOpenVision = { navigateTopTab(SkAiRoute.Vision) },
                                onOpenStudio = { navController.navigate(SkAiRoute.Studio) },
                                onOpenWritingCoding = { tab -> navController.navigate(SkAiRoute.WritingCoding(tab)) },
                                onOpenTasks = { navController.navigate(SkAiRoute.Tasks) },
                                onOpenHistory = { navigateTopTab(SkAiRoute.HistoryMemory) },
                                onOpenStudy = { navController.navigate(SkAiRoute.Study) },
                                onOpenResearch = { navController.navigate(SkAiRoute.Research) },
                                onOpenAgent = { navController.navigate(SkAiRoute.Agent) },
                                onOpenTools = { tab -> navController.navigate(SkAiRoute.ToolsHub(tab)) },
                                onOpenSecurity = { navController.navigate(SkAiRoute.Security) }
                            )
                        }
                        composable<SkAiRoute.Chat> { entry ->
                            val args = entry.toRoute<SkAiRoute.Chat>()
                            LaunchedEffect(args.conversationId) {
                                if (!args.conversationId.isNullOrBlank()) {
                                    viewModel.selectConversation(args.conversationId)
                                }
                            }
                            ChatScreen(viewModel = viewModel)
                        }
                        composable<SkAiRoute.Vision> {
                            VisionScreen(viewModel = viewModel)
                        }
                        composable<SkAiRoute.HistoryMemory> {
                            HistoryMemoryScreen(
                                viewModel = viewModel,
                                onOpenConversation = { convId ->
                                    viewModel.selectConversation(convId)
                                    navController.navigate(SkAiRoute.Chat(convId))
                                }
                            )
                        }
                        composable<SkAiRoute.Settings> {
                            SettingsScreen(
                                viewModel = viewModel,
                                onOpenSecurity = { navController.navigate(SkAiRoute.Security) }
                            )
                        }
                        composable<SkAiRoute.Studio> {
                            StudioScreen(viewModel = viewModel)
                        }
                        composable<SkAiRoute.WritingCoding> { entry ->
                            val args = entry.toRoute<SkAiRoute.WritingCoding>()
                            WritingCodingScreen(viewModel = viewModel, initialTab = args.initialTab)
                        }
                        composable<SkAiRoute.Study> {
                            StudyScreen(viewModel = viewModel)
                        }
                        composable<SkAiRoute.Tasks> {
                            TasksScreen(viewModel = viewModel)
                        }
                        composable<SkAiRoute.Research> {
                            ResearchScreen(viewModel = viewModel)
                        }
                        composable<SkAiRoute.Agent> {
                            AgentScreen(viewModel = viewModel)
                        }
                        composable<SkAiRoute.ToolsHub> { entry ->
                            val args = entry.toRoute<SkAiRoute.ToolsHub>()
                            ToolsHubScreen(viewModel = viewModel, initialTab = args.initialTab)
                        }
                        composable<SkAiRoute.Security> {
                            SecurityScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}
