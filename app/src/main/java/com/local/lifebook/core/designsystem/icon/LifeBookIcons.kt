package com.local.lifebook.core.designsystem.icon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 应用内可选的图标集合：统一使用 Material Rounded 线性图标 + 主题色着色，
 * 替代各页面不一致的彩色 emoji。已保存的旧 emoji 通过 legacy 字段兼容映射，无需迁移数据库。
 */
data class IconChoice(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val legacy: List<String> = emptyList(),
) {
    fun matches(raw: String): Boolean {
        val normalized = raw.trim().removeVariationSelector()
        return normalized == key || legacy.any { it.removeVariationSelector() == normalized }
    }
}

private fun String.removeVariationSelector(): String = replace("\uFE0F", "").replace("\uFE0E", "")

object LifeBookIcons {

    val habitChoices: List<IconChoice> = listOf(
        IconChoice("run", "跑步", Icons.Rounded.DirectionsRun, listOf("🏃")),
        IconChoice("water", "喝水", Icons.Rounded.WaterDrop, listOf("💧")),
        IconChoice("read", "阅读", Icons.AutoMirrored.Rounded.MenuBook, listOf("📖")),
        IconChoice("meditate", "冥想", Icons.Rounded.SelfImprovement, listOf("🧘")),
        IconChoice("fitness", "健身", Icons.Rounded.FitnessCenter, listOf("💪")),
        IconChoice("sleep", "早睡", Icons.Rounded.Bedtime, listOf("🌙")),
        IconChoice("check", "打卡", Icons.Rounded.CheckCircle, listOf("✅")),
        IconChoice("goal", "目标", Icons.Rounded.TrackChanges, listOf("🎯")),
    )

    val anniversaryChoices: List<IconChoice> = listOf(
        IconChoice("cake", "生日", Icons.Rounded.Cake, listOf("🎂", "🍰")),
        IconChoice("love", "爱意", Icons.Rounded.Favorite, listOf("❤️", "❤", "💕", "💗", "💖")),
        IconChoice("ring", "承诺", Icons.Rounded.Diamond, listOf("💍", "💎")),
        IconChoice("party", "庆祝", Icons.Rounded.Celebration, listOf("🎉", "🎊", "🎄", "🥂")),
        IconChoice("travel", "旅行", Icons.Rounded.Flight, listOf("✈️", "✈", "🌊", "🏖️", "🌅", "🗺️")),
        IconChoice("home", "家庭", Icons.Rounded.Home, listOf("🏠", "🏡", "🐱", "🐶")),
        IconChoice("study", "学习", Icons.AutoMirrored.Rounded.MenuBook, listOf("📚", "🎓", "✏️")),
        IconChoice("gift", "礼物", Icons.Rounded.Redeem, listOf("🎁")),
        IconChoice("star", "重要", Icons.Rounded.Star, listOf("⭐", "🌟", "✨")),
    )

    /** 根据已保存的 key 或旧 emoji 解析习惯图标；空值时返回 null（调用方回退首字），未知 emoji 回退通用打卡图标。 */
    fun habitIcon(raw: String): ImageVector? = when {
        raw.isBlank() -> null
        else -> resolve(raw, habitChoices) ?: Icons.Rounded.CheckCircle
    }

    /** 根据已保存的 key 或旧 emoji 解析纪念日图标；空值返回 null，未收录的旧 emoji 回退星标避免出现空白。 */
    fun anniversaryIcon(raw: String): ImageVector? = when {
        raw.isBlank() -> null
        else -> resolve(raw, anniversaryChoices) ?: Icons.Rounded.Star
    }

    private fun resolve(raw: String, choices: List<IconChoice>): ImageVector? {
        if (raw.isBlank()) return null
        return choices.firstOrNull { it.matches(raw) }?.icon
    }
}