package com.ldx.wubimix.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.min

/**
 * 键帽几何度量：全部以用户截图（宽 1080px）实测像素为基准，
 * 按键盘实际宽度等比换算，保证与截图逐像素一致。
 * 高度调节（70%–150%）只缩放键间距，不缩放这些度量。
 */
data class KeyMetrics(
    val radius: Float,
    val shadow: Float,
    val letter: Float,
    val sub: Float,
    val func: Float,
    val punct: Float,
    val suffix: Float,
    val arrowAh: Float,
    val arrowAw: Float,
    val bsS: Float,
    val bsStroke: Float,
    val enterStroke: Float,
    val enterW: Float,
    val enterH: Float,
    val spaceHw: Float,
    val spaceTick: Float,
    val spaceStroke: Float
) {
    companion object {
        /** 截图实测：圆角13 底影4 字母62 角标32 功能字50 标点46 后缀30 … */
        fun at(u: Float): KeyMetrics = KeyMetrics(
            radius = 13f * u,
            shadow = 4f * u,
            letter = 62f * u,
            sub = 32f * u,
            func = 50f * u,
            punct = 46f * u,
            suffix = 30f * u,
            arrowAh = 41f * u,
            arrowAw = 52f * u,
            bsS = 28.75f * u,
            bsStroke = 5f * u,
            enterStroke = 10f * u,
            enterW = 62f * u,
            enterH = 42f * u,
            spaceHw = 46f * u,
            spaceTick = 14f * u,
            spaceStroke = 5f * u
        )

        val BASE = at(1f)
    }
}

/**
 * 单个按键：Canvas 绘制键帽，支持按下态/激活态、长按重复。
 * 默认皮肤 1:1 复刻截图：纯白帽面 + 4px 深色底影；功能键灰蓝白字；回车蓝底白图标。
 * 带副字符（altLabel）的按键：顶部居中小角标，长按 350ms 或上划超过阈值
 * 触发 onAltKey（输入数字/符号），普通点按仍触发 onClickKey。
 */
@SuppressLint("ViewConstructor")
class KeyButton(context: Context) : View(context) {

    var label: String = ""
    var sub: String? = null
    var special: Boolean = false
    var active: Boolean = false
    /** 副字符角标（数字/符号），顶部居中显示 */
    var altLabel: String? = null
    /** 以特粗上箭头图标代替文字（Shift 键） */
    var arrowIcon: Boolean = false
    /** 蓝色回车键 + 白色回勾箭头图标 */
    var enterIcon: Boolean = false
    /** 空格键：黑色 ␣ 形托架图标 */
    var spaceIcon: Boolean = false
    /** 退格键：白色实心五边形 + 叉号图标 */
    var backspaceIcon: Boolean = false
    /** 中/英键右侧小字后缀（"/英" 或 "/中"） */
    var modeSuffix: String? = null
    /** 自定义主文字像素字号（>0 时覆盖默认字母/功能字号） */
    var textPx: Float = 0f
    /** 兼容旧调用：高度调节只缩间距，键帽本身不再缩放 */
    var uiScale: Float = 1f
    var metrics: KeyMetrics = KeyMetrics.BASE
        set(value) {
            field = value
            invalidate()
        }
    var skin: Skin = Skin.DEFAULT
        set(value) {
            field = value
            invalidate()
        }

    var onClickKey: ((KeyButton) -> Unit)? = null
    var onPressChanged: ((KeyButton, Boolean) -> Unit)? = null
    /** 长按重复动作（仅退格使用） */
    var repeatAction: (() -> Unit)? = null
    /** 长按/上划触发的副字符动作 */
    var onAltKey: ((KeyButton) -> Unit)? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handler = Handler(Looper.getMainLooper())
    private var repeating = false
    private var downX = 0f
    private var downY = 0f
    private var altFired = false
    private val repeatRunnable = object : Runnable {
        override fun run() {
            if (repeating) {
                repeatAction?.invoke()
                handler.postDelayed(this, 60)
            }
        }
    }
    private val altRunnable = Runnable {
        if (isPressed && !altFired) fireAlt()
    }

    fun dp(v: Float): Float = v * resources.displayMetrics.density

