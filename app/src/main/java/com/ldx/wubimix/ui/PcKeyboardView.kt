package com.ldx.wubimix.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

enum class KeyAction {
    CHAR, BACKSPACE, ENTER, SHIFT, CAPS, TAB,
    MODE, NUMBERS, SYMBOLS, SETTINGS, HIDE, SPACE, CN_COMMA, CN_PERIOD,
    /** 整串上屏（emoji 等多码点字符） */
    EMOJI,
    /** 返回主键盘 */
    KEYBOARD
}

data class KeyDef(
    val action: KeyAction,
    val label: String,
    val sub: String? = null,
    val units: Float = 1f,
    val ch: Char = Char.MIN_VALUE,
    val shiftCh: Char = Char.MIN_VALUE,
    val special: Boolean = false,
    val textSp: Float = 17f,
    /** 副字符：长按或上划该键时输入（数字/符号） */
    val alt: KeyDef? = null,
    /** 空格键绘制 ␣ 托架图标 */
    val spaceIcon: Boolean = false
)

/**
 * 4 行 26 键键盘，几何 1:1 复刻用户截图（基准宽 1080px，按实际宽度等比换算）：
 * 候选栏下留白 34；行面高 151 + 底影 4；行间距 41/40/40；底留白 18；
 * 左右留白 16；字母键间距 14；第 2 行 9 键居中；第 3 行 Shift/退格 133、旁距 27；
 * 第 4 行间距 15、键宽比 145:110:92:266:92:110:143。
 * 高度调节（70%–150%）只缩放行间距与上下留白，键帽大小/字号/圆角保持不变。
 */
@SuppressLint("ViewConstructor")
class PcKeyboardView(context: Context, private var heightScale: Float = 1f) : LinearLayout(context) {

    var onKey: ((KeyDef) -> Unit)? = null

    var skin: Skin = Skin.DEFAULT
        set(value) {
            field = value
            applySkin()
        }

    private class Item(val view: View, val weight: Float)
    private class Row(val kind: Int, val layout: LinearLayout, val items: MutableList<Item>)
    private class LetterKey(val view: KeyButton, val lower: Char)

    private val rows = ArrayList<Row>()
    private val allKeys = ArrayList<KeyButton>()
    private val letterKeys = ArrayList<LetterKey>()
    private var lettersUpper = true
    private var modeKey: KeyButton? = null
    private val shiftKeys = ArrayList<KeyButton>()
    private var capsKey: KeyButton? = null
    private var preview: PopupWindow? = null
    private var laidW = 0

    init {
        orientation = VERTICAL
        buildRows()
        layoutGeometry(resources.displayMetrics.widthPixels)
        applySkin()
    }

    /** 字母键：alt 为长按/上划输入的副字符，altShift 为其 Shift 形态（仿电脑） */
    private fun letter(c: Char, alt: Char? = null, altShift: Char = Char.MIN_VALUE) = KeyDef(
        action = KeyAction.CHAR,
        label = c.uppercaseChar().toString(),
        ch = c,
        shiftCh = c.uppercaseChar(),
        alt = if (alt == null) null else KeyDef(
            action = KeyAction.CHAR,
            label = alt.toString(),
            ch = alt,
            shiftCh = if (altShift == Char.MIN_VALUE) alt else altShift
        )
    )

    private fun buildRows() {
        // 第 1 行：Q..P，长按/上划输入数字 1..0（Shift 时输出 ! @ # ... 仿电脑）
        addRow(
            1,
            letter('q', '1', '!'), letter('w', '2', '@'), letter('e', '3', '#'),
            letter('r', '4', '$'), letter('t', '5', '%'), letter('y', '6', '^'),
            letter('u', '7', '&'), letter('i', '8', '*'), letter('o', '9', '('),
            letter('p', '0', ')')
        )
        // 第 2 行：A..L 居中（首键左边距加大），长按/上划输入符号
        addRow(
            2,
            letter('a', '~'), letter('s', '@'), letter('d', '#'),
            letter('f', '$'), letter('g', '%'), letter('h', '&'),
            letter('j', '*'), letter('k', '('), letter('l', ')')
        )
        // 第 3 行：特粗上箭头 Shift + Z..M + 退格，长按/上划输入符号
        addRow(
            3,
            KeyDef(KeyAction.SHIFT, "⇧", special = true),
            letter('z', '\''), letter('x', '/'), letter('c', '-'),
            letter('v', '_'), letter('b', ':'), letter('n', ';'), letter('m', '、'),
            KeyDef(KeyAction.BACKSPACE, "⌫", special = true)
        )
        // 第 4 行（截图同款）：123 · 中/英 · !, · 空格␣ · ?。 · 符 · 蓝色回车
        addRow(
            4,
            KeyDef(KeyAction.NUMBERS, "123", special = true),
            KeyDef(KeyAction.MODE, "中", special = true),
            KeyDef(
                KeyAction.CN_COMMA, ",", sub = "!",
                alt = KeyDef(KeyAction.CHAR, "!", ch = '!')
            ),
            KeyDef(KeyAction.SPACE, "空格", spaceIcon = true),
            KeyDef(
                KeyAction.CN_PERIOD, "。", sub = "?",
                alt = KeyDef(KeyAction.CHAR, "?", ch = '?')
            ),
            KeyDef(KeyAction.SYMBOLS, "符", special = true),
            KeyDef(KeyAction.ENTER, "Enter", special = true)
        )
    }

