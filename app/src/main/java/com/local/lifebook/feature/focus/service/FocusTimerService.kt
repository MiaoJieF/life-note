package com.local.lifebook.feature.focus.service

import android.Manifest
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.local.lifebook.feature.focus.domain.FocusStatus
import com.local.lifebook.feature.focus.notification.FocusNotifications
import com.local.lifebook.feature.focus.timer.FocusTimerController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 专注前台服务：常驻通知 + 每秒刷新剩余时间。
 * 计时本身由单调时钟推算，服务短暂被挂起不会造成累计误差。
 */
@AndroidEntryPoint
class FocusTimerService : Service() {

    @Inject
    lateinit var controller: FocusTimerController

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        FocusNotifications.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        FocusNotifications.ensureChannels(this)
        when (intent?.action) {
            FocusNotifications.ACTION_TOGGLE -> when (controller.state.value.status) {
                FocusStatus.RUNNING -> controller.pause()
                FocusStatus.PAUSED -> controller.resume()
                FocusStatus.IDLE -> Unit
            }

            FocusNotifications.ACTION_ABANDON -> {
                controller.abandon()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val state = controller.state.value
        if (state.status == FocusStatus.IDLE) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(
            FocusNotifications.ONGOING_ID,
            FocusNotifications.buildOngoing(this, state),
        )
        startTicking()
        return START_STICKY
    }

    private fun startTicking() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (isActive) {
                controller.tick()
                val state = controller.state.value
                if (state.status == FocusStatus.IDLE) {
                    ServiceCompat.stopForeground(this@FocusTimerService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        this@FocusTimerService,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    runCatching {
                        NotificationManagerCompat.from(this@FocusTimerService).notify(
                            FocusNotifications.ONGOING_ID,
                            FocusNotifications.buildOngoing(this@FocusTimerService, state),
                        )
                    }
                }
                delay(1_000L)
            }
        }
    }

    override fun onDestroy() {
        tickJob?.cancel()
        controller.onServiceDestroyed()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
