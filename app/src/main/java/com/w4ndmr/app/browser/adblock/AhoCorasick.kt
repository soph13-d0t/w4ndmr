package com.w4ndmr.app.browser.adblock

/**
 * Literal multi-pattern matcher. Filter lists are indexed by a required literal run so a
 * request only visits the handful of rules whose literal actually occurs in the URL,
 * instead of scanning every rule in the list.
 */
internal class AhoCorasick {

    private val next = ArrayList<HashMap<Char, Int>>().apply { add(HashMap()) }
    private val fail = ArrayList<Int>().apply { add(0) }
    private val output = ArrayList<MutableList<Int>>().apply { add(ArrayList()) }
    private var built = false

    val isEmpty: Boolean get() = size == 0

    private val size: Int get() = output.sumOf { it.size }

    fun add(pattern: String, ruleIndex: Int) {
        require(!built) { "add() after build()" }
        var node = 0
        for (char in pattern) {
            node = next[node].getOrPut(char) {
                next.add(HashMap())
                fail.add(0)
                output.add(ArrayList())
                next.size - 1
            }
        }
        output[node].add(ruleIndex)
    }

    fun build() {
        if (built) return
        val queue = ArrayDeque<Int>()
        for ((_, child) in next[0]) {
            fail[child] = 0
            queue.add(child)
        }
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val nodeFail = fail[node]
            output[node].addAll(output[nodeFail])
            for ((char, child) in next[node]) {
                var candidate = nodeFail
                while (candidate != 0 && char !in next[candidate]) {
                    candidate = fail[candidate]
                }
                fail[child] = next[candidate][char]?.takeIf { it != child } ?: 0
                queue.add(child)
            }
        }
        built = true
    }

    /** Returns every rule index whose literal occurs in [text]. */
    fun find(text: String): List<Int> {
        if (!built) build()
        if (output.size == 1) return emptyList()
        val hits = LinkedHashSet<Int>()
        var node = 0
        for (char in text) {
            while (node != 0 && char !in next[node]) {
                node = fail[node]
            }
            node = next[node][char] ?: 0
            if (output[node].isNotEmpty()) hits.addAll(output[node])
        }
        return hits.toList()
    }
}
