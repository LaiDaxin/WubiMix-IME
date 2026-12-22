package com.ldx.wubimix.engine

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.TreeMap

/** 一个候选词：text 词本身，code 命中码，fromWubi 是否来自五笔，weight 词频，
 *  wubiHint 拼音候选附带的最简五笔编码（便于边打边学），五笔候选为 null */
data class Candidate(
    val text: String,
    val code: String,
    val fromWubi: Boolean,
    val weight: Long,
    val wubiHint: String? = null
)

/**
 * 五笔为主、拼音混输引擎。
 * - 五笔86码表（含简码）精确匹配优先；
 * - 拼音精确匹配随后；
 * - 拼音前缀匹配兜底（支持逐渐输入）。
 * 纯 Kotlin 实现，无 Android 依赖，便于 JVM 单元测试。
 */
class MixEngine {

    private val wubi = HashMap<String, MutableList<Candidate>>()
    private val pinyin = TreeMap<String, MutableList<Candidate>>()
    private val codePool = HashMap<String, String>()
    /** 词 → 最简五笔码（同长取词频高者），供拼音候选显示编码提示 */
    private val wubiCodeOf = HashMap<String, String>()
    /** 词 → 最高词频候选，按词字典序排序，供前缀联想（tailMap 连续段） */
    private val wordIndex = TreeMap<String, Candidate>()

    /** 是否允许拼音混输（关闭后仅五笔） */
    var mixPinyin = true

    @Volatile
    var ready = false
        private set

    fun load(wubiStream: InputStream, pinyinStream: InputStream) {
        ready = false
        wubi.clear()
        pinyin.clear()
        codePool.clear()
        wubiCodeOf.clear()
        wordIndex.clear()
        readDict(wubiStream, true)
        readDict(pinyinStream, false)
        for (list in wubi.values) list.sortByDescending { it.weight }
        for (list in pinyin.values) list.sortByDescending { it.weight }
        // 反查表：列表已按词频降序，同长度保留先出现（词频高）的码
        for (list in wubi.values) {
            for (c in list) {
                val prev = wubiCodeOf[c.text]
                if (prev == null || c.code.length < prev.length) wubiCodeOf[c.text] = c.code
            }
        }
        // 联想索引：每词保留词频最高的一条
        for (list in wubi.values) for (c in list) {
            val prev = wordIndex[c.text]
            if (prev == null || c.weight > prev.weight) wordIndex[c.text] = c
        }
        for (list in pinyin.values) for (c in list) {
            val prev = wordIndex[c.text]
            if (prev == null || c.weight > prev.weight) wordIndex[c.text] = c
        }
        ready = true
    }

    private fun readDict(stream: InputStream, isWubi: Boolean) {
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).useLines { lines ->
            for (line in lines) {
                if (line.isEmpty()) continue
                val p = line.split('\t')
                if (p.size < 2) continue
                val text = p[0]
                val rawCode = p[1]
                if (text.isEmpty() || rawCode.isEmpty()) continue
                if (isWubi && rawCode.length > 4) continue
                if (!isWubi && rawCode.length > 20) continue
                val code = codePool.getOrPut(rawCode) { rawCode }
                val w = if (p.size >= 3) p[2].toLongOrNull() ?: 0L else 0L
                val cand = Candidate(text, code, isWubi, w)
                if (isWubi) {
                    wubi.getOrPut(code) { ArrayList(2) }.add(cand)
                } else {
                    pinyin.getOrPut(code) { ArrayList(2) }.add(cand)
                }
            }
        }
    }

    fun wubiExact(code: String): List<Candidate> = wubi[code.lowercase()] ?: emptyList()

    fun pinyinExact(code: String): List<Candidate> = pinyin[code.lowercase()] ?: emptyList()

    /** 混合查询：五笔精确 → 拼音精确 → 拼音前缀（按词频），按词去重，五笔优先 */
    fun query(input: String, limit: Int = 60): List<Candidate> {
        val q = input.lowercase()
        if (q.isEmpty() || !ready) return emptyList()
        val out = ArrayList<Candidate>(limit)
        val seen = HashSet<String>()

        fun addAll(list: List<Candidate>?, withHint: Boolean) {
            if (list == null) return
            for (c in list) {
                if (seen.add(c.text)) {
                    out.add(if (withHint) c.copy(wubiHint = wubiCodeOf[c.text]) else c)
                }
            }
        }

        addAll(wubi[q], false)
        if (mixPinyin) {
            addAll(pinyin[q], true)
            val prefix = ArrayList<Candidate>()
            var keys = 0
            for ((k, v) in pinyin.tailMap(q)) {
                if (!k.startsWith(q)) break
                if (k != q) {
                    prefix.addAll(v)
                    keys++
                }
                if (keys >= 60 || prefix.size >= 240) break
            }
            prefix.sortByDescending { it.weight }
            addAll(prefix, true)
        }
        return if (out.size > limit) out.subList(0, limit).toList() else out
    }

    /** 四码唯一（且无拼音同码冲突）时返回自动上屏候选，否则 null */
    fun autoCommit4(code: String): Candidate? {
        if (code.length != 4) return null
        val w = wubi[code] ?: return null
        val first = w.firstOrNull() ?: return null
        if (w.any { it.text != first.text }) return null
        if (mixPinyin && !pinyin[code].isNullOrEmpty()) return null
        return first
    }

    /** 中文联想：返回以 seed 开头的更长词（词频降序）；不足时回退到末字开头。
     *  拼音来源附最简五笔码提示，五笔来源不带提示。 */
    fun associate(seed: String, limit: Int = 12): List<Candidate> {
        if (!ready || seed.isEmpty()) return emptyList()
        val out = ArrayList<Candidate>()
        val seen = HashSet<String>()
        fun collect(prefix: String) {
            // 扫全前缀连续段（不按字典序截断，避免漏掉字典序靠后的高频词），再按词频排序
            for ((w, c) in wordIndex.tailMap(prefix)) {
                if (!w.startsWith(prefix)) break
                if (w == prefix) continue
                if (seen.add(w)) out.add(c)
            }
        }
        collect(seed)
        if (out.size < limit && seed.length > 1) collect(seed.substring(seed.length - 1))
        out.sortByDescending { it.weight }
        val trimmed = if (out.size > limit) out.subList(0, limit) else out
        return trimmed.map { if (it.fromWubi) it else it.copy(wubiHint = wubiCodeOf[it.text]) }
    }

    fun wubiSize(): Int = wubi.values.sumOf { it.size }
    fun pinyinSize(): Int = pinyin.values.sumOf { it.size }
}