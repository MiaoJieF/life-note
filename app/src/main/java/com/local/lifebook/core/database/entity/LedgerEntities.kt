package com.local.lifebook.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.local.lifebook.core.model.AccountType
import com.local.lifebook.core.model.BudgetPeriod
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.TransactionKind
import kotlinx.serialization.Serializable

/**
 * 记账相关实体。金额一律用 Long 存「分」，时间一律用 epochMillis。
 */

@Serializable
@Entity(tableName = "ledger")
data class LedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String = "",
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(tableName = "account")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    val icon: String = "",
    /** 初始余额（分），账户余额 = 初始余额 + 流水汇总 */
    val initialBalance: Long = 0L,
    /** 归档后不再出现在记账选择列表，但历史流水全部保留 */
    val isArchived: Boolean = false,
)

@Serializable
@Entity(
    tableName = "category",
    indices = [Index("parentId"), Index("kind")],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: TransactionKind,
    /** 二级分类指向父分类；为空表示一级分类 */
    val parentId: Long? = null,
    val icon: String = "",
    /** ARGB 颜色值，由用户在分类上自定义，不属于主题色 */
    val color: Int = 0,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(
    tableName = "transactions",
    indices = [Index("occurredAt"), Index("categoryId"), Index("accountId"), Index("ledgerId")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ledgerId: Long,
    val accountId: Long,
    val categoryId: Long? = null,
    val kind: TransactionKind,
    /** 金额（分），永远为正数，方向由 kind 决定 */
    val amount: Long,
    val occurredAt: Long,
    val note: String = "",
    val imagePaths: List<String> = emptyList(),
    /** 草稿：由周期账单自动生成，需要用户确认后才计入余额与统计 */
    val isDraft: Boolean = false,
)

@Serializable
@Entity(
    tableName = "budget",
    indices = [Index("ledgerId"), Index("categoryId")],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ledgerId: Long,
    /** 为空表示账本总预算，否则为该分类的预算 */
    val categoryId: Long? = null,
    val period: BudgetPeriod,
    val amount: Long,
    /** 达到该百分比时提醒一次，默认 80% */
    val alertThreshold: Int = 80,
)

@Serializable
@Entity(tableName = "recurring_bill")
data class RecurringBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 账单模板（账户/分类/金额等），JSON 字符串 */
    val templateJson: String,
    val nextAt: Long,
    val rule: RepeatRule,
)
