package com.ldx.wubimix.ime

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import com.ldx.wubimix.SettingsActivity
import com.ldx.wubimix.engine.Calc
import com.ldx.wubimix.engine.Candidate
import com.ldx.wubimix.engine.MixEngine
import com.ldx.wubimix.ui.CandidateBar
import com.ldx.wubimix.ui.KeyAction
import com.ldx.wubimix.ui.KeyDef
import com.ldx.wubimix.ui.NumberPanel
import com.ldx.wubimix.ui.PcKeyboardView
import com.ldx.wubimix.ui.Skin
import com.ldx.wubimix.ui.SymbolPanel

/**
 * 五笔混输输入法服务。
 * 中文模式：字母进入编码（五笔为主、拼音混输），长按/上划第一行字母输入数字选词，
 *          空格上屏首选，回车上屏原始编码，标点自动映射为中文标点。
 * 英文模式：直接上屏，Shift 单次大写 / 双击锁定大写；长按/上划字母键输入数字与符号。
 */
class WubiImeService : InputMethodService() {

    private lateinit var engine: MixEngine
    private lateinit var prefs: SharedPreferences
    private val mainHandler = Handler(Looper.getMainLooper())

    private var bar: CandidateBar? = null
    private var keyboard: PcKeyboardView? = null
    private var symbols: SymbolPanel? = null
    private var numbers: NumberPanel? = null

    private var chinese = true
    private var shiftOneShot = false
    private var capsLock = false
    private var lastShiftTap = 0L

    private val composing = StringBuilder()
    private var candidates: List<Candidate> = emptyList()
    private var pageStart = 0
    private val pageSize = 9

    /** 数字面板算式串（计算器候选：原式 与 原式=结果） */
    private val calcExpr = StringBuilder()
    /** 中文联想种子（非空=联想态，连续联想；退格一次退出） */
    private var assocSeed = ""

