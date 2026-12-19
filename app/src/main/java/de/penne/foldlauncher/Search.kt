package de.penne.foldlauncher

import java.text.Normalizer

/** Ranks names against a query: prefix beats word start beats initials beats substring beats loose match. */
object Search {
    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase().replace("ß", "ss"), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    /** 0 means no match. */
    fun score(name: String, query: String): Int {
        val q = normalize(query).trim()
        if (q.isEmpty()) return 0
        val n = normalize(name)
        val words = n.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        return when {
            n == q -> 100
            n.startsWith(q) -> 80
            words.any { it.startsWith(q) } -> 60
            q.length >= 2 && words.joinToString("") { it.take(1) }.startsWith(q) -> 50
            n.contains(q) -> 40
            q.length >= 3 && isSubsequence(q, n) -> 10
            else -> 0
        }
    }

    private fun isSubsequence(q: String, n: String): Boolean {
        var i = 0
        for (c in n) if (i < q.length && c == q[i]) i++
        return i == q.length
    }

    /** Items with a positive score, best first, ties alphabetically. */
    fun <T> rank(items: List<T>, query: String, nameOf: (T) -> String): List<T> =
        items.map { it to score(nameOf(it), query) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<T, Int>> { it.second }.thenBy { normalize(nameOf(it.first)) })
            .map { it.first }
}