    /** 调整高度比例（70%–150%）：只缩间距，不缩键帽 */
    fun setHeightScale(scale: Float) {
        val s = scale.coerceIn(0.7f, 1.5f)
        if (s == heightScale) return
        heightScale = s
        hidePreview()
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

    /** 整数宽度分配：余数优先补到两端（截图首末键略宽 1px） */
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

    /** 按截图实测像素比例排布所有键（u = 实际宽 / 1080） */
    private fun layoutGeometry(w: Int) {
        if (w <= 0 || rows.isEmpty()) return
        val u = w / 1080f
        val s = heightScale
        val m = KeyMetrics.at(u)
        val side = Math.round(16f * u)
        val gap = Math.round(14f * u)
        val gap2 = Math.round(27f * u)
        val gap4 = Math.round(15f * u)
        val shiftW = Math.round(133f * u)
        val rowH = Math.round(155f * u)
        val top = Math.round(34f * u * s)
        val bottom = Math.round(18f * u * s)
        val vGaps = intArrayOf(
            Math.round(41f * u * s),
            Math.round(40f * u * s),
            Math.round(40f * u * s)
        )
        setPadding(0, 0, 0, 0)

        val avail1 = w - 2 * side - 9 * gap
        val widths1 = distribute(avail1, 10)
        // 截图第二行 9 键均取整键宽（1080 下 92px），整体居中（左边距 70）
        val widths2 = IntArray(9) { avail1 / 10 }
        val left2 = (w - (widths2.sum() + 8 * gap)) / 2
        val avail3 = w - 2 * side - 2 * shiftW - 2 * gap2 - 6 * gap
        val widths3 = distribute(avail3, 7)
        val avail4 = w - 2 * side - 6 * gap4
        val widths4 = distributeWeighted(avail4, intArrayOf(145, 110, 92, 266, 92, 110, 143))

        for ((ri, row) in rows.withIndex()) {
            val rlp = LayoutParams(LayoutParams.MATCH_PARENT, rowH)
            rlp.topMargin = if (ri == 0) top else vGaps[ri - 1]
            if (ri == rows.size - 1) rlp.bottomMargin = bottom
            row.layout.layoutParams = rlp
            var li = 0
            for ((ii, item) in row.items.withIndex()) {
                val width: Int
                val left: Int
                when (row.kind) {
                    1 -> {
                        width = widths1[ii]; left = if (ii == 0) side else gap
                    }
                    2 -> {
                        width = widths2[ii]; left = if (ii == 0) left2 else gap
                    }
                    3 -> {
                        if (ii == 0 || ii == row.items.size - 1) {
                            width = shiftW
                            left = if (ii == 0) side else gap2
                        } else {
                            width = widths3[li]; li++
                            left = if (ii == 1) gap2 else gap
                        }
                    }
                    else -> {
                        width = widths4[ii]; left = if (ii == 0) side else gap4
                    }
                }
                val lp = LayoutParams(width, LayoutParams.MATCH_PARENT)
                lp.leftMargin = left
                item.view.layoutParams = lp
                if (item.view is KeyButton) item.view.metrics = m
            }
        }
    }

    private fun addRow(kind: Int, vararg defs: KeyDef) {
        val row = LinearLayout(context)
        row.orientation = HORIZONTAL
        val items = ArrayList<Item>()
        for (d in defs) {
            val b = KeyButton(context)
            b.label = d.label
            b.sub = d.sub
            b.special = d.special
            b.arrowIcon = d.action == KeyAction.SHIFT
            b.enterIcon = d.action == KeyAction.ENTER
            b.spaceIcon = d.spaceIcon
            b.backspaceIcon = d.action == KeyAction.BACKSPACE
            b.skin = skin
            row.addView(b)
            items.add(Item(b, d.units))
            b.onClickKey = { onKey?.invoke(d) }
            b.onPressChanged = { btn, down -> if (down) showPreview(btn, d) else hidePreview() }
            val altDef = d.alt
            if (altDef != null) {
                b.altLabel = altDef.label
                b.onAltKey = { onKey?.invoke(altDef) }
            }
            if (d.action == KeyAction.BACKSPACE) {
                b.repeatAction = { onKey?.invoke(d) }
            }
            allKeys.add(b)
            if (d.action == KeyAction.CHAR && d.label.length == 1 && d.label[0].isLetter()) {
                letterKeys.add(LetterKey(b, d.ch))
            }
            when (d.action) {
                KeyAction.MODE -> modeKey = b
                KeyAction.SHIFT -> shiftKeys.add(b)
                KeyAction.CAPS -> capsKey = b
                else -> {}
            }
        }
        addView(row)
        rows.add(Row(kind, row, items))
    }

    private fun applySkin() {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(skin.bgTop, skin.bgBottom)
        )
        for (b in allKeys) b.skin = skin
    }

