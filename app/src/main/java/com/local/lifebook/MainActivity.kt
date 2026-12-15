package com.local.lifebook

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.local.lifebook.core.designsystem.feedback.LocalPressFeedback
import com.local.lifebook.core.designsystem.feedback.PressFeedback
import com.local.lifebook.core.designsystem.theme.LifeBookTheme
import com.local.lifebook.core.reminder.ReminderCoordinator
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.home.widget.AnniversaryWidget
import com.local.lifebook.navigation.LifeBookApp
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 单 Activity 入口：负责边到边绘制、主题设置收集与启动后的提醒/小组件同步。
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var reminderCoordinator: ReminderCoordinator

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val pressFeedback by lazy { PressFeedback(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings(),
            )
            SideEffect {
                pressFeedback.soundEnabled = settings.buttonSoundEnabled
                pressFeedback.hapticEnabled = settings.buttonHapticEnabled
            }
            LifeBookTheme(settings = settings) {
                // 弹层、对话框内的点击由 LocalPressFeedback 手动触发
                CompositionLocalProvider(LocalPressFeedback provides pressFeedback) {
                    LifeBookApp()
                }
            }
        }
        lifecycleScope.launch {
            val settings = settingsRepository.settings.first()
            if (settings.notificationsEnabled) requestNotificationPermissionIfNeeded()
            runCatching {
                // 通知关闭时撤销所有闹钟；开启时按最新数据重排
                if (settings.notificationsEnabled) {
                    reminderCoordinator.rescheduleAll()
                } else {
                    reminderCoordinator.cancelAll()
                }
                // 进程启动时同步刷新桌面小组件，保证天数与本地数据一致
                AnniversaryWidget().updateAll(applicationContext)
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

