package dev.adam.grokbotglyphs.match

import dev.adam.grokbotglyphs.art.Bot

/**
 * Picks a bot from whatever text a notification actually carried.
 * Matching is case-insensitive, on word boundaries, and the longest alias wins
 * so a longer alias beats a shorter one, and "cloud" does not fire inside "cloudy".
 * A tie keeps the earlier bot in [Bot.entries].
 */
object AgentMatcher {
    fun match(blob: String, aliases: Map<Bot, List<String>>): Bot? {
        val haystack = " ${normalize(blob)} "
        var winner: Bot? = null
        var best = -1
        for (bot in Bot.entries) {
            for (alias in aliases[bot].orEmpty()) {
                val needle = normalize(alias)
                if (needle.isEmpty()) continue
                if (!haystack.contains(" $needle ")) continue
                if (needle.length > best) {
                    best = needle.length
                    winner = bot
                }
            }
        }
        return winner
    }

    fun normalize(raw: String): String = raw
        .lowercase()
        .replace('·', ' ')
        .replace(Regex("[^a-z0-9.]+"), " ")
        .trim()
        .replace(Regex(" +"), " ")

    fun splitList(raw: String): List<String> = raw
        .split(',', '\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    fun joinList(items: List<String>): String = items.joinToString(", ")
}
