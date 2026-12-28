package com.local.lifebook.core.reminder

import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 进程内保存「期间未送达」的提醒，供今日页展示一次；用户点「知道了」后清空。 */
@Singleton
class MissedReminderNotice @Inject constructor() {

    private val _missed = MutableStateFlow<List<ReminderTicket>>(emptyList())
    val missed: StateFlow<List<ReminderTicket>> = _missed.asStateFlow()

    fun report(tickets: List<ReminderTicket>) {
        if (tickets.isNotEmpty()) _missed.value = tickets
    }

    fun dismiss() {
        _missed.value = emptyList()
    }
}