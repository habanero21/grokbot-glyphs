package dev.adam.grokbotglyphs.match

import dev.adam.grokbotglyphs.art.Bot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AgentMatcherTest {
    private val aliases = Bot.entries.associateWith { it.defaultAliases }

    @Test
    fun shapeNamesMatchTheRightCharacter() {
        assertEquals(Bot.HEX, AgentMatcher.match("Hex", aliases))
        assertEquals(Bot.CLOUD, AgentMatcher.match("Cloud · red shape", aliases))
        assertEquals(Bot.BURST, AgentMatcher.match("Burst\nStarting on the glyph", aliases))
        assertEquals(Bot.DROP, AgentMatcher.match("Drop\nApprove the branch", aliases))
        assertEquals(Bot.TRIANGLE, AgentMatcher.match("Triangle is taking care of the deploy", aliases))
    }

    @Test
    fun longestAliasWinsAndWordsDoNotMatchInsideOtherWords() {
        val custom = aliases + (Bot.BURST to listOf("burst", "burst code"))
        assertEquals(Bot.BURST, AgentMatcher.match("burst code finished", custom))
        assertNull(AgentMatcher.match("the cloudy sky needs a new icon", aliases))
        assertNull(AgentMatcher.match("hexagon sent a note", aliases))
        assertEquals(Bot.TRIANGLE, AgentMatcher.match("Triangle asked Cloud to wait", aliases))
    }

    @Test
    fun emptyAndUnknownTextMatchNobody() {
        assertNull(AgentMatcher.match("", aliases))
        assertNull(AgentMatcher.match("squash merge is ready", aliases))
    }
}
