package dev.adam.grokbotglyphs

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.adam.grokbotglyphs.ui.GrokGlyphScreen
import dev.adam.grokbotglyphs.ui.GrokGlyphTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GrokGlyphTheme {
                GrokGlyphScreen()
            }
        }
    }
}