    private var auto4 = false

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("wubimix", Context.MODE_PRIVATE)
        // v1.2.1：默认高度回归 100%（与用户截图逐像素一致），一次性覆盖旧默认值
        if (!prefs.getBoolean("kh100v121", false)) {
            prefs.edit().putInt("keyHeight", 100).putBoolean("kh100v121", true).apply()
        }
        auto4 = prefs.getBoolean("auto4", false)
        engine = MixEngine()
        engine.mixPinyin = prefs.getBoolean("mix", true)
        Thread {
            try {
                assets.open("dict/wubi86.txt").use { w ->
                    assets.open("dict/pinyin.txt").use { p ->
                        engine.load(w, p)
                    }
                }
            } catch (_: Exception) {
            }
            mainHandler.post { refreshBar() }
        }.start()
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        val b = CandidateBar(this)
        val k = PcKeyboardView(this, heightScale())
        val s = SymbolPanel(this, heightScale())
        s.visibility = View.GONE
        val n = NumberPanel(this, heightScale())
        n.visibility = View.GONE
        // 候选栏高度取截图实测 151px @1080 宽，等比换算
        val barH = Math.round(151f * resources.displayMetrics.widthPixels / 1080f)
        root.addView(b, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, barH))
        root.addView(k, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        root.addView(s, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        root.addView(n, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        bar = b
        keyboard = k
        symbols = s
        numbers = n
        b.onPick = { idx -> pick(idx) }
        b.onPage = { d -> page(d) }
        b.onSettings = { openSettings() }
        b.onHide = { requestHideSelf(0) }
        k.onKey = { d -> onKey(d) }
        s.onKey = { d -> onKey(d) }
        n.onKey = { d -> onKey(d) }
        applySkin()
        updateKeyState()
        refreshBar()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        engine.mixPinyin = prefs.getBoolean("mix", true)
        auto4 = prefs.getBoolean("auto4", false)
        keyboard?.setHeightScale(heightScale())
        symbols?.setHeightScale(heightScale())
        numbers?.setHeightScale(heightScale())
        applySkin()
        resetComposing()
        calcExpr.clear()
        assocSeed = ""
        shiftOneShot = false
        showSymbols(false)
        updateKeyState()
        refreshBar()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        keyboard?.hidePreview()
        resetComposing()
        calcExpr.clear()
        assocSeed = ""
        super.onFinishInputView(finishingInput)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    private fun onKey(d: KeyDef) {
        when (d.action) {
            KeyAction.CHAR -> {
                if (calcActive() && isCalcChar(d.ch)) handleCalcChar(d.ch) else handleChar(d)
            }
            KeyAction.SPACE -> {
                if (calcActive() && calcExpr.isNotEmpty()) commitCalcRaw()
                else if (assocSeed.isNotEmpty() && composing.isEmpty() && candidates.isNotEmpty()) pick(pageStart)
                else if (chinese && composing.isNotEmpty()) {
                    if (candidates.isNotEmpty()) pick(pageStart) else commitRaw()
                } else commitText(" ")
            }
            KeyAction.BACKSPACE -> {
                if (calcActive() && calcExpr.isNotEmpty()) handleCalcBackspace()
                else if (assocSeed.isNotEmpty() && composing.isEmpty()) exitAssoc()
                else handleBackspace()
            }
            KeyAction.ENTER -> {
                if (calcActive() && calcExpr.isNotEmpty()) commitCalcRaw()
                else {
                    exitAssoc()
                    handleEnter()
                }
            }
            KeyAction.SHIFT -> handleShift()
            KeyAction.CAPS -> {
                capsLock = !capsLock
                if (capsLock) {
                    chinese = false
                    shiftOneShot = false
                }
                exitAssoc()
                updateKeyState()
            }
            KeyAction.TAB -> {
                if (composing.isNotEmpty()) commitRaw()
                else sendDownUpKeyEvents(KeyEvent.KEYCODE_TAB)
            }
            KeyAction.MODE -> {
                if (composing.isNotEmpty()) commitRaw()
                exitAssoc()
                chinese = !chinese
                shiftOneShot = false
                updateKeyState()
                refreshBar()
            }
            KeyAction.NUMBERS -> showNumbers(true)
            KeyAction.SYMBOLS -> {
                val show = symbols?.visibility != View.VISIBLE
                if (show) symbols?.openAt(0)
                showSymbols(show)
            }
            KeyAction.KEYBOARD -> showKeyboard()
            KeyAction.EMOJI -> {
                if (calcActive() && d.label.length == 1 && isCalcChar(d.label[0])) handleCalcChar(d.label[0])
                else commitText(d.label)
            }
            KeyAction.SETTINGS -> openSettings()
            KeyAction.HIDE -> requestHideSelf(0)
            KeyAction.CN_COMMA -> cnPunct("，", ",")
            KeyAction.CN_PERIOD -> cnPunct("。", ".")
        }
    }

    private fun calcActive(): Boolean = numbers?.visibility == View.VISIBLE

    private fun isCalcChar(c: Char): Boolean =
        c in '0'..'9' || c == '．' || c == '.' ||
            c == '+' || c == '-' || c == '×' || c == '÷' || c == '*' || c == '/'

    private fun handleCalcChar(c: Char) {
        exitAssoc()
        if (calcExpr.length < 40) calcExpr.append(c)
        refreshCalc()
    }

    private fun handleCalcBackspace() {
        calcExpr.deleteCharAt(calcExpr.length - 1)
        if (calcExpr.isEmpty()) resetCalc() else refreshCalc()
    }

    private fun commitCalcRaw() {
        commitText(calcExpr.toString())
        resetCalc()
    }

    private fun resetCalc() {
        if (calcExpr.isEmpty()) return
        calcExpr.clear()
        candidates = emptyList()
        pageStart = 0
        currentInputConnection?.finishComposingText()
        refreshBar()
    }

    /** 数字面板候选：原式（如 1+1）＋ 原式=结果（如 1+1=2，可求值时） */
    private fun refreshCalc() {
        val raw = calcExpr.toString()
        val list = ArrayList<Candidate>()
        if (raw.isNotEmpty()) {
            list.add(Candidate(raw, raw, false, 0L))
            if (raw.any { it in "+-×÷*/" }) {
                val v = Calc.evaluate(raw)
                if (v != null) list.add(Candidate(raw + "=" + Calc.format(v), raw, false, 0L))
            }
        }
        candidates = list
        pageStart = 0
        currentInputConnection?.setComposingText(calcExpr, 1)
        refreshBar()
    }

    private fun exitAssoc() {
        if (assocSeed.isEmpty()) return
        assocSeed = ""
        candidates = emptyList()
        pageStart = 0
        refreshBar()
    }

    /** 上屏中文后进入联想态 */
    private fun startAssoc(t: String) {
        if (t.isEmpty() || t[0].code <= 127) return
        assocSeed = t
        candidates = engine.associate(t)
        pageStart = 0
        refreshBar()
    }

    private fun handleChar(d: KeyDef) {
        exitAssoc()
        val c = d.ch
        if (chinese) {
            if (c in 'a'..'z') {
                if (composing.length < 20) {
                    composing.append(c)
                    refreshCandidates()
                    if (auto4) {
                        val ac = engine.autoCommit4(composing.toString())
                        if (ac != null) {
                            commitText(ac.text)
                            resetComposing()
                            startAssoc(ac.text)
                        }
                    }
                }
                return
            }
            if (composing.isNotEmpty()) {
                when {
                    c in '1'..'9' -> {
                        pick(pageStart + (c - '1'))
                        return
                    }
                    c == '0' || c == '=' -> {
                        page(1)
                        return
                    }
                    c == '-' -> {
                        page(-1)
                        return
                    }
                    else -> {
                        commitFirst()
                        commitText(mapCn(c))
                        return
                    }
                }
            }
            commitText(mapCn(c))
        } else {
            val shifted = if (d.shiftCh != '\u0000') d.shiftCh else c
            val out = if (shiftOneShot || capsLock) shifted else c
            commitText(out.toString())
            if (shiftOneShot) {
                shiftOneShot = false
                updateKeyState()
            }
        }
    }

    /** 中文模式标点映射（仿电脑输入法） */
    private fun mapCn(c: Char): String = when (c) {
        ',' -> "，"
        '.' -> "。"
        '/' -> "、"
        ';' -> "；"
        ':' -> "："
        '\'' -> "’"
        '[' -> "【"
        ']' -> "】"
        '\\' -> "、"
        '-' -> "－"
        '=' -> "＝"
        '+' -> "＋"
        '(' -> "（"
        ')' -> "）"
        '!' -> "！"
        '?' -> "？"
        '`' -> "·"
        else -> c.toString()
    }

    private fun cnPunct(cn: String, en: String) {
        exitAssoc()
        if (chinese) {
            if (composing.isNotEmpty()) commitFirst()
            commitText(cn)
        } else {
            commitText(en)
        }
    }

    private fun handleShift() {
        exitAssoc()
        if (chinese) {
            if (composing.isNotEmpty()) commitRaw()
            chinese = false
            shiftOneShot = false
        } else {
            val now = SystemClock.uptimeMillis()
            if (now - lastShiftTap < 350) {
                capsLock = !capsLock
                shiftOneShot = false
            } else {
                shiftOneShot = !shiftOneShot
            }
            lastShiftTap = now
        }
        updateKeyState()
    }

    private fun handleBackspace() {
        if (composing.isNotEmpty()) {
            composing.deleteCharAt(composing.length - 1)
            if (composing.isEmpty()) resetComposing() else refreshCandidates()
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
    }

    private fun handleEnter() {
        if (composing.isNotEmpty()) {
            commitRaw()
            return
        }
        val ei = currentInputEditorInfo
        val ic = currentInputConnection
        if (ei != null && ic != null) {
            val action = ei.imeOptions and EditorInfo.IME_MASK_ACTION
            if (action != EditorInfo.IME_ACTION_NONE &&
                (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0
            ) {
                ic.performEditorAction(action)
                return
            }
        }
        commitText("\n")
    }

    private fun pick(index: Int) {
        if (index !in candidates.indices) return
        val t = candidates[index].text
        if (calcExpr.isNotEmpty()) {
            commitText(t)
            resetCalc()
            return
        }
        if (assocSeed.isNotEmpty()) {
            // 连续联想：上屏联想词后以该词为新种子继续联想
            commitText(t)
            assocSeed = t
            candidates = engine.associate(t)
            pageStart = 0
            refreshBar()
            return
        }
        commitText(t)
        resetComposing()
        startAssoc(t)
    }

    private fun page(delta: Int) {
        if (candidates.isEmpty()) return
        var ns = pageStart + delta * pageSize
        if (ns < 0) ns = 0
        if (ns >= candidates.size) ns = ((candidates.size - 1) / pageSize) * pageSize
        pageStart = ns
        refreshBar()
    }

    private fun commitFirst() {
        if (candidates.isNotEmpty()) {
            commitText(candidates[0].text)
        }
        resetComposing()
    }

    private fun commitRaw() {
        commitText(composing.toString())
        resetComposing()
    }

    private fun refreshCandidates() {
        candidates = engine.query(composing.toString())
        pageStart = 0
        currentInputConnection?.setComposingText(composing, 1)
        refreshBar()
    }

    private fun resetComposing() {
        composing.clear()
        candidates = emptyList()
        pageStart = 0
        currentInputConnection?.finishComposingText()
        refreshBar()
    }

    private fun refreshBar() {
        val b = bar ?: return
        // 候选栏常驻：算式 > 编码 > 联想 > 空闲（清空候选但保留右侧图标）
        b.visibility = View.VISIBLE
        when {
            calcExpr.isNotEmpty() -> b.showCandidates("", candidates, pageStart, pageSize)
            composing.isNotEmpty() -> b.showCandidates(composing.toString(), candidates, pageStart, pageSize)
            assocSeed.isNotEmpty() -> b.showCandidates("", candidates, pageStart, pageSize)
            else -> b.showIdle()
        }
    }

    private fun openSettings() {
        startActivity(
            Intent(this, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun commitText(s: String) {
        currentInputConnection?.commitText(s, 1)
    }

    private fun updateKeyState() {
        keyboard?.setChineseMode(chinese)
        keyboard?.setShiftActive(shiftOneShot || capsLock)
        keyboard?.setCapsActive(capsLock)
        // 中文模式大写（截图同款）；英文模式小写，Shift/大写锁定时大写
        keyboard?.setLetterCase(if (chinese) true else (shiftOneShot || capsLock))
    }

    private fun applySkin() {
        val s = Skin.byIndex(0)
        keyboard?.skin = s
        bar?.skin = s
        symbols?.skin = s
        numbers?.skin = s
    }

    private fun showSymbols(show: Boolean) {
        resetCalc()
        exitAssoc()
        symbols?.visibility = if (show) View.VISIBLE else View.GONE
        numbers?.visibility = View.GONE
        keyboard?.visibility = if (show) View.GONE else View.VISIBLE
        keyboard?.hidePreview()
    }

    private fun showNumbers(show: Boolean) {
        resetCalc()
        exitAssoc()
        numbers?.visibility = if (show) View.VISIBLE else View.GONE
        symbols?.visibility = View.GONE
        keyboard?.visibility = if (show) View.GONE else View.VISIBLE
        keyboard?.hidePreview()
    }

    private fun showKeyboard() {
        resetCalc()
        exitAssoc()
        numbers?.visibility = View.GONE
        symbols?.visibility = View.GONE
        keyboard?.visibility = View.VISIBLE
    }

    private fun heightScale(): Float = prefs.getInt("keyHeight", 100) / 100f

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()
}