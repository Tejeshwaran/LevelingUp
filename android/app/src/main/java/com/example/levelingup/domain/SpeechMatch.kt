// Compares what the speech recogniser heard with the sentence you should say.
// Ported from the old Unterwegs app (GermanTeach/app/src/lib/speechMatch.ts): word by word, forgiving about
// capitals, punctuation, ß/ss, numbers as digits, and one small slip in longer words. Umlaut slips are never forgiven.
package com.example.levelingup.domain

import java.text.Normalizer
import java.util.Locale

data class MatchWord(val text: String, val ok: Boolean?)

data class Match(val words: List<MatchWord>, val score: Double, val pass: Boolean)

object SpeechMatch {
    /** At least this share of the words, and all of them in short sentences. */
    const val PASS = 0.8

    private val ONES = listOf(
        "null", "eins", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun", "zehn", "elf", "zwölf",
        "dreizehn", "vierzehn", "fünfzehn", "sechzehn", "siebzehn", "achtzehn", "neunzehn",
    )
    private val TENS = listOf("", "", "zwanzig", "dreißig", "vierzig", "fünfzig", "sechzig", "siebzig", "achtzig", "neunzig")

    private fun unit(n: Int) = if (n == 1) "ein" else ONES[n]

    private fun below100(n: Int): String {
        if (n < 20) return ONES[n]
        val u = n % 10
        return if (u != 0) "${unit(u)}und${TENS[n / 10]}" else TENS[n / 10]
    }

    private fun below1000(n: Int): String {
        val h = n / 100
        val r = n % 100
        return (if (h != 0) "${unit(h)}hundert" else "") + (if (r != 0 || h == 0) below100(r) else "")
    }

    /** How a number can be said: 1998 → "eintausendneunhundertachtundneunzig" and "neunzehnhundertachtundneunzig". */
    fun numberWords(n: Int): List<String> {
        if (n < 0 || n > 999_999) return listOf(n.toString())
        if (n < 1000) return listOf(below1000(n))
        val th = n / 1000
        val r = n % 1000
        val forms = mutableListOf("${if (th == 1) "ein" else below1000(th)}tausend${if (r != 0) below1000(r) else ""}")
        if (th == 1) forms += "tausend${if (r != 0) below1000(r) else ""}"
        if (n in 1100..1999) forms += "${below100(n / 100)}hundert${if (n % 100 != 0) below100(n % 100) else ""}"
        return forms
    }

    /** Lower case, ß = ss, no punctuation or apostrophes, digits joined ("1.000" → "1000"). */
    fun words(text: String): List<String> =
        Normalizer.normalize(text, Normalizer.Form.NFC).lowercase(Locale.GERMAN)
            .replace("ß", "ss")
            .replace(Regex("(\\d)[.’'](?=\\d{3}\\b)"), "$1")
            .replace(Regex("['’]"), "")
            .replace(Regex("(\\p{L})(\\d)"), "$1 $2")
            .replace(Regex("(\\d)(\\p{L})"), "$1 $2")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() }

    private fun forms(word: String): List<String> =
        if (word.all { it.isDigit() } && word.length <= 6) numberWords(word.toInt()) else listOf(word)

    private fun distance(a: String, b: String): Int {
        val row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = row[0]
            row[0] = i
            for (j in 1..b.length) {
                val keep = row[j]
                row[j] = minOf(row[j] + 1, row[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = keep
            }
        }
        return row[b.length]
    }

    private val ALSO = mapOf("gern" to listOf("gerne"), "gerne" to listOf("gern"))

    private fun plain(s: String) = s.replace('ä', 'a').replace('ö', 'o').replace('ü', 'u')

    /** Same word, allowing one slip in words of 6+ letters and two in words of 10+. Umlaut slips change the word. */
    private fun same(target: String, heard: String): Boolean = forms(heard).any { h ->
        if (h == target || ALSO[target]?.contains(h) == true) return@any true
        val slips = when {
            target.length >= 10 -> 2
            target.length >= 6 -> 1
            else -> 0
        }
        if (slips == 0) return@any false
        if (plain(h) == plain(target)) return@any false
        distance(target, h) <= slips
    }

    /** The recogniser may split or join words differently: "telefon nummer" ↔ "telefonnummer", "gehts" → "geht es". */
    private fun alignSplits(got: List<String>, target: List<String>): List<String> {
        fun joined(first: String, second: String, whole: String) = whole == first + second || (second == "es" && whole == "${first}s")
        val out = mutableListOf<String>()
        var j = 0
        while (j < got.size) {
            val a = got[j]
            val b = got.getOrNull(j + 1)
            if (b != null && a !in target && b !in target && (a + b) in target) {
                out += a + b
                j += 2
                continue
            }
            val pair = if (a in target) -1 else target.indices.firstOrNull { i -> i + 1 < target.size && joined(target[i], target[i + 1], a) } ?: -1
            if (pair >= 0) {
                out += target[pair]
                out += target[pair + 1]
                j++
                continue
            }
            // A number said digit by digit that the recogniser wrote as "347".
            val digits = if (Regex("^\\d{2,6}$").matches(a)) a.map { ONES[it.digitToInt()] } else null
            val at = digits?.let { d -> target.indices.firstOrNull { i -> d.indices.all { k -> target.getOrNull(i + k) == d[k] } } } ?: -1
            if (digits != null && at >= 0) out.addAll(digits) else out += a
            j++
        }
        return out
    }

    fun match(sentence: String, heard: String): Match {
        val shown = sentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val target = shown.flatMapIndexed { at, w -> words(w).map { it to at } }
        val got = alignSplits(words(heard), target.map { it.first })

        // Longest common subsequence with forgiving word equality.
        val n = target.size
        val m = got.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0) {
            dp[i][j] = if (same(target[i].first, got[j])) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
        val hit = BooleanArray(n)
        var i = 0
        var j = 0
        while (i < n && j < m) {
            if (same(target[i].first, got[j]) && dp[i][j] == dp[i + 1][j + 1] + 1) {
                hit[i] = true; i++; j++
            } else if (dp[i + 1][j] >= dp[i][j + 1]) i++ else j++
        }
        val matched = hit.count { it }
        val score = if (n > 0) matched.toDouble() / n else 0.0
        val wordsOk = shown.mapIndexed { k, text ->
            val mine = target.indices.filter { target[it].second == k }.map { hit[it] }
            MatchWord(text, if (mine.isEmpty()) null else mine.all { it })
        }
        // Short sentences need every word; a long ramble that happens to contain the words does not count.
        val pass = n > 0 && (if (n <= 4) matched == n else score >= PASS) && m <= n + 3
        return Match(wordsOk, score, pass)
    }
}
