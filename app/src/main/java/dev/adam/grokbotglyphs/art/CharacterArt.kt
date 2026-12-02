package dev.adam.grokbotglyphs.art

/**
 * Five 25×25 characters. The body is a pixel mask in [Silhouettes]. Eyes
 * are drawn on top so they can blink and look around.
 *
 * The Phone (3) matrix is a single brightness per LED, not a colour screen.
 * [brightnessOf] lights the body at [LED_ON] and leaves the eyes dark.
 * [previewColor] is only for the phone screen and the preview sheet.
 */
enum class Bot(
    val label: String,
    val role: String,
    val bodyColor: Int,
    val badgeColor: Int,
    val starColor: Int,
    val eyeColor: Int,
    val mask: List<String>,
    val defaultAliases: List<String>,
) {
    HEX(
        label = "Hex",
        role = "Orange rounded hex",
        bodyColor = 0xFFE85D14.toInt(),
        badgeColor = 0xFFFFB040.toInt(),
        starColor = 0xFFFFF4D6.toInt(),
        eyeColor = 0xFF140C0A.toInt(),
        mask = Silhouettes.HEX,
        defaultAliases = listOf("hex"),
    ),
    CLOUD(
        label = "Cloud",
        role = "Red cloud",
        bodyColor = 0xFFDC3030.toInt(),
        badgeColor = 0xFFDC3030.toInt(),
        starColor = 0xFFFFF4D6.toInt(),
        eyeColor = 0xFF1C0C0C.toInt(),
        mask = Silhouettes.CLOUD,
        defaultAliases = listOf("cloud"),
    ),
    BURST(
        label = "Burst",
        role = "Orange burst",
        bodyColor = 0xFFF2A324.toInt(),
        badgeColor = 0xFFF2A324.toInt(),
        starColor = 0xFFFFF4D6.toInt(),
        eyeColor = 0xFF241408.toInt(),
        mask = Silhouettes.BURST,
        defaultAliases = listOf("burst"),
    ),
    DROP(
        label = "Drop",
        role = "Blue droplet",
        bodyColor = 0xFF247AE8.toInt(),
        badgeColor = 0xFF247AE8.toInt(),
        starColor = 0xFFFFF4D6.toInt(),
        eyeColor = 0xFF081224.toInt(),
        mask = Silhouettes.DROP,
        defaultAliases = listOf("drop"),
    ),
    TRIANGLE(
        label = "Triangle",
        role = "Brown rounded triangle",
        bodyColor = 0xFF96623E.toInt(),
        badgeColor = 0xFF96623E.toInt(),
        starColor = 0xFFFFF4D6.toInt(),
        eyeColor = 0xFF1C100A.toInt(),
        mask = Silhouettes.TRIANGLE,
        defaultAliases = listOf("triangle"),
    ),
}

enum class Gaze(val dx: Int, val dy: Int) {
    CENTER(0, 0),
    LEFT(-1, 0),
    RIGHT(1, 0),
    UP(0, -1),
}

object CharacterArt {
    const val SIZE = 25
    const val LED_ON = 2047

    /** Centre of the 25×25 grid. The Phone (3) matrix is a circle of radius 12 around this pixel. */
    const val CIRCLE_CENTER = 12
    const val CIRCLE_RADIUS = 12
    /** Lit pixels must stay this many LEDs inside [CIRCLE_RADIUS]. */
    const val CIRCLE_MARGIN = 2
    const val VISIBLE_RADIUS = CIRCLE_RADIUS - CIRCLE_MARGIN

    const val OFF = 0
    const val BODY = 1
    const val EYE = 2
    const val BADGE = 3
    const val STAR = 4

    const val FRAME_MS = 120L

    private val oval = listOf(
        1 to 0,
        0 to 1, 1 to 1, 2 to 1,
        0 to 2, 1 to 2, 2 to 2,
        1 to 3,
    )
    private val slit = listOf(0 to 2, 1 to 2, 2 to 2)

    /** Left column and top row of the left eye. The right eye starts five columns over. */
    private val anchor = mapOf(
        Bot.HEX to (8 to 7),
        Bot.CLOUD to (8 to 8),
        Bot.BURST to (9 to 9),
        Bot.DROP to (8 to 12),
        Bot.TRIANGLE to (9 to 11),
    )

