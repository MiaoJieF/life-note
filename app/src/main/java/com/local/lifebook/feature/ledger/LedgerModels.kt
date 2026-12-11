package com.local.lifebook.feature.ledger

import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.TransactionKind

/** 列表中的一条流水：已把分类名、分类色、账户名解析好，UI 不再查库。 */
data class TransactionRow(
    val entity: TransactionEntity,
    val categoryName: String,
    val categoryColor: Int,
    val accountName: String,
)

/** 快捷记账面板产出的新流水（尚未落库）。 */
data class NewTransaction(
    val kind: TransactionKind,
    val amount: Long,
    val categoryId: Long?,
    val accountId: Long,
    val occurredAt: Long,
    val note: String,
)
