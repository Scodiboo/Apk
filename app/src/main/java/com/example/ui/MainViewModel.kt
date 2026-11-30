package com.example.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.engine.AirControlEngine
import com.example.engine.AirEngineState
import com.example.model.AirGestureType
import com.example.model.AirSettings
import com.example.model.SystemTouchAction
import com.example.service.AirCameraForegroundService
import com.example.service.AirGestureAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val engine: AirEngineState = AirEngineState(),
    val settings: AirSettings = AirSettings(),
    val hasCameraPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isAccessibilityEnabled: Boolean = false,
    val showAccessibilityDisclosure: Boolean = false,
    val showLiveCameraPreview: Boolean = false,
    val playgroundTapCount: Int = 0,
    val playgroundBookmarkActive: Boolean = false
) {
    val isFullyReady: Boolean
        get() = hasCameraPermission && isAccessibilityEnabled
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)

    private data class LocalUiFlags(
        val hasCameraPermission: Boolean = false,
        val hasNotificationPermission: Boolean = true,
        val isAccessibilitySettingsEnabled: Boolean = false,
        val showAccessibilityDisclosure: Boolean = false,
        val showLiveCameraPreview: Boolean = false,
        val playgroundTapCount: Int = 0,
        val playgroundBookmarkActive: Boolean = false
    )

    private val localFlags = MutableStateFlow(LocalUiFlags())

    val uiState: StateFlow<MainUiState> = combine(
        AirControlEngine.state,
        settingsRepo.settingsFlow,
        localFlags
    ) { engineState, settings, flags ->
        AirControlEngine.updateSettings(settings)
        MainUiState(
            engine = engineState,
            settings = settings,
            hasCameraPermission = flags.hasCameraPermission,
            hasNotificationPermission = flags.hasNotificationPermission,
            isAccessibilityEnabled = engineState.isAccessibilityConnected || flags.isAccessibilitySettingsEnabled,
            showAccessibilityDisclosure = flags.showAccessibilityDisclosure,
            showLiveCameraPreview = flags.showLiveCameraPreview,
            playgroundTapCount = flags.playgroundTapCount,
            playgroundBookmarkActive = flags.playgroundBookmarkActive
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MainUiState()
    )

    init {
        refreshPermissionsAndServices()
    }

    fun refreshPermissionsAndServices() {
        val ctx = getApplication<Application>()
        val cameraGranted = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val accessibilityEnabled = isAccessibilityServiceEnabled(ctx)
        if (accessibilityEnabled && !AirControlEngine.state.value.isAccessibilityConnected) {
            AirControlEngine.setAccessibilityConnected(true)
        }

        localFlags.update {
            it.copy(
                hasCameraPermission = cameraGranted,
                hasNotificationPermission = notifGranted,
                isAccessibilitySettingsEnabled = accessibilityEnabled
            )
        }
    }

    fun startAirControl() {
        val ctx = getApplication<Application>()
        AirCameraForegroundService.start(ctx)
    }

    fun togglePauseAirControl() {
        val ctx = getApplication<Application>()
        val paused = uiState.value.engine.isPaused
        AirCameraForegroundService.togglePause(ctx, paused)
    }

    fun stopAirControl() {
        val ctx = getApplication<Application>()
        AirCameraForegroundService.stop(ctx)
        localFlags.update { it.copy(showLiveCameraPreview = false) }
    }

    fun setShowAccessibilityDisclosure(show: Boolean) {
        localFlags.update { it.copy(showAccessibilityDisclosure = show) }
    }

    fun toggleLiveCameraPreview() {
        localFlags.update { it.copy(showLiveCameraPreview = !it.showLiveCameraPreview) }
    }

    fun incrementPlaygroundTap() {
        localFlags.update { it.copy(playgroundTapCount = it.playgroundTapCount + 1) }
    }

    fun togglePlaygroundBookmark() {
        localFlags.update { it.copy(playgroundBookmarkActive = !it.playgroundBookmarkActive) }
    }

    fun resetPlayground() {
        localFlags.update { it.copy(playgroundTapCount = 0, playgroundBookmarkActive = false) }
    }

    fun triggerManualTestAction(action: SystemTouchAction) {
        AirControlEngine.dispatchManualAction(action)
    }

    fun updateSensitivity(value: Float) = viewModelScope.launch {
        settingsRepo.updateSensitivity(value)
    }

    fun updateScrollStrength(value: Float) = viewModelScope.launch {
        settingsRepo.updateScrollStrength(value)
    }

    fun updateDwellEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.updateDwellEnabled(enabled)
    }

    fun updateDwellDurationMs(ms: Int) = viewModelScope.launch {
        settingsRepo.updateDwellDurationMs(ms)
    }

    fun updatePushTapEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.updatePushTapEnabled(enabled)
    }

    fun updateCooldownMs(ms: Int) = viewModelScope.launch {
        settingsRepo.updateCooldownMs(ms)
    }

    fun updateShowFloatingCursor(show: Boolean) = viewModelScope.launch {
        settingsRepo.updateShowFloatingCursor(show)
    }

    fun updateShowHudPill(show: Boolean) = viewModelScope.launch {
        settingsRepo.updateShowHudPill(show)
    }

    fun updateHapticFeedback(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.updateHapticFeedback(enabled)
    }

    fun updateCursorSizeScale(scale: Float) = viewModelScope.launch {
        settingsRepo.updateCursorSizeScale(scale)
    }

    fun updateGestureMapping(gesture: AirGestureType, action: SystemTouchAction) = viewModelScope.launch {
        settingsRepo.updateGestureMapping(gesture, action)
    }

    fun resetSettingsDefaults() = viewModelScope.launch {
        settingsRepo.resetDefaults()
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(context, AirGestureAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val colonSplitter = enabledServices.split(':')
        return colonSplitter.any { service ->
            val component = ComponentName.unflattenFromString(service)
            component == expectedComponent
        }
    }
}