    private val cycle = listOf(
        Pose(Gaze.CENTER, blink = false, hold = 6),
        Pose(Gaze.CENTER, blink = true, hold = 1),
        Pose(Gaze.CENTER, blink = false, hold = 5),
        Pose(Gaze.LEFT, blink = false, hold = 4),
        Pose(Gaze.CENTER, blink = false, hold = 2),
        Pose(Gaze.RIGHT, blink = false, hold = 4),
        Pose(Gaze.UP, blink = false, hold = 3),
        Pose(Gaze.CENTER, blink = false, hold = 2),
        Pose(Gaze.CENTER, blink = true, hold = 1),
        Pose(Gaze.CENTER, blink = false, hold = 4),
    )

    private val cycleLength = cycle.sumOf { it.hold }
    private val base = Bot.entries.associateWith { parse(it.mask) }

    fun grid(bot: Bot, frame: Int): IntArray {
        val pose = poseAt(frame)
        return grid(bot, pose.gaze, pose.blink)
    }

    fun grid(bot: Bot, gaze: Gaze, blink: Boolean): IntArray {
        val out = base.getValue(bot).copyOf()
        val (ax, ay) = anchor.getValue(bot)
        val shape = if (blink) slit else oval
        val origins = intArrayOf(ax + gaze.dx, ax + 5 + gaze.dx)
        for (originX in origins) {
            val originY = ay + gaze.dy
            for ((dx, dy) in shape) {
                val x = originX + dx
                val y = originY + dy
                if (x !in 0 until SIZE || y !in 0 until SIZE) continue
                val index = y * SIZE + x
                if (out[index] != OFF) out[index] = EYE
            }
        }
        return out
    }

    fun brightness(bot: Bot, frame: Int): IntArray = brightnessOf(grid(bot, frame))

    fun brightnessOf(grid: IntArray): IntArray = IntArray(grid.size) { index ->
        if (grid[index] == BODY || grid[index] == BADGE) LED_ON else 0
    }

    /**
     * Nearest-neighbour fit. Phone (3) is 25. [Common.getDeviceMatrixLength]
     * reports 13 on Phone (4a) Pro; the art is authored for 25 and will look coarse there.
     */
    fun fit(frame: IntArray, length: Int): IntArray {
        if (length == SIZE || length <= 0) return frame
        val out = IntArray(length * length)
        for (y in 0 until length) {
            val sourceY = y * SIZE / length
            for (x in 0 until length) {
                val sourceX = x * SIZE / length
                out[y * length + x] = frame[sourceY * SIZE + sourceX]
            }
        }
        return out
    }

    fun poseAt(frame: Int): Pose {
        val tick = frame.mod(cycleLength)
        var cursor = 0
        for (pose in cycle) {
            cursor += pose.hold
            if (tick < cursor) return pose
        }
        return cycle.first()
    }

    /**
     * True if this LED is at least [CIRCLE_MARGIN] pixels inside the
     * circular visible area. The four corners of the 25×25 grid are outside
     * the circle and cannot be seen on the Phone (3).
     */
    fun isInsideVisibleCircle(x: Int, y: Int): Boolean {
        val dx = x - CIRCLE_CENTER
        val dy = y - CIRCLE_CENTER
        return dx * dx + dy * dy <= VISIBLE_RADIUS * VISIBLE_RADIUS
    }

    fun isInsideVisibleCircle(index: Int): Boolean =
        isInsideVisibleCircle(index % SIZE, index / SIZE)

    fun previewColor(bot: Bot, cell: Int): Int = when (cell) {
        BODY -> bot.bodyColor
        BADGE -> bot.badgeColor
        STAR -> bot.starColor
        EYE -> bot.eyeColor
        else -> 0xFF121212.toInt()
    }

    private fun parse(rows: List<String>): IntArray {
        require(rows.size == SIZE) { "expected $SIZE rows, got ${rows.size}" }
        val out = IntArray(SIZE * SIZE)
        rows.forEachIndexed { y, row ->
            require(row.length == SIZE) { "row $y has ${row.length} columns" }
            row.forEachIndexed { x, pixel ->
                out[y * SIZE + x] = when (pixel) {
                    '.' -> OFF
                    '#' -> BODY
                    '+' -> BADGE
                    '*' -> STAR
                    else -> error("unknown pixel '$pixel'")
                }
            }
        }
        return out
    }

    data class Pose(val gaze: Gaze, val blink: Boolean, val hold: Int)
}
