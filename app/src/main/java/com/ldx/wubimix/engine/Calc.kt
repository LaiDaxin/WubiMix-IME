package com.ldx.wubimix.engine

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 计算器式算式求值：支持 + - × ÷（兼容 * /）与小数（．或 .），乘除优先于加减、左结合。
 * 非法 / 不完整（尾随运算符）/ 除零 / 非有限 一律返回 null。
 * 纯 Kotlin、无 Android 依赖，便于 JVM 单元测试。
 */
object Calc {

    /** 求值；无法求值返回 null */
    fun evaluate(expr: String): Double? {
        val p = Parser(expr)
        val v = p.parseExpr()
        if (!p.atEnd()) return null
        return if (v.isFinite()) v else null
    }

    /** 结果格式化：整数不带小数点，小数最多 10 位并去掉末尾 0 */
    fun format(v: Double): String =
        BigDecimal.valueOf(v).setScale(10, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    private class Parser(val s: String) {
        var i = 0
        fun atEnd(): Boolean = i >= s.length
        fun peek(): Char = if (i < s.length) s[i] else Char.MIN_VALUE

        fun parseExpr(): Double {
            var v = parseTerm()
            while (true) {
                val c = peek()
                if (c == '+' || c == '-') {
                    i++
                    val r = parseTerm()
                    v = if (c == '+') v + r else v - r
                } else break
            }
            return v
        }

        fun parseTerm(): Double {
            var v = parseFactor()
            while (true) {
                val c = peek()
                if (c == '×' || c == '÷' || c == '*' || c == '/') {
                    i++
                    val r = parseFactor()
                    v = if (c == '×' || c == '*') v * r else v / r
                } else break
            }
            return v
        }

        fun parseFactor(): Double {
            val c = peek()
            if (c == '+' || c == '-') {
                i++
                val v = parseFactor()
                return if (c == '-') -v else v
            }
            return parseNumber()
        }

        fun parseNumber(): Double {
            val start = i
            var dot = false
            while (i < s.length) {
                val c = s[i]
                if (c in '0'..'9') i++
                else if ((c == '.' || c == '．') && !dot) {
                    dot = true; i++
                } else break
            }
            if (i == start) return Double.NaN
            return s.substring(start, i).replace('．', '.').toDoubleOrNull() ?: Double.NaN
        }
    }
}