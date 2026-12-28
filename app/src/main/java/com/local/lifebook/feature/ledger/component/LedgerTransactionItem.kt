package com.local.lifebook.feature.ledger.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.shortText
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.core.time.toLocalTimeText
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.TransactionRow

/**
 * 流水行：主标题是分类名（右侧配分类色头像），备注与账户、时间降为灰色副标题；
 * 金额使用等宽数字并保留收支语义色。记账首页与独立搜索页共用，保证主次一致。
 */
@Composable
fun LedgerTransactionItem(
    row: TransactionRow,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    includeDate: Boolean = false,
) {
    val color = if (row.categoryColor != 0) {
        Color(normalizeCategoryColor(row.categoryColor))
    } else {
        categoryColorOf(null, row.entity.categoryId ?: 0L)
    }
    val subtitle = buildList {
        if (row.entity.note.isNotBlank()) add(row.entity.note)
        add(row.accountName)
        val date = row.entity.occurredAt.toLocalDate()
        add(
            if (includeDate) {
                "${date.shortText()} ${row.entity.occurredAt.toLocalTimeText()}"
            } else {
                row.entity.occurredAt.toLocalTimeText()
            },
        )
    }.joinToString(" · ")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryAvatar(name = row.categoryName, color = color)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = row.categoryName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val isExpense = row.entity.kind == TransactionKind.EXPENSE
        Text(
            text = (if (isExpense) "-" else "+") + MoneyFormatter.format(row.entity.amount),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = if (isExpense) LedgerColors.Expense else LedgerColors.Income,
            maxLines = 1,
        )
    }
}