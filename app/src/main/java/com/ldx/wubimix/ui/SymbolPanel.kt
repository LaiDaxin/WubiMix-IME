package com.ldx.wubimix.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 符号面板：左侧纵向 6 类标签 + 右侧符号网格（恒 4 行，24 符 6 列 / 32 符 8 列）+ 底部功能行。
 * 几何与键盘同一基准（u = 实际宽 / 1080）：侧留白 16、键距 14、圆角/底影同键帽；
 * 网格行高 116、底行 155、行距 27、上下留白 34/18、底行上距 40 ——
 * 总高 619+173×scale，与键盘总高（620+173×scale）一致，切换面板窗口不跳动。
 * 高度调节（70%–150%）只缩间距，键帽/字号不变；标签均分全身高度，文字完整不裁切。
 */
@SuppressLint("ViewConstructor")
class SymbolPanel(context: Context, private var heightScale: Float = 1f) : LinearLayout(context) {

    var onKey: ((KeyDef) -> Unit)? = null

    var skin: Skin = Skin.DEFAULT
        set(value) {
            field = value
            applySkin()
        }

    private val allKeys = ArrayList<KeyButton>()
    private val gridKeys = ArrayList<KeyButton>()
    private val tabViews = ArrayList<TextView>()
    private val body = LinearLayout(context)
    private val tabCol = LinearLayout(context)
    private val grid = LinearLayout(context)
    private val gridRows = ArrayList<LinearLayout>()
    private val bottom = LinearLayout(context)
    private var tabIndex = 0
    private var laidW = 0

    private val categories: List<Pair<String, List<String>>> = listOf(
        "常用" to listOf(
            "，", "。", "、", "？", "！", "；", "：", "‘",
            "’", "“", "”", "（", "）", "【", "】", "《",
            "》", "～", "·", "…", "＠", "＃", "￥", "％",
            "＆", "＊", "＋", "－", "＝", "／", "＼", "｜"
        ),
        "数学" to listOf(
            "＋", "－", "×", "÷", "＝", "≠", "≈", "≤",
            "≥", "±", "∞", "√", "∑", "∏", "∫", "∂",
            "∈", "∉", "⊂", "⊃", "∪", "∩", "⊥", "∥",
            "∠", "∀", "∃", "∴", "∵", "∧", "∨", "¬"
        ),
        "特殊" to listOf(
            "★", "☆", "♥", "♦", "♣", "♠", "♪", "♫",
            "☀", "☁", "☂", "✈", "✉", "✓", "✗", "☎",
            "♀", "♂", "©", "®", "™", "§", "¶", "•",
            "◆", "◇", "○", "●", "□", "■", "△", "▲"
        ),
        "序号" to listOf(
            "①", "②", "③", "④", "⑤", "⑥", "⑦", "⑧",
            "⑨", "⑩", "⑪", "⑫", "⑬", "⑭", "⑮", "⑯",
            "⑰", "⑱", "⑲", "⑳", "Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ",
            "Ⅴ", "Ⅵ", "Ⅶ", "Ⅷ", "Ⅸ", "Ⅹ", "Ⅺ", "Ⅻ"
        ),
        "单位" to listOf(
            "℃", "℉", "°", "′", "″", "％", "‰", "㎡",
            "\u338E", "\u338F", "\u339C", "\u339D", "\u339E", "\u33C4", "\u33D5", "\u2105",
            "￥", "＄", "¢", "£", "€", "₩", "№", "〃"
        ),
        "emoji" to listOf(
            "\uD83D\uDE00", "\uD83D\uDE01", "\uD83D\uDE02", "\uD83E\uDD23", "\uD83D\uDE0A", "\uD83D\uDE0D", "\uD83D\uDE18", "\uD83D\uDE1C",
            "\uD83E\uDD14", "\uD83D\uDE0E", "\uD83D\uDE22", "\uD83D\uDE2D", "\uD83D\uDE21", "\uD83E\uDD70", "\uD83D\uDE34", "\uD83E\uDD17",
            "\uD83D\uDC4D", "\uD83D\uDC4E", "\uD83D\uDC4C", "\u270C\uFE0F", "\uD83D\uDE4F", "\uD83D\uDCAA", "\u2764\uFE0F", "\uD83D\uDC94",
            "\u2B50", "\uD83C\uDF89", "\uD83C\uDF81", "\uD83C\uDF39", "\uD83C\uDF40", "\u2600\uFE0F", "\uD83D\uDD25", "\uD83D\uDCAF"
        )
    )

