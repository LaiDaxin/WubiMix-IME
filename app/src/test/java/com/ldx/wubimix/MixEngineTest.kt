package com.ldx.wubimix

import com.ldx.wubimix.engine.Calc
import com.ldx.wubimix.engine.MixEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class MixEngineTest {

    companion object {
        private lateinit var engine: MixEngine
        private var loadMs = 0L

        @BeforeClass
        @JvmStatic
        fun setup() {
            engine = MixEngine()
            val wubi = File("src/main/assets/dict/wubi86.txt")
            val pinyin = File("src/main/assets/dict/pinyin.txt")
            assertTrue("词库文件缺失: ${wubi.absolutePath}", wubi.exists())
            assertTrue("词库文件缺失: ${pinyin.absolutePath}", pinyin.exists())
            val t0 = System.currentTimeMillis()
            wubi.inputStream().use { w -> pinyin.inputStream().use { p -> engine.load(w, p) } }
            loadMs = System.currentTimeMillis() - t0
            println("词典加载耗时: ${loadMs}ms, 五笔条目=${engine.wubiSize()}, 拼音条目=${engine.pinyinSize()}")
        }
    }

    @Test
    fun loadPerformance() {
        assertTrue("加载过慢: ${loadMs}ms", loadMs < 8000)
        assertTrue(engine.wubiSize() > 100000)
        assertTrue(engine.pinyinSize() > 150000)
    }

    @Test
    fun wubiFullCode() {
        val r = engine.query("trnt")
        assertTrue(r.isNotEmpty())
        assertEquals("我", r[0].text)
        assertTrue(r[0].fromWubi)
    }

    @Test
    fun wubiSimpleCode() {
        // 一级简码：我=q
        val r = engine.query("q")
        assertTrue(r.isNotEmpty())
        assertEquals("我", r[0].text)
        assertTrue(r[0].fromWubi)
    }

    @Test
    fun wubiPhrase() {
        val r = engine.query("wqvb")
        assertTrue(r.any { it.text == "你好" && it.fromWubi })
    }

    @Test
    fun pinyinWord() {
        val r = engine.query("nihao")
        assertTrue("nihao 应命中 你好", r.any { it.text == "你好" })
    }

    @Test
    fun pinyinPrefix() {
        val r = engine.query("niha")
        assertTrue("niha 前缀应命中 你好", r.any { it.text == "你好" })
    }

    @Test
    fun pinyinCommonWords() {
        assertTrue(engine.query("women").any { it.text == "我们" })
        assertTrue(engine.query("shurufa").any { it.text == "输入法" })
    }

    @Test
    fun wubiPriorityOverPinyin() {
        // "wo" 若存在五笔候选则必须排在拼音候选之前
        val r = engine.query("wo")
        val wubiIdx = r.indexOfFirst { it.fromWubi }
        val pyIdx = r.indexOfFirst { !it.fromWubi }
        if (wubiIdx >= 0 && pyIdx >= 0) {
            assertTrue("五笔候选必须先于拼音候选", wubiIdx < pyIdx)
        }
        assertTrue("wo 至少应命中拼音 我", r.any { it.text == "我" })
    }

    @Test
    fun mixOffOnlyWubi() {
        engine.mixPinyin = false
        try {
            val r = engine.query("nihao")
            assertTrue(r.all { it.fromWubi })
            assertFalse(r.any { it.text == "你好" && !it.fromWubi })
            // 纯五笔仍可查
            assertEquals("我", engine.query("trnt")[0].text)
        } finally {
            engine.mixPinyin = true
        }
    }

    @Test
    fun autoCommitUnique() {
        // ggll 唯一命中 一，且拼音无同码冲突
        val c = engine.autoCommit4("ggll")
        assertNotNull(c)
        assertEquals("一", c!!.text)
        // 非四码不自动上屏
        assertEquals(null, engine.autoCommit4("ggl"))
        // 多候选（trnt: 我/特性）不自动上屏
        assertEquals(null, engine.autoCommit4("trnt"))
        // 多候选（wqvb: 你好/您好）不自动上屏
        assertEquals(null, engine.autoCommit4("wqvb"))
    }

    @Test
    fun querySpeed() {
        val inputs = listOf("w", "wo", "women", "nihao", "trnt", "shurufa", "woaini", "zhongguo")
        val t0 = System.nanoTime()
        repeat(100) {
            for (s in inputs) engine.query(s)
        }
        val avgMs = (System.nanoTime() - t0) / 1e6 / (100 * inputs.size)
        println("平均查询耗时: ${avgMs}ms")
        assertTrue("查询过慢: ${avgMs}ms", avgMs < 30)
    }

    @Test
    fun dedupByText() {
        val r = engine.query("wo")
        val texts = r.map { it.text }
        assertEquals(texts.size, texts.toSet().size)
    }

    @Test
    fun pinyinShowsWubiHint() {
        // 拼音候选附带最简五笔编码
        val nh = engine.query("nihao").first { it.text == "你好" && !it.fromWubi }
        assertEquals("wqvb", nh.wubiHint)
        val women = engine.query("women").first { it.text == "我们" }
        assertFalse(women.fromWubi)
        assertNotNull(women.wubiHint)
        assertTrue(women.wubiHint!!.length <= 4)
        // 五笔候选不带提示
        val w = engine.query("wqvb").first { it.text == "你好" }
        assertTrue(w.fromWubi)
        assertEquals(null, w.wubiHint)
    }

    @Test
    fun calcEvaluate() {
        assertEquals(2.0, Calc.evaluate("1+1")!!, 1e-9)
        assertEquals(14.0, Calc.evaluate("2+3×4")!!, 1e-9)
        assertEquals(2.0, Calc.evaluate("8÷4")!!, 1e-9)
        assertEquals(1.5, Calc.evaluate("1．5")!!, 1e-9)
        assertEquals(7.0, Calc.evaluate("1+2×3")!!, 1e-9)
        // 不完整 / 除零 / 双小数点 均不可求值
        assertNull(Calc.evaluate("1+"))
        assertNull(Calc.evaluate("1÷0"))
        assertNull(Calc.evaluate("1.2.3"))
        assertNull(Calc.evaluate(""))
        // 格式化：整数无小数点，小数去尾零
        assertEquals("2", Calc.format(2.0))
        assertEquals("0.3333333333", Calc.format(1.0 / 3.0))
    }

    @Test
    fun associateWords() {
        val r = engine.associate("我")
        assertTrue("我 应有联想", r.isNotEmpty())
        assertTrue(r.any { it.text == "我们" })
        assertTrue(r.all { it.text != "我" })
        // 整词联想不足时回退末字
        val r2 = engine.associate("你好")
        assertTrue(r2.isNotEmpty())
    }
}