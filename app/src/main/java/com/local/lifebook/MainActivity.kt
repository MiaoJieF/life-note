package com.local.lifebook

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.local.lifebook.core.designsystem.feedback.LocalPressFeedback
import com.local.lifebook.core.designsystem.feedback.PressFeedback
import com.local.lifebook.core.designsystem.theme.LifeBookTheme
import com.local.lifebook.core.reminder.NotificationChannels
import com.local.lifebook.core.reminder.NotificationSetupGuide
import com.local.lifebook.core.reminder.ReminderSetupSheet
import com.local.lifebook.core.reminder.ReminderCoordinator
import com.local.lifebook.core.reminder.ReminderSelfCheckManager
import com.local.lifebook.core.reminder.hasNotificationPermission
import com.local.lifebook.core.reminder.openAppNotificationSettings
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.home.widget.AnniversaryWidget
import com.local.lifebook.navigation.LifeBookApp
import com.local.lifebook.navigation.toStartRoute
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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

    @Inject
    lateinit var selfCheckManager: ReminderSelfCheckManager

    /** 首次授予通知权限后展示的一次性设置引导 */
    private var showNotificationSetupGuide by mutableStateOf(false)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            lifecycleScope.launch {
                settingsRepository.setNotificationsEnabled(granted)
                runCatching {
                    if (granted) {
                        // 授权后再创建高重要度渠道，尽量让系统按应用请求初始化通知类别
                        NotificationChannels.ensureAll(this@MainActivity)
                        if (NotificationSetupGuide.shouldShow(this@MainActivity)) {
                            NotificationSetupGuide.markShown(this@MainActivity)
                            showNotificationSetupGuide = true
                        }
                        reminderCoordinator.rescheduleAll()
                    } else {
                        reminderCoordinator.cancelAll()
                    }
                }
            }
        }

    private val pressFeedback by lazy { PressFeedback(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            // 冷启动首帧前先拿到设置，再决定 NavHost 的起始页；加载期间只画主题底色，
            // 避免先闪一下「今日」再把用户拽到所选启动页。
            val settingsFlow = remember {
                settingsRepository.settings.map<AppSettings, AppSettings?> { it }
            }
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
            val loaded = settings
            var promptEvaluated by remember { mutableStateOf(false) }
            var showNotificationDialog by remember { mutableStateOf(false) }

            // 首次启动（含从旧版本升级后首次启动）先展示应用内说明，再请求系统通知权限。
            LaunchedEffect(loaded) {
                val current = loaded ?: return@LaunchedEffect
                if (!promptEvaluated && !current.notificationPromptShown) {
                    promptEvaluated = true
                    if (this@MainActivity.hasNotificationPermission() || !current.notificationsEnabled) {
                        settingsRepository.setNotificationPromptShown(true)
                    } else {
                        showNotificationDialog = true
                    }
                }
            }

            if (loaded == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF7F5F0)),
                )
                return@setContent
            }
            // 只取冷启动时的启动页；之后在设置里改动不应重建当前导航栈
            val startDestination = remember { loaded.launchTab.toStartRoute() }
            SideEffect {
                pressFeedback.soundEnabled = loaded.buttonSoundEnabled
                pressFeedback.hapticEnabled = loaded.buttonHapticEnabled
            }
            LifeBookTheme(settings = loaded) {
                // 弹层、对话框内的点击由 LocalPressFeedback 手动触发
                CompositionLocalProvider(LocalPressFeedback provides pressFeedback) {
                    LifeBookApp(startDestination = startDestination)
                }
                if (showNotificationDialog) {
                    val skipNotificationPrompt: () -> Unit = {
                        showNotificationDialog = false
                        lifecycleScope.launch {
                            settingsRepository.setNotificationPromptShown(true)
                            settingsRepository.setNotificationsEnabled(false)
                            runCatching { reminderCoordinator.cancelAll() }
                        }
                        Unit
                    }
                    AlertDialog(
                        onDismissRequest = skipNotificationPrompt,
                        title = { Text("开启通知提醒") },
                        text = {
                            Text(
                                "待办、日程和纪念日到点后，需要通过系统通知提醒你。\n\n" +
                                    "点击「开启通知」并允许生活簿发送通知。开启后还需要在系统通知管理里确认「悬浮通知」和「声音」，否则提醒可能只静默显示在通知栏。",
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showNotificationDialog = false
                                    lifecycleScope.launch {
                                        settingsRepository.setNotificationPromptShown(true)
                                    }
                                    val needsRuntimePermission =
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                this@MainActivity,
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            ) != PackageManager.PERMISSION_GRANTED
                                    if (needsRuntimePermission) {
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        )
                                    } else {
                                        openAppNotificationSettings()
                                    }
                                },
                            ) {
                                Text("开启通知")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = skipNotificationPrompt) {
                                Text("暂不开启")
                            }
                        },
                    )
                }
                if (showNotificationSetupGuide) {
                    ReminderSetupSheet(
                        isFirstRun = true,
                        onDismiss = { showNotificationSetupGuide = false },
                    )
                }
            }
        }
        lifecycleScope.launch {
            // 旧版主题色已全部替换为墨白等新方案，首次启动时清掉旧序号
            settingsRepository.migrateThemePresetIfNeeded()
            val settings = settingsRepository.settings.first()
            // 先发现期间未送达的提醒，再重排（重排会刷新票据）
            runCatching { reminderCoordinator.inspectMissed() }
            selfCheckManager.evaluate()
            if (selfCheckManager.state.value.isRunning && !settings.notificationsEnabled) {
                selfCheckManager.cancel()
            }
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

    override fun onResume() {
        super.onResume()
        // 从最近任务切回时也检查自检是否已超时未送达
        runCatching { selfCheckManager.evaluate() }
    }
}

