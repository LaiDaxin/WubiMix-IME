package com.ldx.wubimix.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.ldx.wubimix.engine.Candidate
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 候选栏（常驻）：左侧编码（与候选同字号、加粗）+ 横向候选（无编号，首位高亮）+ 翻页箭头，
 * 右侧固定两个小图标：齿轮（打开设置）/ 下箭头（收起键盘）。
 * 无编码时清空候选区但保留整条栏与图标。
 */
@SuppressLint("ViewConstructor")
class CandidateBar(context: Context) : LinearLayout(context) {

    var skin: Skin = Skin.DEFAULT
        set(value) {
            field = value
            applySkin()
        }

    /** 点击候选（绝对下标） */
    var onPick: ((Int) -> Unit)? = null

    /** 翻页（-1 / +1） */
    var onPage: ((Int) -> Unit)? = null

    /** 右侧齿轮图标：打开设置页 */
    var onSettings: (() -> Unit)? = null

    /** 右侧下箭头图标：收起键盘 */
    var onHide: (() -> Unit)? = null

    private val codeView = TextView(context)
    private val arrowL = TextView(context)
    private val arrowR = TextView(context)
    private val scroll = HorizontalScrollView(context)
    private val strip = LinearLayout(context)
    private val hintView = TextView(context)
    private val gearIcon = BarIcon(context, BarIcon.KEYBOARD)
    private val hideIcon = BarIcon(context, BarIcon.HIDE)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL

