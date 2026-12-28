package com.local.lifebook.feature.habit

data class HabitSwatch(val argb: Int, val name: String)

/**
 * 习惯可选色调：随整体低饱和视觉收敛，避免在暖纸等柔和主题里出现刺眼的高饱和色块。
 * color == 0 始终表示"跟随应用主题色"，不在此列表内。
 */
object HabitColors {

    const val FOLLOW_THEME = 0

    val swatches: List<HabitSwatch> = listOf(
        HabitSwatch(0xFF2F7D6B.toInt(), "松绿"),
        HabitSwatch(0xFFB26B3E.toInt(), "琥珀"),
        HabitSwatch(0xFFB5504A.toInt(), "陶红"),
        HabitSwatch(0xFF4A78A8.toInt(), "雾蓝"),
        HabitSwatch(0xFFA65D73.toInt(), "豆沙"),
        HabitSwatch(0xFF3C8A8C.toInt(), "青瓷"),
    )

    val palette: List<Int> = swatches.map { it.argb }

    /** 兼容旧版本保存的高饱和颜色（旧编辑器 6 色 + 早期演示数据），渲染与编辑时都平滑映射到新色板。 */
    private val legacyMap: Map<Int, Int> = mapOf(
        0xFF2E6F63.toInt() to swatches[0].argb,
        0xFFB4602D.toInt() to swatches[1].argb,
        0xFFC62828.toInt() to swatches[2].argb,
        0xFF1565C0.toInt() to swatches[3].argb,
        0xFF6A1B9A.toInt() to swatches[4].argb,
        0xFF00838F.toInt() to swatches[5].argb,
        0xFF29B6F6.toInt() to swatches[3].argb,
        0xFF5C6BC0.toInt() to swatches[3].argb,
        0xFF26A69A.toInt() to swatches[5].argb,
        0xFFEF5350.toInt() to swatches[2].argb,
        0xFFAB47BC.toInt() to swatches[4].argb,
    )

    /**
     * 0 保持 0（跟随主题）；已在色板内的值原样返回；旧色按映射或色相归并到新色板；
     * 低饱和自定义色保留，避免误伤用户有意挑选的灰调颜色。
     */
    fun normalize(argb: Int): Int {
        if (argb == FOLLOW_THEME) return FOLLOW_THEME
        if (argb in palette) return argb
        legacyMap[argb]?.let { return it }
        return convergeByHue(argb)
    }

    private fun convergeByHue(argb: Int): Int {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val saturation = if (max == 0f) 0f else delta / max
        if (saturation < 0.28f) return argb
        val rawHue = when {
            delta == 0f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        val hue = if (rawHue < 0f) rawHue + 360f else rawHue
        return when {
            hue < 15f || hue >= 350f -> swatches[2].argb // 陶红
            hue < 70f -> swatches[1].argb // 琥珀
            hue < 165f -> swatches[0].argb // 松绿
            hue < 190f -> swatches[5].argb // 青瓷
            hue < 250f -> swatches[3].argb // 雾蓝
            else -> swatches[4].argb // 豆沙
        }
    }
}