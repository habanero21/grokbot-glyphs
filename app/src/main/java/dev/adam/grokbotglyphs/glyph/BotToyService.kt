package dev.adam.grokbotglyphs.glyph

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.util.Log
import com.nothing.ketchum.GlyphMatrixManager
import com.nothing.ketchum.GlyphToy
import dev.adam.grokbotglyphs.art.Bot
import dev.adam.grokbotglyphs.art.CharacterArt
import dev.adam.grokbotglyphs.art.Gaze

/**
 * One Glyph Toy. Nothing binds the service while the toy is the one selected
 * with the Glyph button, and unbinds it when the user moves on.
 * A long press winks. These toys are not AOD toys: the matrix shows them while
 * the toy is selected, not as the always-on clock.
 */
abstract class BotToyService(private val bot: Bot) : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val holder = "toy:${bot.name}"
    private var frame = 0
    private var running = false
    private var winkUntil = 0

    private val events = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            if (msg.what != GlyphToy.MSG_GLYPH_TOY) {
                super.handleMessage(msg)
                return
            }
            val event = msg.data?.getString(GlyphToy.MSG_GLYPH_TOY_DATA)
            if (event == GlyphToy.EVENT_CHANGE) {
                winkUntil = frame + 2
            }
        }
    }
    private val messenger = Messenger(events)

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            if (!GlyphController.appPlaybackActive()) {
                val session = session
                val length = length
                if (session != null && length > 0) {
                    val cells = if (frame < winkUntil) {
                        CharacterArt.grid(bot, Gaze.CENTER, blink = true)
                    } else {
                        CharacterArt.grid(bot, frame)
                    }
                    val brightness = CharacterArt.fit(CharacterArt.brightnessOf(cells), length)
                    try {
                        session.setMatrixFrame(brightness)
                    } catch (error: Exception) {
                        Log.w(TAG, "${bot.label} frame", error)
                    }
                }
            }
            frame += 1
            main.postDelayed(this, CharacterArt.FRAME_MS)
        }
    }

    private var session: GlyphMatrixManager? = null
    private var length = 0
    private var bindGeneration = 0

    override fun onBind(intent: Intent?): IBinder {
        Log.i(TAG, "bind ${bot.label}")
        val my = ++bindGeneration
        running = true
        frame = 0
        winkUntil = 0
        GlyphController.acquire(
            context = this,
            holder = holder,
            onReady = { manager, matrixLength ->
                if (my != bindGeneration || !running) return@acquire
                session = manager
                length = matrixLength
                main.removeCallbacks(tick)
                main.post(tick)
            },
            onError = { detail ->
                if (my != bindGeneration) return@acquire
                Log.e(TAG, detail)
                GlyphStatus.report(detail)
            },
        )
        return messenger.binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Log.i(TAG, "unbind ${bot.label}")
        stopToy()
        return false
    }

    override fun onDestroy() {
        stopToy()
        super.onDestroy()
    }

    private fun stopToy() {
        bindGeneration += 1
        running = false
        main.removeCallbacks(tick)
        session = null
        length = 0
        GlyphController.release(holder)
    }

    private companion object {
        const val TAG = "GrokBotGlyph"
    }
}

class HexToyService : BotToyService(Bot.HEX)
class CloudToyService : BotToyService(Bot.CLOUD)
class BurstToyService : BotToyService(Bot.BURST)
class DropToyService : BotToyService(Bot.DROP)
class TriangleToyService : BotToyService(Bot.TRIANGLE)
