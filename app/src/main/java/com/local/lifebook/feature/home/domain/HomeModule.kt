package com.local.lifebook.feature.home.domain

/**
 * 今日页可自定义的模块。4.0 起纪念日与专注收进「我的」，
 * 今日页只保留待办、习惯、本月结余与最近摘录四个模块；
 * id 会持久化到设置，旧设置里的 "moments" 会被安全忽略。
 */
enum class HomeModule(
    val id: String,
    val title: String,
    val description: String,
) {
    TODO("todo", "今日待办", "今天到期与已逾期的任务"),
    HABIT("habit", "习惯打卡", "今天的打卡进度与连续天数"),
    LEDGER("ledger", "本月结余", "本月支出、收入与结余"),
    READING("reading", "最近摘录", "最近记下的一段摘录"),
    ;

    companion object {
        fun fromId(id: String): HomeModule? = entries.firstOrNull { it.id == id }
    }
}

data class HomeLayout(
    val order: List<HomeModule> = HomeModule.entries.toList(),
    val hidden: Set<HomeModule> = emptySet(),
) {
    val visibleOrder: List<HomeModule> get() = order.filter { it !in hidden }

    companion object {
        fun from(orderedIds: List<String>, hiddenIds: List<String>): HomeLayout {
            val known = orderedIds.mapNotNull(HomeModule::fromId).distinct()
            // 兼容未来新增模块：旧设置里没有的模块自动追加到末尾
            val order = known + HomeModule.entries.filter { it !in known }
            val hidden = hiddenIds.mapNotNull(HomeModule::fromId).toSet()
            return HomeLayout(order = order, hidden = hidden)
        }
    }
}