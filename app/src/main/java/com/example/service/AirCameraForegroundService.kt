package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.MainActivity
import com.example.R
import com.example.data.SettingsRepository
import com.example.engine.AirControlEngine
import com.example.vision.AirVisionProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class AirCameraForegroundService : Service(), LifecycleOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var analysisExecutor: ExecutorService
    private val visionProcessor = AirVisionProcessor()

    private var cameraProvider: ProcessCameraProvider? = null
    private var isForegroundStarted = false
    private var isPaused = false

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        analysisExecutor = Executors.newSingleThreadExecutor()
        createNotificationChannel()

        val settingsRepo = SettingsRepository(applicationContext)
        serviceScope.launch {
            settingsRepo.settingsFlow.collectLatest { settings ->
                AirControlEngine.updateSettings(settings)
            }
        }

        serviceScope.launch {
            AirControlEngine.previewSurfaceProvider.collectLatest { provider ->
                if (!isPaused && cameraProvider != null) {
                    bindCameraUseCases(provider)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTrackingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                isPaused = true
                AirControlEngine.setPaused(true)
                unbindCamera()
                updateNotification(paused = true)
                return START_STICKY
            }
            ACTION_RESUME -> {
                isPaused = false
                AirControlEngine.setPaused(false)
                visionProcessor.reset()
                ensureForeground()
                startCamera()
                updateNotification(paused = false)
                return START_STICKY
            }
            else -> {
                isPaused = false
                ensureForeground()
                lifecycleRegistry.currentState = Lifecycle.State.STARTED
                lifecycleRegistry.currentState = Lifecycle.State.RESUMED
                AirControlEngine.setTrackingActive(active = true, paused = false)
                visionProcessor.reset()
                startCamera()
                return START_STICKY
            }
        }
    }

    private fun ensureForeground() {
        if (isForegroundStarted) return
        val notification = buildNotification(paused = isPaused)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForegroundStarted = true
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                cameraProvider = providerFuture.get()
                if (!isPaused) {
                    bindCameraUseCases(AirControlEngine.previewSurfaceProvider.value)
                }
            } catch (e: Exception) {
                AirControlEngine.setCameraError(e.localizedMessage ?: "Unable to initialize front camera")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCameraUseCases(previewProvider: Preview.SurfaceProvider?) {
        val provider = cameraProvider ?: return
        try {
            provider.unbindAll()

            val cameraSelector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            val isFront = cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analysis ->
                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        try {
                            if (!isPaused) {
                                val sample = AirVisionProcessor.extractFrameSample(
                                    imageProxy = imageProxy,
                                    mirrorHorizontally = isFront
                                )
                                val result = visionProcessor.processFrame(
                                    sample = sample,
                                    settings = AirControlEngine.settings.value
                                )
                                AirControlEngine.onVisionFrame(result)
                            }
                        } finally {
                            imageProxy.close()
                        }
                    }
                }

            val useCases = mutableListOf<UseCase>(imageAnalysis)
            if (previewProvider != null) {
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewProvider
                }
                useCases.add(preview)
            }

            provider.bindToLifecycle(
                this,
                cameraSelector,
                *useCases.toTypedArray()
            )
            AirControlEngine.setCameraError(null)
        } catch (e: Exception) {
            AirControlEngine.setCameraError(e.localizedMessage ?: "Camera binding failed")
        }
    }

    private fun unbindCamera() {
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
        }
    }

    private fun stopTrackingAndSelf() {
        isPaused = true
        unbindCamera()
        AirControlEngine.setTrackingActive(active = false, paused = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        isForegroundStarted = false
        stopSelf()
    }

    override fun onDestroy() {
        AirControlEngine.setTrackingActive(active = false, paused = false)
        unbindCamera()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        serviceScope.cancel()
        if (::analysisExecutor.isInitialized) {
            analysisExecutor.shutdownNow()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(paused: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification(paused))
    }

    private fun buildNotification(paused: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AirCameraForegroundService::class.java).apply {
                action = if (paused) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, AirCameraForegroundService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = getString(if (paused) R.string.notification_title_paused else R.string.notification_title_active)
        val body = getString(if (paused) R.string.notification_body_paused else R.string.notification_body_active)
        val toggleLabel = getString(if (paused) R.string.action_resume else R.string.action_pause)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "airtouch_tracking_channel"
        private const val NOTIFICATION_ID = 4107

        const val ACTION_START = "com.example.action.START_AIR_CONTROL"
        const val ACTION_PAUSE = "com.example.action.PAUSE_AIR_CONTROL"
        const val ACTION_RESUME = "com.example.action.RESUME_AIR_CONTROL"
        const val ACTION_STOP = "com.example.action.STOP_AIR_CONTROL"

        fun start(context: Context) {
            val intent = Intent(context, AirCameraForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun togglePause(context: Context, currentlyPaused: Boolean) {
            val intent = Intent(context, AirCameraForegroundService::class.java).apply {
                action = if (currentlyPaused) ACTION_RESUME else ACTION_PAUSE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AirCameraForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
