package dev.adam.grokbotglyphs.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterArtTest {
    @Test
    fun everyRestFrameHasTwoVerticalEyes() {
        for (bot in Bot.entries) {
            val grid = CharacterArt.grid(bot, Gaze.CENTER, blink = false)
            assertEquals(CharacterArt.SIZE * CharacterArt.SIZE, grid.size)
            assertEquals("$bot eye count", 16, grid.count { it == CharacterArt.EYE })
            val brightness = CharacterArt.brightnessOf(grid)
            assertTrue(brightness.all { it == 0 || it == CharacterArt.LED_ON })
            assertTrue("$bot has a lit body", brightness.any { it == CharacterArt.LED_ON })
        }
    }

    @Test
    fun thePlaybackLoopBlinksAndThenLooksLeft() {
        val open = CharacterArt.grid(Bot.BURST, 0)
        val blink = CharacterArt.grid(Bot.BURST, 6)
        val lookLeft = CharacterArt.grid(Bot.BURST, 12)
        assertEquals(16, open.count { it == CharacterArt.EYE })
        assertEquals(6, blink.count { it == CharacterArt.EYE })
        assertTrue(eyeMinX(lookLeft) < eyeMinX(open))
    }

    @Test
    fun blinkCollapsesEachEyeToADash() {
        for (bot in Bot.entries) {
            val open = CharacterArt.grid(bot, Gaze.CENTER, blink = false)
            val shut = CharacterArt.grid(bot, Gaze.CENTER, blink = true)
            assertEquals(6, shut.count { it == CharacterArt.EYE })
            shut.forEachIndexed { index, cell ->
                if (cell == CharacterArt.EYE) assertEquals(CharacterArt.EYE, open[index])
            }
        }
    }

    @Test
    fun lookingLeftMovesTheEyesLeft() {
        for (bot in Bot.entries) {
            val rest = eyeMinX(CharacterArt.grid(bot, Gaze.CENTER, blink = false))
            val left = eyeMinX(CharacterArt.grid(bot, Gaze.LEFT, blink = false))
            assertEquals(rest - 1, left)
        }
    }

    @Test
    fun noCharacterHasABadgeOrStar() {
        for (bot in Bot.entries) {
            val grid = CharacterArt.grid(bot, Gaze.CENTER, blink = false)
            assertEquals("$bot badge/star", 0, grid.count { it == CharacterArt.STAR || it == CharacterArt.BADGE })
        }
    }

    @Test
    fun hexBodyHasNoLowerRightNotch() {
        val hex = CharacterArt.grid(Bot.HEX, Gaze.CENTER, blink = false)
        for (y in 0 until CharacterArt.SIZE) {
            val cols = (0 until CharacterArt.SIZE).filter { x -> hex[y * CharacterArt.SIZE + x] != CharacterArt.OFF }
            if (cols.isEmpty()) continue
            assertEquals(
                "hex row $y should be one solid run, got $cols",
                cols.last() - cols.first() + 1,
                cols.size,
            )
        }
    }

    @Test
    fun eyesStayDarkOnTheMatrix() {
        for (bot in Bot.entries) {
            val grid = CharacterArt.grid(bot, Gaze.CENTER, blink = false)
            val brightness = CharacterArt.brightnessOf(grid)
            grid.indices.filter { grid[it] == CharacterArt.EYE }.forEach {
                assertEquals("$bot eye lit", 0, brightness[it])
            }
            assertTrue("$bot has a lit body", brightness.any { it == CharacterArt.LED_ON })
        }
    }

    @Test
    fun thirteenLedPhoneGetsASmallerFrame() {
        val frame = CharacterArt.brightness(Bot.CLOUD, 0)
        val small = CharacterArt.fit(frame, 13)
        assertEquals(13 * 13, small.size)
        assertEquals(frame, CharacterArt.fit(frame, 25))
    }

    @Test
    fun noLitPixelSitsOutsideTheCircle() {
        val maxR2 = CharacterArt.VISIBLE_RADIUS * CharacterArt.VISIBLE_RADIUS
        for (bot in Bot.entries) {
            val poses = listOf(
                Triple(Gaze.CENTER, false, "rest"),
                Triple(Gaze.CENTER, true, "blink"),
                Triple(Gaze.LEFT, false, "left"),
                Triple(Gaze.RIGHT, false, "right"),
                Triple(Gaze.UP, false, "up"),
            )
            for ((gaze, blink, label) in poses) {
                val grid = CharacterArt.grid(bot, gaze, blink)
                val brightness = CharacterArt.brightnessOf(grid)
                brightness.forEachIndexed { index, value ->
                    if (value != 0) {
                        val x = index % CharacterArt.SIZE
                        val y = index / CharacterArt.SIZE
                        val r2 = (x - CharacterArt.CIRCLE_CENTER) * (x - CharacterArt.CIRCLE_CENTER) +
                            (y - CharacterArt.CIRCLE_CENTER) * (y - CharacterArt.CIRCLE_CENTER)
                        assertTrue(
                            "$bot $label lit pixel ($x,$y) is outside the visible circle (r²=$r2 > $maxR2)",
                            CharacterArt.isInsideVisibleCircle(x, y),
                        )
                    }
                }
                // Eyes stay unlit, but they still have to sit on the face.
                grid.forEachIndexed { index, cell ->
                    if (cell != CharacterArt.OFF) {
                        assertTrue(
                            "$bot $label drawn pixel $cell at $index is outside the visible circle",
                            CharacterArt.isInsideVisibleCircle(index),
                        )
                    }
                }
            }
        }
    }

    private fun eyeMinX(grid: IntArray): Int =
        grid.indices.filter { grid[it] == CharacterArt.EYE }.minOf { it % CharacterArt.SIZE }
}
