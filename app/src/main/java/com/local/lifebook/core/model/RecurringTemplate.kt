package com.local.lifebook.core.model

import kotlinx.serialization.Serializable

/**
 * 周期账单的流水模板，序列化为 JSON 存在 recurring_bill.templateJson 中。
 * 模板只描述「生成什么样的流水」，真正的入账动作由用户确认草稿完成。
 */
@Serializable
data class RecurringTemplate(
    val ledgerId: Long,
    val accountId: Long,
    val categoryId: Long? = null,
    val kind: TransactionKind,
    val amount: Long,
    val note: String = "",
)
