package com.local.lifebook

import android.app.Application
import com.local.lifebook.core.reminder.NotificationChannels
import dagger.hilt.android.HiltAndroidApp

/**
 * 全局 Application，Hilt 依赖注入的宿主。
 * 全项目不申请 INTERNET 权限，Application 中也不做任何联网初始化。
 */
@HiltAndroidApp
class LifeBookApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // 清理旧版渠道；Android 13+ 首次安装等授予通知权限后再创建提醒渠道
        NotificationChannels.migrateFromV1IfNeeded(this)
    }
}