    /** 以 ink 中心定位文字基线 */
    private fun baseline(centerY: Float): Float {
        val fm = paint.fontMetrics
        return centerY - (fm.ascent + fm.descent) / 2f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val m = metrics

        // 状态优先级：按下 > 激活/回车蓝 > 功能键灰蓝 > 普通白
        val state = when {
            isPressed -> 3
            enterIcon || active -> 2
            special -> 1
            else -> 0
        }
        val radius = m.radius
        val base = m.shadow
        val travel = if (isPressed) m.shadow * 0.5f else 0f
        val faceBottom = h - base

        val face: Int
        val wall: Int
        val wallLight: Int
        when (state) {
            3 -> {
                face = if (enterIcon) mixBlack(skin.accentTop, 0.15f)
                else if (special) mixBlack(skin.specialTop, 0.1f)
                else skin.pressedTop
                wall = if (enterIcon) skin.accentWallTop else if (special) skin.specialWallTop else skin.wallTop
                wallLight = if (enterIcon) skin.accentWallLight else if (special) skin.specialWallLight else skin.keyWallLight
            }
            2 -> {
                face = skin.accentTop; wall = skin.accentWallTop; wallLight = skin.accentWallLight
            }
            1 -> {
                face = skin.specialTop; wall = skin.specialWallTop; wallLight = skin.specialWallLight
            }
            else -> {
                face = skin.keyTop; wall = skin.wallTop; wallLight = skin.keyWallLight
            }
        }

        // 底影：先浅后深两层圆角矩形，最底 1px 露浅色（截图同款）
        paint.style = Paint.Style.FILL
        paint.color = wallLight
        canvas.drawRoundRect(0f, base, w, h, radius, radius, paint)
        paint.color = wall
        canvas.drawRoundRect(0f, base, w, h - 1f, radius, radius, paint)
        // 帽面
        paint.color = face
        canvas.drawRoundRect(0f, travel, w, faceBottom, radius, radius, paint)

        paint.textAlign = Paint.Align.CENTER
        val faceH = faceBottom - travel
        val cy = travel + faceH / 2f
        val textColor = when {
            active || enterIcon -> skin.accentText
            special -> skin.specialText
            else -> skin.keyText
        }
        val subText = sub
        if (subText != null) {
            // 双字符键帽：上标符号 + 主字符（如 !/, 与 ?/。）
            paint.textSize = m.sub
            paint.color = if (active || enterIcon) skin.accentText else skin.keySub
            canvas.drawText(subText, w / 2f, baseline(travel + faceH * 0.26f), paint)
            paint.textSize = m.punct
            paint.color = textColor
            canvas.drawText(label, w / 2f, baseline(travel + faceH * 0.64f), paint)
        } else if (enterIcon) {
            drawEnterIcon(canvas, w, cy, m, skin.accentText)
        } else if (spaceIcon) {
            drawSpaceIcon(canvas, w, travel, faceH, m, skin.keyText)
        } else if (backspaceIcon) {
            drawBackspaceIcon(canvas, w, cy, m, textColor, skin.specialTop)
        } else if (arrowIcon) {
            drawShiftArrow(canvas, w, cy, m, textColor)
        } else {
            val size = when {
                textPx > 0f -> textPx
                special -> m.func
                else -> m.letter
            }
            paint.textSize = size
            paint.color = textColor
            // 带角标时主字符下移（截图：角标顶部居中、字母偏下）
            val centerY = if (altLabel != null) travel + faceH * 0.60f else cy
            val cx = if (modeSuffix != null) w * 0.30f else w / 2f
            canvas.drawText(label, cx, baseline(centerY), paint)
            // 中/英键右侧小字后缀
            val suf = modeSuffix
            if (suf != null) {
                paint.textSize = m.suffix
                paint.color = 0x99FFFFFF.toInt()
                canvas.drawText(suf, w * 0.70f, baseline(centerY), paint)
            }
            // 副字符角标：顶部居中小字（长按/上划输入）
            val hint = altLabel
            if (hint != null) {
                paint.textSize = m.sub
                paint.color = if (active) skin.accentText else skin.keySub
                canvas.drawText(hint, w / 2f, baseline(travel + faceH * 0.20f), paint)
            }
        }
    }

    /** 特粗上箭头：箭杆宽占箭头 42%，尺寸取截图实测 */
    private fun drawShiftArrow(canvas: Canvas, w: Float, cy: Float, m: KeyMetrics, color: Int) {
        val ah = m.arrowAh
        val aw = minOf(m.arrowAw, w * 0.8f)
        val cx = w / 2f
        val stemW = aw * 0.42f
        val headBase = cy - ah * 0.08f
        val path = Path()
        path.moveTo(cx, cy - ah / 2f)
        path.lineTo(cx + aw / 2f, headBase)
        path.lineTo(cx + stemW / 2f, headBase)
        path.lineTo(cx + stemW / 2f, cy + ah / 2f)
        path.lineTo(cx - stemW / 2f, cy + ah / 2f)
        path.lineTo(cx - stemW / 2f, headBase)
        path.lineTo(cx - aw / 2f, headBase)
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawPath(path, paint)
    }

