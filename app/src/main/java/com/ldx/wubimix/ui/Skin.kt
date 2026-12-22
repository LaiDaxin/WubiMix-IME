package com.ldx.wubimix.ui

import android.graphics.Color

/**
 * 键盘皮肤：唯一默认皮肤，色值逐点取样自用户提供的截图。
 * 浅灰底 #E2E3E7 + 纯白键帽（4px 深底影 #7A8189）+ 灰蓝功能键 #AAB1C3
 * + 蓝色回车 #558EFF + 顶部居中灰角标 #A8B0B8。
 */
data class Skin(
    val id: String,
    val displayName: String,
    val bgTop: Int,
    val bgBottom: Int,
    val keyBg: Int,
    val keyShadow: Int,
    val keyPressed: Int,
    val keyText: Int,
    val keySub: Int,
    val specialBg: Int,
    val specialShadow: Int,
    val specialText: Int,
    val accent: Int,
    val accentText: Int,
    val barBg: Int,
    val barText: Int,
    val barSub: Int,
    val candSelBg: Int,
    val candSelText: Int,
    val divider: Int,
    val keyTop: Int,
    val keyBottom: Int,
    val wallTop: Int,
    val wallBottom: Int,
    val keyGlint: Int,
    val keyEdge: Int,
    val pressedTop: Int,
    val pressedBottom: Int,
    val specialTop: Int,
    val specialBottom: Int,
    val specialWallTop: Int,
    val specialWallBottom: Int,
    val specialGlint: Int,
    val specialEdge: Int,
    val accentTop: Int,
    val accentBottom: Int,
    val accentWallTop: Int,
    val accentWallLight: Int,
    val keyWallLight: Int,
    val specialWallLight: Int,
    val hideFill: Int,
    val emboss: Int,
    /** 扁平风格：无渐变倒角/压印，底部薄阴影 */
    val flat: Boolean = false
) {
    companion object {
        private fun c(hex: String) = Color.parseColor(hex)

        /** 默认 · 截图同款（灰底 / 白键 / 灰蓝功能键 / 蓝回车） */
        val DEFAULT = Skin(
            id = "default", displayName = "默认",
            bgTop = c("#E2E3E7"), bgBottom = c("#E2E3E7"),
            keyBg = c("#FFFFFF"), keyShadow = c("#7A8189"), keyPressed = c("#E4E7EE"),
            keyText = c("#26272B"), keySub = c("#A8B0B8"),
            specialBg = c("#AAB1C3"), specialShadow = c("#747D8E"), specialText = c("#FFFFFF"),
            accent = c("#558EFF"), accentText = c("#FFFFFF"),
            barBg = c("#F7F8FA"), barText = c("#2A2B30"), barSub = c("#7C8798"),
            candSelBg = c("#558EFF"), candSelText = c("#FFFFFF"),
            divider = c("#C6CAD4"),
            keyTop = c("#FFFFFF"), keyBottom = c("#FFFFFF"),
            wallTop = c("#7A8189"), wallBottom = c("#7A8189"),
            keyGlint = 0x00000000, keyEdge = 0x00000000,
            pressedTop = c("#E4E7EE"), pressedBottom = c("#E4E7EE"),
            specialTop = c("#AAB1C3"), specialBottom = c("#AAB1C3"),
            specialWallTop = c("#747D8E"), specialWallBottom = c("#747D8E"),
            specialGlint = 0x00000000, specialEdge = 0x00000000,
            accentTop = c("#558EFF"), accentBottom = c("#558EFF"),
            accentWallTop = c("#3F75CF"), accentWallLight = c("#4C73AE"),
            keyWallLight = c("#A6ACB6"), specialWallLight = c("#9CA3AD"),
            hideFill = c("#8594A9"),
            emboss = 0x00000000,
            flat = true
        )

        val ALL = listOf(DEFAULT)

        fun byIndex(i: Int): Skin = ALL[i.coerceIn(0, ALL.size - 1)]
    }
}