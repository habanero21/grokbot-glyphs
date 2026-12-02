package dev.adam.grokbotglyphs.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import dev.adam.grokbotglyphs.art.Bot
import dev.adam.grokbotglyphs.art.CharacterArt

@Composable
fun MatrixFace(bot: Bot, frame: Int, size: Dp, modifier: Modifier = Modifier) {
    val grid = CharacterArt.grid(bot, frame)
    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = "${bot.label}, ${bot.role}" },
    ) {
        val cells = CharacterArt.SIZE
        val cell = this.size.minDimension / cells
        val gap = cell * 0.16f
        for (y in 0 until cells) {
            for (x in 0 until cells) {
                val color = Color(CharacterArt.previewColor(bot, grid[y * cells + x]))
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x * cell + gap / 2f, y * cell + gap / 2f),
                    size = Size(cell - gap, cell - gap),
                    cornerRadius = CornerRadius(cell * 0.3f, cell * 0.3f),
                )
            }
        }
    }
}