    /** 回车：白色回勾箭头（粗描边 + 实心左箭头），尺寸取截图实测 */
    private fun drawEnterIcon(canvas: Canvas, w: Float, cy: Float, m: KeyMetrics, color: Int) {
        val cx = w / 2f
        val ew = m.enterW
        val eh = m.enterH
        paint.color = color
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = m.enterStroke
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        val path = Path()
        path.moveTo(cx + ew * 0.48f, cy - eh * 0.43f)
        path.lineTo(cx + ew * 0.48f, cy + eh * 0.12f)
        path.lineTo(cx - ew * 0.06f, cy + eh * 0.12f)
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        val head = Path()
        head.moveTo(cx - ew * 0.50f, cy + eh * 0.12f)
        head.lineTo(cx - ew * 0.06f, cy - eh * 0.29f)
        head.lineTo(cx - ew * 0.06f, cy + eh * 0.52f)
        head.close()
        canvas.drawPath(head, paint)
    }

    /** 空格：黑色 ␣ 形托架（底横 + 两端上翘短竖），位置取截图实测 */
    private fun drawSpaceIcon(canvas: Canvas, w: Float, travel: Float, faceH: Float, m: KeyMetrics, color: Int) {
        val hw = minOf(m.spaceHw, w * 0.35f)
        val yb = travel + faceH * 0.728f
        paint.color = color
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = m.spaceStroke
        paint.strokeCap = Paint.Cap.BUTT
        canvas.drawLine(w / 2f - hw, yb, w / 2f + hw, yb, paint)
        canvas.drawLine(w / 2f - hw, yb, w / 2f - hw, yb - m.spaceTick, paint)
        canvas.drawLine(w / 2f + hw, yb, w / 2f + hw, yb - m.spaceTick, paint)
    }

    /** 退格：实心五边形 + 叉号（灰蓝键上为白形灰叉），尺寸取截图实测 */
    private fun drawBackspaceIcon(canvas: Canvas, w: Float, cy: Float, m: KeyMetrics, color: Int, xColor: Int) {
        val s = m.bsS
        val cx = w / 2f
        val body = Path()
        body.moveTo(cx + s * 1.15f, cy - s * 0.8f)
        body.lineTo(cx - s * 0.35f, cy - s * 0.8f)
        body.lineTo(cx - s * 1.15f, cy)
        body.lineTo(cx - s * 0.35f, cy + s * 0.8f)
        body.lineTo(cx + s * 1.15f, cy + s * 0.8f)
        body.close()
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawPath(body, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = m.bsStroke
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = xColor
        val k = s * 0.32f
        val xx = cx + s * 0.4f
        canvas.drawLine(xx - k, cy - k, xx + k, cy + k, paint)
        canvas.drawLine(xx - k, cy + k, xx + k, cy - k, paint)
    }

    private fun mixBlack(c: Int, t: Float): Int = Color.rgb(
        (Color.red(c) * (1 - t)).toInt(),
        (Color.green(c) * (1 - t)).toInt(),
        (Color.blue(c) * (1 - t)).toInt()
    )

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isPressed = true
                altFired = false
                downX = event.x
                downY = event.y
                onPressChanged?.invoke(this, true)
                if (onAltKey != null) {
                    handler.postDelayed(altRunnable, 350)
                }
                if (repeatAction != null) {
                    handler.postDelayed({
                        if (isPressed) {
                            repeating = true
                            handler.post(repeatRunnable)
                        }
                    }, 400)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                // 上划触发副字符：向上位移超过阈值且纵向占主导
                if (onAltKey != null && !altFired) {
                    val dy = downY - event.y
                    val dx = abs(event.x - downX)
                    if (dy > dp(20f) && dy > dx) {
                        fireAlt()
                        return true
                    }
                }
                val inside = event.x >= 0 && event.y >= 0 && event.x <= width && event.y <= height
                if (!inside && isPressed) {
                    isPressed = false
                    stopRepeat()
                    handler.removeCallbacks(altRunnable)
                    onPressChanged?.invoke(this, false)
                }
            }
            MotionEvent.ACTION_UP -> {
                val wasPressed = isPressed
                isPressed = false
                stopRepeat()
                handler.removeCallbacks(altRunnable)
                onPressChanged?.invoke(this, false)
                if (wasPressed && !altFired) performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                stopRepeat()
                handler.removeCallbacks(altRunnable)
                onPressChanged?.invoke(this, false)
            }
        }
        return true
    }

    /** 长按/上划触发副字符：取消普通点击，给出触感反馈 */
    private fun fireAlt() {
        altFired = true
        isPressed = false
        handler.removeCallbacks(altRunnable)
        stopRepeat()
        onPressChanged?.invoke(this, false)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onAltKey?.invoke(this)
    }

    private fun stopRepeat() {
        repeating = false
        handler.removeCallbacks(repeatRunnable)
    }

    override fun performClick(): Boolean {
        super.performClick()
        onClickKey?.invoke(this)
        return true
    }
}