    fun setChineseMode(zh: Boolean) {
        modeKey?.label = if (zh) "中" else "英"
        modeKey?.modeSuffix = if (zh) "/英" else "/中"
        modeKey?.invalidate()
    }

    fun setShiftActive(active: Boolean) {
        for (b in shiftKeys) {
            b.active = active
            b.invalidate()
        }
    }

    fun setCapsActive(active: Boolean) {
        capsKey?.active = active
        capsKey?.invalidate()
    }

    /** 英文模式字母小写、Shift/大写锁定时大写；中文模式保持大写（截图同款） */
    fun setLetterCase(upper: Boolean) {
        lettersUpper = upper
        for (lk in letterKeys) {
            val t = if (upper) lk.lower.uppercaseChar().toString() else lk.lower.toString()
            if (lk.view.label != t) {
                lk.view.label = t
                lk.view.invalidate()
            }
        }
    }

    private fun showPreview(btn: KeyButton, d: KeyDef) {
        if (d.special) return
        hidePreview()
        val u = (if (laidW > 0) laidW else resources.displayMetrics.widthPixels) / 1080f
        val m = KeyMetrics.at(u)
        val box = LinearLayout(context)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        val altDef = d.alt
        if (altDef != null) {
            val at = TextView(context)
            at.text = altDef.label
            at.setTextSize(TypedValue.COMPLEX_UNIT_PX, m.sub * 1.1f)
            at.gravity = Gravity.CENTER
            at.setTextColor(skin.keySub)
            box.addView(at)
        }
        val tv = TextView(context)
        val mainLabel = if (d.action == KeyAction.CHAR && d.label.length == 1 && d.label[0].isLetter()) {
            if (lettersUpper) d.label[0].uppercaseChar().toString() else d.label[0].lowercaseChar().toString()
        } else d.label
        tv.text = mainLabel
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, m.letter * 1.15f)
        tv.gravity = Gravity.CENTER
        tv.setTextColor(skin.keyText)
        box.addView(tv)
        box.setPadding(
            Math.round(12f * u), Math.round(6f * u),
            Math.round(12f * u), Math.round(6f * u)
        )
        val bg = GradientDrawable()
        bg.setColor(skin.keyTop)
        bg.cornerRadius = m.radius
        bg.setStroke(Math.round(1f * u), skin.divider)
        box.background = bg
        box.measure(
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        val pw = PopupWindow(box, box.measuredWidth, box.measuredHeight)
        pw.isTouchable = false
        pw.isFocusable = false
        val loc = IntArray(2)
        btn.getLocationInWindow(loc)
        val x = loc[0] + btn.width / 2 - box.measuredWidth / 2
        val y = loc[1] - box.measuredHeight - Math.round(6f * u)
        try {
            pw.showAtLocation(this, Gravity.NO_GRAVITY, x, y)
            preview = pw
        } catch (_: Exception) {
            // 窗口令牌失效时忽略预览
        }
    }

    fun hidePreview() {
        preview?.dismiss()
        preview = null
    }
}