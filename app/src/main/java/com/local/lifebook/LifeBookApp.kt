package com.local.lifebook

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * 全局 Application，Hilt 依赖注入的宿主。
 * 全项目不申请 INTERNET 权限，Application 中也不做任何联网初始化。
 */
@HiltAndroidApp
class LifeBookApp : Application()