        // 编码字母比中文候选（16sp）小一号，加粗显示；垂直居中与候选文字对齐
        codeView.textSize = 12.5f
        codeView.typeface = Typeface.DEFAULT_BOLD
        codeView.gravity = Gravity.CENTER_VERTICAL
        codeView.setPadding(dp(10f).toInt(), 0, dp(6f).toInt(), 0)
        codeView.visibility = View.GONE
        addView(codeView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))

        arrowL.text = "‹"
        arrowL.textSize = 22f
        arrowL.gravity = Gravity.CENTER
        arrowL.setPadding(dp(10f).toInt(), 0, dp(10f).toInt(), 0)
        arrowL.visibility = View.GONE
        arrowL.setOnClickListener { onPage?.invoke(-1) }
        addView(arrowL, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))

        scroll.isHorizontalScrollBarEnabled = false
        scroll.overScrollMode = View.OVER_SCROLL_NEVER
        strip.orientation = HORIZONTAL
        strip.gravity = Gravity.CENTER_VERTICAL
        scroll.addView(strip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        addView(scroll, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        arrowR.text = "›"
        arrowR.textSize = 22f
        arrowR.gravity = Gravity.CENTER
        arrowR.setPadding(dp(10f).toInt(), 0, dp(10f).toInt(), 0)
        arrowR.visibility = View.GONE
        arrowR.setOnClickListener { onPage?.invoke(1) }
        addView(arrowR, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))

        hintView.textSize = 13f
        hintView.gravity = Gravity.CENTER_VERTICAL
        hintView.setPadding(dp(12f).toInt(), 0, dp(12f).toInt(), 0)

        // 右侧常驻小图标：设置 / 收起 —— 两者视觉尺寸完全一致（截图实测 66x52 @1080）
        val u = resources.displayMetrics.widthPixels / 1080f
        val iw = Math.round(66f * u)
        val ih = Math.round(52f * u)
        gearIcon.onClickIcon = { onSettings?.invoke() }
        val glp = LayoutParams(iw, ih)
        glp.marginEnd = Math.round(47f * u)
        addView(gearIcon, glp)
        hideIcon.onClickIcon = { onHide?.invoke() }
        val hlp = LayoutParams(iw, ih)
        hlp.marginEnd = Math.round(56f * u)
        addView(hideIcon, hlp)

        applySkin()
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    /** 空闲态：保留整条栏与右侧图标，仅清空候选区 */
    fun showIdle() {
        codeView.visibility = View.GONE
        arrowL.visibility = View.GONE
        arrowR.visibility = View.GONE
        strip.removeAllViews()
    }

    fun showCandidates(code: String, cands: List<Candidate>, pageStart: Int, pageSize: Int) {
        codeView.text = code
        codeView.visibility = if (code.isEmpty()) View.GONE else View.VISIBLE
        strip.removeAllViews()

        if (cands.isEmpty()) {
            hintView.text = "无候选"
            strip.addView(hintView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
            arrowL.visibility = View.GONE
            arrowR.visibility = View.GONE
            return
        }

        val end = minOf(pageStart + pageSize, cands.size)
        for (i in pageStart until end) {
            val c = cands[i]
            val selected = i == pageStart
            val tv = TextView(context)
            // 不显示数字编号；拼音候选在词后附小字号浅色五笔编码
            val hint = c.wubiHint
            if (hint != null) {
                val sb = SpannableStringBuilder(c.text)
                sb.append("  ")
                val st = sb.length
                sb.append(hint)
                sb.setSpan(RelativeSizeSpan(0.6f), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(ForegroundColorSpan(skin.barSub), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                tv.text = sb
            } else {
                tv.text = c.text
            }
            tv.textSize = 16f
            tv.gravity = Gravity.CENTER
            tv.setPadding(dp(12f).toInt(), dp(4f).toInt(), dp(12f).toInt(), dp(4f).toInt())
            // 候选不用蓝色：首选黑色微加粗（semibold），其余黑色常规
            if (selected) {
                tv.setTextColor(skin.barText)
                tv.typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            } else {
                tv.setTextColor(skin.barText)
            }
            tv.setOnClickListener { onPick?.invoke(i) }
            strip.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
        arrowL.visibility = if (pageStart > 0) View.VISIBLE else View.GONE
        arrowR.visibility = if (end < cands.size) View.VISIBLE else View.GONE
        scroll.scrollTo(0, 0)
    }

    private fun applySkin() {
        setBackgroundColor(skin.barBg)
        codeView.setTextColor(skin.accent)
        arrowL.setTextColor(skin.barSub)
        arrowR.setTextColor(skin.barSub)
        hintView.setTextColor(skin.barSub)
        gearIcon.tint = skin.barSub
        gearIcon.pressedTint = skin.accent
        hideIcon.tint = skin.hideFill
        hideIcon.pressedTint = 0xFF6E7D92.toInt()
    }

    /** 候选栏右侧小图标：Canvas 手绘齿轮 / 下箭头，按下变色 */
    @SuppressLint("ViewConstructor")
    private class BarIcon(context: Context, private val kind: Int) : View(context) {

        companion object {
            const val KEYBOARD = 0
            const val HIDE = 1
        }

        var tint: Int = 0xFF64748B.toInt()
            set(value) {
                field = value
                invalidate()
            }
        var pressedTint: Int = 0xFF2563EB.toInt()
        var onClickIcon: (() -> Unit)? = null

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            isClickable = true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0 || h <= 0) return
            val cx = w / 2f
            val cy = h / 2f
            paint.color = if (isPressed) pressedTint else tint
            if (kind == KEYBOARD) {
                // 键盘轮廓图标：圆角矩形 + 点阵 + 空格横线（点击打开设置），铺满图标盒
                val st = w * 0.075f
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = st
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                canvas.drawRoundRect(
                    st / 2f, st / 2f, w - st / 2f, h - st / 2f,
                    w * 0.12f, w * 0.12f, paint
                )
                paint.style = Paint.Style.FILL
                val dr = w * 0.045f
                for (i in 0..3) {
                    canvas.drawCircle(w * 0.24f + i * w * 0.173f, h * 0.32f, dr, paint)
                }
                for (i in 0..2) {
                    canvas.drawCircle(w * 0.32f + i * w * 0.18f, h * 0.52f, dr, paint)
                }
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = st
                canvas.drawLine(w * 0.24f, h * 0.74f, w * 0.76f, h * 0.74f, paint)
            } else {
                // 收起：灰蓝圆角实心 + 白色下箭头，与设置图标同盒同尺寸
                paint.style = Paint.Style.FILL
                canvas.drawRoundRect(0f, 0f, w, h, w * 0.15f, w * 0.15f, paint)
                paint.color = 0xFFFFFFFF.toInt()
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = w * 0.12f
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                val path = Path()
                path.moveTo(cx - w * 0.26f, cy - h * 0.10f)
                path.lineTo(cx, cy + h * 0.16f)
                path.lineTo(cx + w * 0.26f, cy - h * 0.10f)
                canvas.drawPath(path, paint)
            }
        }

        override fun performClick(): Boolean {
            super.performClick()
            onClickIcon?.invoke()
            return true
        }
    }
}