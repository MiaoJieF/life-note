package com.local.lifebook.feature.home.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.home.domain.HomeAggregator
import com.local.lifebook.feature.home.domain.HomeAnniversaryItem
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 小组件读取数据用的 Hilt 入口，避免把 Repository 暴露到全局单例之外。 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AnniversaryWidgetEntryPoint {
    fun anniversaryRepository(): AnniversaryRepository
}

/**
 * 桌面小组件：显示最近一个纪念日及其天数。
 * 数据直接来自本地 Room，不申请网络权限，也不做后台轮询。
 */
class AnniversaryWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val item = runCatching {
            withContext(Dispatchers.IO) {
                val repository = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    AnniversaryWidgetEntryPoint::class.java,
                ).anniversaryRepository()
                HomeAggregator.nearestAnniversary(repository.anniversaries.first(), LocalDate.now())
            }
        }.getOrNull()

        provideContent { WidgetContent(item) }
    }
}

@Composable
private fun WidgetContent(item: HomeAnniversaryItem?) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BackgroundColor))
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "生活簿 · 最近纪念日",
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = ColorProvider(AccentColor),
            ),
        )
        Spacer(modifier = GlanceModifier.height(10.dp))

        if (item == null) {
            Text(
                text = "还没有纪念日",
                style = TextStyle(fontSize = 15.sp, color = ColorProvider(TextColor)),
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(
                text = "打开生活簿添加一个重要的日子",
                style = TextStyle(fontSize = 12.sp, color = ColorProvider(SecondaryColor)),
            )
        } else {
            Text(
                text = item.entity.title,
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = ColorProvider(TextColor),
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                if (item.isToday) {
                    Text(
                        text = "今天",
                        style = TextStyle(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = ColorProvider(AccentColor),
                        ),
                    )
                } else {
                    if (item.countUp) {
                        Text(
                            text = "已经 ",
                            style = TextStyle(fontSize = 13.sp, color = ColorProvider(SecondaryColor)),
                        )
                    } else {
                        Text(
                            text = "还有 ",
                            style = TextStyle(fontSize = 13.sp, color = ColorProvider(SecondaryColor)),
                        )
                    }
                    Text(
                        text = "${item.days}",
                        style = TextStyle(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = ColorProvider(AccentColor),
                        ),
                    )
                    Text(
                        text = " 天",
                        style = TextStyle(fontSize = 13.sp, color = ColorProvider(SecondaryColor)),
                    )
                }
            }
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = "${item.date.monthValue}月${item.date.dayOfMonth}日" +
                    (item.lunarText?.let { " · $it" } ?: ""),
                style = TextStyle(fontSize = 12.sp, color = ColorProvider(SecondaryColor)),
                maxLines = 1,
            )
        }
    }
}

private val BackgroundColor = Color(0xFFF6FBF8)
private val AccentColor = Color(0xFF2E6F63)
private val TextColor = Color(0xFF1E2A26)
private val SecondaryColor = Color(0xFF6B7A73)
