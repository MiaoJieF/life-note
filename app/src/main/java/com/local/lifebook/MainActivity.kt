package com.local.lifebook

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.Window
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
import kotlin.math.hypot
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
        // 主窗口触摸统一监听：点击抬手时补默认声音与震动，滚动/长按不触发
        window.callback = FeedbackWindowCallback(this, window.callback, pressFeedback)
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

/**
 * 包装 Window.Callback，在事件分发前识别点击：
 * 主窗口内所有按钮、卡片、列表行都会经过这里，不再依赖 Compose 事件消费顺序。
 */
private class FeedbackWindowCallback(
    context: Context,
    private val base: Window.Callback,
    private val feedback: PressFeedback,
) : Window.Callback by base {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var tapCandidate = false

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                downTime = event.eventTime
                tapCandidate = true
            }

            MotionEvent.ACTION_MOVE -> {
                if (tapCandidate) {
                    val distance = hypot(
                        (event.x - downX).toDouble(),
                        (event.y - downY).toDouble(),
                    )
                    if (distance > touchSlop) tapCandidate = false
                }
            }

            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> tapCandidate = false

            MotionEvent.ACTION_UP -> {
                if (tapCandidate && event.eventTime - downTime <= longPressTimeout) {
                    feedback.tap()
                }
                tapCandidate = false
            }
        }
        return base.dispatchTouchEvent(event)
    }
}
