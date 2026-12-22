package com.ldx.wubimix.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout

/**
 * 123 数字面板：计算器式排列 789÷ / 456× / 123- / 0(双宽)．+，右侧常规四则运算符列，无分类标签。
 * 几何与键盘/符号面板同基准（u = 实际宽 / 1080）：侧留白 16、键距 14、
 * 行高 116、底行 155、行距 27×s、上下留白 34/18×s、底行上距 40×s；
 * 总高 619+173×s 与键盘一致，切换不跳窗；高度调节只缩间距，不缩键帽。
 */
@SuppressLint("ViewConstructor")
class NumberPanel(context: Context, private var heightScale: Float = 1f) : LinearLayout(context) {

    var onKey: ((KeyDef) -> Unit)? = null

    var skin: Skin = Skin.DEFAULT
        set(value) {
            field = value
            applySkin()
        }

    private val allKeys = ArrayList<KeyButton>()
    private val gridRows = ArrayList<LinearLayout>()
    private val bottom = LinearLayout(context)
    private var laidW = 0

    private val rowsDef = listOf(
        listOf("7", "8", "9", "÷"),
        listOf("4", "5", "6", "×"),
        listOf("1", "2", "3", "-"),
        listOf("0", "．", "+")
    )

    /** 常规四则运算符：字面上屏（不受中文标点映射影响），灰蓝键区分数字 */
    private val opChars = setOf('+', '-', '×', '÷')

    init {
        orientation = VERTICAL
        for (rd in rowsDef) {
            val row = LinearLayout(context)
            row.orientation = HORIZONTAL
            addView(row, LayoutParams(LayoutParams.MATCH_PARENT, 0))
            gridRows.add(row)
            for (s in rd) {
                val isOp = s.length == 1 && s[0] in opChars
                // 运算符用整串上屏动作，保证任何模式下都输出字面符号
                val d = if (isOp) KeyDef(KeyAction.EMOJI, s) else KeyDef(KeyAction.CHAR, s, ch = s[0])
                val b = KeyButton(context)
                b.label = s
                b.special = isOp
                b.skin = skin
                b.onClickKey = { onKey?.invoke(d) }
                row.addView(b, LayoutParams(0, LayoutParams.MATCH_PARENT))
                allKeys.add(b)
            }
        }
        bottom.orientation = HORIZONTAL
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, 0))
        for (d in listOf(
            KeyDef(KeyAction.KEYBOARD, "返回键盘", special = true),
            KeyDef(KeyAction.SPACE, "空格", special = true),
            KeyDef(KeyAction.BACKSPACE, "⌫", special = true)
        )) {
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

    private fun layoutGeometry(w: Int) {
        if (w <= 0) return
        val u = w / 1080f
        val s = heightScale
        val side = Math.round(16f * u)
        val gap = Math.round(14f * u)
        val gap4 = Math.round(15f * u)
        val rowH = Math.round(116f * u)
        val rowGap = Math.round(27f * u * s)
        val top = Math.round(34f * u * s)
        val bot = Math.round(18f * u * s)
        val bottomGap = Math.round(40f * u * s)
        val bottomH = Math.round(155f * u)
        setPadding(side, top, side, bot)

        val gridW = w - 2 * side
        val m = KeyMetrics.at(u)
        for ((r, row) in gridRows.withIndex()) {
            val rlp = row.layoutParams as LayoutParams
            rlp.height = rowH
            rlp.topMargin = if (r == 0) 0 else rowGap
            val widths = if (r < 3) distribute(gridW - 3 * gap, 4)
            else distributeWeighted(gridW - 2 * gap, intArrayOf(2, 1, 1))
            for (i in 0 until row.childCount) {
                val child = row.getChildAt(i)
                val lp = child.layoutParams as LayoutParams
                lp.width = widths[i]
                lp.leftMargin = if (i == 0) 0 else gap
                if (child is KeyButton) {
                    child.metrics = m
                    val isOp = child.label.length == 1 && child.label[0] in opChars
                    child.textPx = if (isOp) 50f * u else 56f * u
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
    }

    private fun applySkin() {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(skin.bgTop, skin.bgBottom)
        )
        for (b in allKeys) b.skin = skin
    }
}