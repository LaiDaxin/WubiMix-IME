package com.ldx.wubimix

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/** 设置页：混输/四码上屏开关、键盘高度、启用引导（唯一默认皮肤） */
class SettingsActivity : Activity() {

    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("wubimix", Context.MODE_PRIVATE)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.parseColor("#F2F4F8"))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val pad = dp(20f)
        col.setPadding(pad, dp(24f), pad, pad)

        // 标题
        val title = TextView(this)
        title.text = getString(R.string.app_name)
        title.textSize = 26f
        title.setTypeface(null, Typeface.BOLD)
        title.setTextColor(Color.parseColor("#172554"))
        col.addView(title)
        val sub = TextView(this)
        sub.text = "五笔为主 · 拼音混输 · 截图同款单皮肤"
        sub.textSize = 13f
        sub.setTextColor(Color.parseColor("#64748B"))
        sub.setPadding(0, dp(2f), 0, dp(18f))
        col.addView(sub)

        // 输入方案
        col.addView(sectionTitle(getString(R.string.input_section)))
        col.addView(switchRow(
            getString(R.string.mix_title),
            getString(R.string.mix_summary),
            "mix", true
        ))
        col.addView(switchRow(
            getString(R.string.auto4_title),
            getString(R.string.auto4_summary),
            "auto4", false
        ))

        // 键盘高度
        col.addView(sectionTitle(getString(R.string.height_section)))
        col.addView(heightCard())
        val gestureTip = TextView(this)
        gestureTip.text = getString(R.string.gesture_tip)
        gestureTip.textSize = 12f
        gestureTip.setTextColor(Color.parseColor("#94A3B8"))
        gestureTip.setPadding(dp(4f), dp(8f), 0, dp(4f))
        col.addView(gestureTip)

        // 启用引导
        val btn = Button(this)
        btn.text = getString(R.string.enable_ime)
        btn.setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        val blp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        blp.topMargin = dp(18f)
        col.addView(btn, blp)

        // 关于
        col.addView(sectionTitle(getString(R.string.about_title)))
        val about = TextView(this)
        about.text = getString(R.string.about_text)
        about.textSize = 12f
        about.setTextColor(Color.parseColor("#64748B"))
        about.setLineSpacing(dp(3f).toFloat(), 1f)
        col.addView(about)

        scroll.addView(col)
        setContentView(scroll)
    }

    private fun sectionTitle(text: String): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 15f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setTextColor(Color.parseColor("#1E3A8A"))
        tv.setPadding(dp(4f), dp(14f), 0, dp(10f))
        return tv
    }

    /** 键盘高度调节卡片：70%–150%，拖动即时保存，返回输入时生效 */
    private fun heightCard(): LinearLayout {
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(Color.WHITE)
        bg.cornerRadius = dp(12f).toFloat()
        wrap.background = bg
        wrap.setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = dp(8f)
        wrap.layoutParams = lp

        val label = TextView(this)
        label.textSize = 15f
        label.setTextColor(Color.parseColor("#22293A"))
        label.text = getString(R.string.height_value, prefs.getInt("keyHeight", 100))
        wrap.addView(label, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val seek = SeekBar(this)
        seek.max = 80
        seek.progress = prefs.getInt("keyHeight", 100) - 70
        val slp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        slp.topMargin = dp(8f)
        wrap.addView(seek, slp)

        val sum = TextView(this)
        sum.text = getString(R.string.height_summary)
        sum.textSize = 12f
        sum.setTextColor(Color.parseColor("#94A3B8"))
        sum.setPadding(0, dp(4f), 0, 0)
        wrap.addView(sum)

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, progress: Int, fromUser: Boolean) {
                val pct = progress + 70
                label.text = getString(R.string.height_value, pct)
                // 仅用户拖动时保存，避免初始化回调污染默认值
                if (fromUser) prefs.edit().putInt("keyHeight", pct).apply()
            }

            override fun onStartTrackingTouch(sb: SeekBar) {}
            override fun onStopTrackingTouch(sb: SeekBar) {}
        })
        return wrap
    }

    private fun switchRow(title: String, summary: String, key: String, def: Boolean): LinearLayout {
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(Color.WHITE)
        bg.cornerRadius = dp(12f).toFloat().toFloat()
        wrap.background = bg
        wrap.setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = dp(8f)
        wrap.layoutParams = lp

        val sw = Switch(this)
        sw.text = title
        sw.textSize = 15f
        sw.setTextColor(Color.parseColor("#22293A"))
        sw.isChecked = prefs.getBoolean(key, def)
        sw.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(key, checked).apply()
        }
        wrap.addView(sw, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val sum = TextView(this)
        sum.text = summary
        sum.textSize = 12f
        sum.setTextColor(Color.parseColor("#94A3B8"))
        sum.setPadding(0, dp(2f), 0, 0)
        wrap.addView(sum)
        return wrap
    }

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()
}