package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.ControlDashboardScreen
import com.example.ui.screens.GesturesPlaygroundScreen
import com.example.ui.screens.TuningSettingsScreen
import com.example.ui.theme.AirTouchTheme
import kotlinx.coroutines.launch

const val ROUTE_CONTROL = "control"
const val ROUTE_GESTURES = "gestures"
const val ROUTE_TUNING = "tuning"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AirTouchTheme {
                AirTouchRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AirTouchRoot(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndServices()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionsAndServices()
        viewModel.startAirControl()
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionsAndServices()
        if (!granted) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Camera permission is needed to detect hand gestures in the air.")
            }
        }
    }

    val launchAirEngine: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.hasNotificationPermission) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startAirControl()
        }
    }

    val tabs = remember {
        listOf(
            NavTab(
                route = ROUTE_CONTROL,
                label = "Control",
                selectedIcon = Icons.Rounded.PanTool,
                unselectedIcon = Icons.Outlined.PanTool,
                testTag = "nav_control"
            ),
            NavTab(
                route = ROUTE_GESTURES,
                label = "Gestures",
                selectedIcon = Icons.Rounded.TouchApp,
                unselectedIcon = Icons.Outlined.TouchApp,
                testTag = "nav_gestures"
            ),
            NavTab(
                route = ROUTE_TUNING,
                label = "Tuning",
                selectedIcon = Icons.Rounded.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_tuning"
            )
        )
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "AirTouch",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = if (uiState.engine.isTrackingActive && !uiState.engine.isPaused) "LIVE" else "AIR ENGINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.engine.isTrackingActive && !uiState.engine.isPaused) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    windowInsets = WindowInsets.statusBars
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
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
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.padding(top = 12.dp))
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_CONTROL,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        composable(ROUTE_CONTROL) {
                            ControlDashboardScreen(
                                uiState = uiState,
                                onRequestCameraPermission = {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                onOpenAccessibilityDisclosure = {
                                    viewModel.setShowAccessibilityDisclosure(true)
                                },
                                onStartAirControl = launchAirEngine,
                                onTogglePause = viewModel::togglePauseAirControl,
                                onStopAirControl = viewModel::stopAirControl,
                                onToggleLivePreview = viewModel::toggleLiveCameraPreview,
                                onNavigateToPlayground = { navigateToTab(ROUTE_GESTURES) }
                            )
                        }

                        composable(ROUTE_GESTURES) {
                            GesturesPlaygroundScreen(
                                uiState = uiState,
                                onUpdateMapping = viewModel::updateGestureMapping,
                                onManualTestAction = viewModel::triggerManualTestAction,
                                onPlaygroundTap = viewModel::incrementPlaygroundTap,
                                onPlaygroundBookmark = viewModel::togglePlaygroundBookmark,
                                onPlaygroundReset = viewModel::resetPlayground,
                                onOpenAccessibilityDisclosure = {
                                    viewModel.setShowAccessibilityDisclosure(true)
                                }
                            )
                        }

                        composable(ROUTE_TUNING) {
                            TuningSettingsScreen(
                                uiState = uiState,
                                onSensitivityChange = viewModel::updateSensitivity,
                                onScrollStrengthChange = viewModel::updateScrollStrength,
                                onCooldownChange = viewModel::updateCooldownMs,
                                onDwellEnabledChange = viewModel::updateDwellEnabled,
                                onDwellDurationChange = viewModel::updateDwellDurationMs,
                                onPushTapEnabledChange = viewModel::updatePushTapEnabled,
                                onShowCursorChange = viewModel::updateShowFloatingCursor,
                                onCursorScaleChange = viewModel::updateCursorSizeScale,
                                onShowHudPillChange = viewModel::updateShowHudPill,
                                onHapticChange = viewModel::updateHapticFeedback,
                                onResetDefaults = viewModel::resetSettingsDefaults
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowAccessibilityDisclosure(false) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AccessibilityNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Enable Touch Gesture Engine",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "AirTouch uses Android's Accessibility Service exclusively to perform your hands-free scrolls, screen taps, Back, Home, and Recent Apps gestures across apps.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Screen content reading is disabled (canRetrieveWindowContent = false).\n• Find \"AirTouch Gesture Engine\" in Accessibility Settings and turn it ON.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setShowAccessibilityDisclosure(false)
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        }
                    },
                    modifier = Modifier.testTag("confirm_accessibility_settings_button")
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.setShowAccessibilityDisclosure(false) },
                    modifier = Modifier.testTag("dismiss_accessibility_dialog_button")
                ) {
                    Text("Not Now")
                }
            }
        )
    }
}
