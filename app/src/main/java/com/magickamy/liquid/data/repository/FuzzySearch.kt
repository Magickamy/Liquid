package com.magickamy.liquid.data.repository

/** Typo tolerance for a server search that only matches exact text. */
internal object FuzzySearch {
    fun normalize(text: String): String = text.lowercase()
        .replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ')
        .replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ").trim()

    /** Looser queries to try when the typed one finds little. */
    fun variants(query: String): List<String> {
        val clean = normalize(query)
        val words = clean.split(' ').filter { it.length >= 3 }.sortedByDescending { it.length }
        val longest = words.firstOrNull().orEmpty()
        val pieces = listOf(clean) + words.take(2) +
            listOf(longest.take(4), longest.take(3), longest.takeLast(4))
        return pieces.filter { it.length >= 3 && it != query }.distinct().take(5)
    }

    /** 0..1, comparing the query with the whole title and with runs of its words. */
    fun score(query: String, title: String): Double {
        val q = normalize(query)
        val words = normalize(title).split(' ')
        val size = q.split(' ').size
        val candidates = words.windowed(size.coerceAtMost(words.size)).map { it.joinToString(" ") } +
            words.joinToString(" ")
        return candidates.maxOf { similarity(q, it) }
    }

    private fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val next = IntArray(b.length + 1)
            next[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                next[j] = minOf(next[j - 1] + 1, row[j] + 1, row[j - 1] + cost)
            }
            row = next
        }
        return 1.0 - row[b.length].toDouble() / maxOf(a.length, b.length)
    }
}
