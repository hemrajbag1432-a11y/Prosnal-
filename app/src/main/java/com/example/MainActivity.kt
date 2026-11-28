package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.MessageSender
import com.example.platform.BabyAssistantService
import com.example.platform.NotificationChannels
import com.example.ui.MainViewModel
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HudVoiceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.CardHudSurface
import com.example.ui.theme.DeepHudSurface
import com.example.ui.theme.ElevatedHudSurface
import com.example.ui.theme.IceCyan
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SoftSteelText
import com.example.ui.theme.BabyAiTheme

sealed class BabyRoute(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Hud : BabyRoute("hud", R.string.nav_hud, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
    data object Chat : BabyRoute("chat", R.string.nav_chat, Icons.Filled.Forum, Icons.Outlined.Forum)
    data object Tools : BabyRoute("tools", R.string.nav_tools, Icons.Filled.Tune, Icons.Outlined.Tune)
    data object Settings : BabyRoute("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationChannels.ensureCreated(this)

        if (intent?.getBooleanExtra(BabyAssistantService.EXTRA_START_VOICE, false) == true) {
            viewModel.toggleListening()
        }

        setContent {
            BabyAiTheme {
                BabyAiApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(BabyAssistantService.EXTRA_START_VOICE, false)) {
            viewModel.toggleListening()
        }
    }
}

@Composable
private fun BabyAiApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val flashlightOn by viewModel.flashlightOn.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val routes = remember { listOf(BabyRoute.Hud, BabyRoute.Chat, BabyRoute.Tools, BabyRoute.Settings) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val navigateTo: (BabyRoute) -> Unit = { target ->
        navController.navigate(target.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(ObsidianVoid, DeepHudSurface, ObsidianVoid)
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = CardHudSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        routes.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan,
                                    indicatorColor = ElevatedHudSurface,
                                    unselectedIconColor = SoftSteelText,
                                    unselectedTextColor = SoftSteelText
                                ),
                                modifier = Modifier.testTag("nav_${item.route}")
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
                if (useNavigationRail) {
                    NavigationRail(containerColor = CardHudSurface) {
                        routes.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan,
                                    indicatorColor = ElevatedHudSurface,
                                    unselectedIconColor = SoftSteelText,
                                    unselectedTextColor = SoftSteelText
                                ),
                                modifier = Modifier.testTag("rail_${item.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = BabyRoute.Hud.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(BabyRoute.Hud.route) {
                        HudVoiceScreen(
                            coreState = coreState,
                            settings = settings,
                            permissionStatus = permissionStatus,
                            latestAssistantMessage = messages.lastOrNull { it.sender == MessageSender.ASSISTANT },
                            isOnline = isOnline,
                            isLiveFirebaseConnected = viewModel.isLiveFirebaseConnected,
                            onToggleListening = viewModel::toggleListening,
                            onStopListening = viewModel::stopListening,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onToggleMute = viewModel::toggleMute,
                            onVolumeChange = viewModel::setVoiceVolume,
                            onQuickPrompt = { prompt ->
                                viewModel.sendMessage(prompt)
                            },
                            onConfirmAction = viewModel::executeAction,
                            onOpenChat = { navigateTo(BabyRoute.Chat) },
                            onPermissionUpdated = viewModel::refreshDeviceState
                        )
                    }
                    composable(BabyRoute.Chat.route) {
                        ChatScreen(
                            messages = messages,
                            coreState = coreState,
                            permissionStatus = permissionStatus,
                            isLiveFirebaseConnected = viewModel.isLiveFirebaseConnected,
                            onSendMessage = viewModel::sendMessage,
                            onToggleListening = viewModel::toggleListening,
                            onSpeakMessage = { msg -> viewModel.speakMessage(msg.text, msg.language) },
                            onRetryLast = viewModel::retryLastPrompt,
                            onConfirmAction = viewModel::executeAction,
                            onDismissAction = viewModel::dismissAction,
                            onClearSession = viewModel::clearSession,
                            onPermissionUpdated = viewModel::refreshDeviceState
                        )
                    }
                    composable(BabyRoute.Tools.route) {
                        ToolsScreen(
                            weatherState = weatherState,
                            defaultCity = settings.defaultWeatherCity,
                            reminders = reminders,
                            notifications = notifications,
                            installedApps = installedApps,
                            permissionStatus = permissionStatus,
                            flashlightOn = flashlightOn,
                            onRefreshWeatherCity = viewModel::refreshWeather,
                            onRefreshWeatherLocation = viewModel::refreshWeatherFromLocation,
                            onAddReminder = viewModel::addReminder,
                            onToggleReminder = viewModel::toggleReminderCompleted,
                            onDeleteReminder = viewModel::deleteReminder,
                            onSendReply = viewModel::sendNotificationQuickReply,
                            onToggleFlashlight = viewModel::toggleFlashlightManual,
                            onOpenSetting = viewModel::openSetting,
                            onLaunchApp = viewModel::launchApp,
                            onPermissionUpdated = viewModel::refreshDeviceState
                        )
                    }
                    composable(BabyRoute.Settings.route) {
                        SettingsScreen(
                            settings = settings,
                            permissionStatus = permissionStatus,
                            isLiveFirebaseConnected = viewModel.isLiveFirebaseConnected,
                            onSelectLanguage = viewModel::setLanguage,
                            onToggleAutoSpeak = viewModel::setAutoSpeak,
                            onToggleMute = viewModel::toggleMute,
                            onVolumeChange = viewModel::setVoiceVolume,
                            onSpeechRateChange = viewModel::setSpeechRate,
                            onToggleBackgroundStandby = viewModel::setBackgroundStandby,
                            onOpenSetting = viewModel::openSetting,
                            onPermissionUpdated = viewModel::refreshDeviceState
                        )
                    }
                }
            }
        }
    }
}