    init {
        orientation = VERTICAL
        body.orientation = HORIZONTAL
        tabCol.orientation = VERTICAL
        grid.orientation = VERTICAL
        body.addView(tabCol, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        body.addView(grid, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        addView(body, LayoutParams(LayoutParams.MATCH_PARENT, 0))
        repeat(4) {
            val row = LinearLayout(context)
            row.orientation = HORIZONTAL
            grid.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, 0))
            gridRows.add(row)
        }
        bottom.orientation = HORIZONTAL
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, 0))
        buildTabs()
        buildBottom()
        buildGrid()
        layoutGeometry(resources.displayMetrics.widthPixels)
        applySkin()
    }

    /** 调整高度比例（70%–150%）：只缩间距，不缩键帽 */
    fun setHeightScale(scale: Float) {
        val s = scale.coerceIn(0.7f, 1.5f)
        if (s == heightScale) return
        heightScale = s
        layoutGeometry(if (laidW > 0) laidW else resources.displayMetrics.widthPixels)
        requestLayout()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && w != laidW) {
            laidW = w
            layoutGeometry(w)
        }
    }

    /** 外部指定打开的分类（123→数字，符→常用） */
    fun openAt(index: Int) {
        tabIndex = index.coerceIn(0, categories.size - 1)
        buildGrid()
        layoutGeometry(if (laidW > 0) laidW else resources.displayMetrics.widthPixels)
        styleTabs()
    }

    private fun buildTabs() {
        for ((i, cat) in categories.withIndex()) {
            val tv = TextView(context)
            tv.text = cat.first
            tv.gravity = Gravity.CENTER
            tv.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            tv.setOnClickListener {
                if (tabIndex != i) {
                    tabIndex = i
                    buildGrid()
                    layoutGeometry(if (laidW > 0) laidW else resources.displayMetrics.widthPixels)
                }
                styleTabs()
            }
            tabCol.addView(tv)
            tabViews.add(tv)
        }
        styleTabs()
    }

    private fun styleTabs() {
        for ((i, tv) in tabViews.withIndex()) {
            if (i == tabIndex) {
                val bg = GradientDrawable()
                bg.setColor(skin.candSelBg)
                bg.cornerRadius = 8f * resources.displayMetrics.widthPixels / 1080f
                tv.background = bg
                // 蓝底配白字，避免蓝底蓝字导致标签文字不可见
                tv.setTextColor(skin.candSelText)
                tv.typeface = Typeface.DEFAULT_BOLD
            } else {
                tv.background = null
                tv.setTextColor(skin.barSub)
                tv.typeface = Typeface.DEFAULT
            }
        }
    }

    private fun buildGrid() {
        for (k in gridKeys) allKeys.remove(k)
        gridKeys.clear()
        val syms = categories[tabIndex].second
        val cols = (syms.size + 3) / 4
        val emoji = tabIndex == categories.size - 1
        val u = (if (laidW > 0) laidW else resources.displayMetrics.widthPixels) / 1080f
        for (r in 0 until 4) {
            val row = gridRows[r]
            row.removeAllViews()
            for (s in syms.drop(r * cols).take(cols)) {
                val d = if (emoji) KeyDef(KeyAction.EMOJI, s) else KeyDef(KeyAction.CHAR, s, ch = s[0])
                val b = KeyButton(context)
                b.metrics = KeyMetrics.at(u)
                b.textPx = 44f * u
                b.label = s
                b.skin = skin
                b.onClickKey = { onKey?.invoke(d) }
                row.addView(b, LayoutParams(0, LayoutParams.MATCH_PARENT))
                gridKeys.add(b)
                allKeys.add(b)
            }
        }
    }

    private fun buildBottom() {
        val defs = listOf(
            KeyDef(KeyAction.KEYBOARD, "返回键盘", special = true),
            KeyDef(KeyAction.SPACE, "空格", special = true),
            KeyDef(KeyAction.BACKSPACE, "⌫", special = true)
        )
        for (d in defs) {
            val b = KeyButton(context)
            b.label = d.label
            b.special = true
            b.backspaceIcon = d.action == KeyAction.BACKSPACE
            b.skin = skin
            b.onClickKey = { onKey?.invoke(d) }
            if (d.action == KeyAction.BACKSPACE) b.repeatAction = { onKey?.invoke(d) }
            bottom.addView(b, LayoutParams(0, LayoutParams.MATCH_PARENT))
            allKeys.add(b)
        }
    }

    /** 整数宽度分配：余数优先补到两端 */
    private fun distribute(total: Int, n: Int): IntArray {
        val base = total / n
        val rem = total % n
        val out = IntArray(n) { base }
        for (i in 0 until rem) {
            val idx = if (i % 2 == 0) i / 2 else n - 1 - i / 2
            out[idx]++
        }
        return out
    }

    /** 按权重分配整数宽度（余数给小数部分最大者） */
    private fun distributeWeighted(total: Int, weights: IntArray): IntArray {
        val sum = weights.sum()
        val out = IntArray(weights.size) { total * weights[it] / sum }
        var rem = total - out.sum()
        val order = weights.indices.sortedByDescending { total * weights[it] % sum }
        for (i in order) {
            if (rem <= 0) break
            out[i]++
            rem--
        }
        return out
    }

    /** 与键盘同基准的像素比例排布；scale 只作用于间距 */
    private fun layoutGeometry(w: Int) {
        if (w <= 0) return
        val u = w / 1080f
        val s = heightScale
        val side = Math.round(16f * u)
        val hGap = Math.round(14f * u)
        val gap4 = Math.round(15f * u)
        val rowH = Math.round(116f * u)
        val rowGap = Math.round(27f * u * s)
        val top = Math.round(34f * u * s)
        val bot = Math.round(18f * u * s)
        val bottomGap = Math.round(40f * u * s)
        val bottomH = Math.round(155f * u)
        val tabW = Math.round(120f * u)
        setPadding(side, top, side, bot)

        val bodyH = 4 * rowH + 3 * rowGap
        (body.layoutParams as LayoutParams).height = bodyH
        val tlp = tabCol.layoutParams as LayoutParams
        tlp.width = tabW
        tlp.setMargins(0, 0, hGap, 0)

        for ((r, row) in gridRows.withIndex()) {
            val rlp = row.layoutParams as LayoutParams
            rlp.height = rowH
            rlp.topMargin = if (r == 0) 0 else rowGap
        }
        val cols = (categories[tabIndex].second.size + 3) / 4
        val gridW = w - 2 * side - tabW - hGap
        val widths = distribute(gridW - (cols - 1) * hGap, cols)
        val m = KeyMetrics.at(u)
        for (row in gridRows) {
            for (i in 0 until row.childCount) {
                val child = row.getChildAt(i)
                val lp = child.layoutParams as LayoutParams
                lp.width = widths[i]
                lp.leftMargin = if (i == 0) 0 else hGap
                if (child is KeyButton) {
                    child.metrics = m
                    child.textPx = 44f * u
                }
            }
        }

        val blp = bottom.layoutParams as LayoutParams
        blp.height = bottomH
        blp.topMargin = bottomGap
        val bw = distributeWeighted(w - 2 * side - 2 * gap4, intArrayOf(2, 4, 2))
        for (i in 0 until bottom.childCount) {
            val child = bottom.getChildAt(i)
            val lp = child.layoutParams as LayoutParams
            lp.width = bw[i]
            lp.leftMargin = if (i == 0) 0 else gap4
            if (child is KeyButton) child.metrics = m
        }

        val tm = Math.round(4f * u)
        for (tv in tabViews) {
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, 34f * u)
            (tv.layoutParams as LayoutParams).setMargins(0, tm, 0, tm)
        }
    }

    private fun applySkin() {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(skin.bgTop, skin.bgBottom)
        )
        for (b in allKeys) b.skin = skin
        styleTabs()
    }
}