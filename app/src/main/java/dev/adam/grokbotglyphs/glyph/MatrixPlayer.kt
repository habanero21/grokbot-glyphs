package dev.adam.grokbotglyphs.glyph

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.nothing.ketchum.GlyphException
import com.nothing.ketchum.GlyphMatrixManager
import dev.adam.grokbotglyphs.art.Bot
import dev.adam.grokbotglyphs.art.CharacterArt

/**
 * Plays one character on the matrix from the app side, using
 * [GlyphMatrixManager.setAppMatrixFrame]. Toys keep using [setMatrixFrame].
 * Nothing documents setAppMatrixFrame for system builds dated 20250801 or later.
 * If that call throws, the player tries setMatrixFrame once and records which path ran.
 */
object MatrixPlayer {
    private const val TAG = "GrokBotGlyph"
    private val main = Handler(Looper.getMainLooper())
    private var token = 0
    private var wakeLock: PowerManager.WakeLock? = null
    private var activeHolder: String? = null

    fun play(context: Context, bot: Bot, durationMs: Long, reason: String) {
        val appContext = context.applicationContext
        val my = ++token
        activeHolder?.let { GlyphController.release(it) }
        val holder = "app:$reason"
        activeHolder = holder
        acquireWakeLock(appContext, durationMs)
        val started = System.currentTimeMillis()
        GlyphStatus.report("Asking the matrix to play ${bot.label}…")
        GlyphController.acquire(
            context = appContext,
            holder = holder,
            onReady = { manager, length ->
                if (my != token) return@acquire
                var frame = 0
                var fellBack = false
                val tick = object : Runnable {
                    override fun run() {
                        if (my != token) return
                        val brightness = CharacterArt.fit(CharacterArt.brightness(bot, frame), length)
                        if (!postFrame(manager, brightness, fellBack)) {
                            fellBack = true
                            if (!postFrame(manager, brightness, alreadyFellBack = true)) {
                                GlyphStatus.report("The matrix rejected a frame for ${bot.label}.")
                                stop(my, holder)
                                return
                            }
                        }
                        frame += 1
                        val elapsed = System.currentTimeMillis() - started
                        if (elapsed < durationMs) {
                            main.postDelayed(this, CharacterArt.FRAME_MS)
                        } else {
                            GlyphStatus.report("Played ${bot.label}, then released the matrix.")
                            stop(my, holder)
                        }
                    }
                }
                main.post(tick)
            },
            onError = { detail ->
                if (my != token) return@acquire
                GlyphStatus.report(detail)
                stop(my, holder)
            },
        )
        main.postDelayed({
            if (my == token) {
                GlyphStatus.report("Stopped ${bot.label} after the safety timer.")
                stop(my, holder)
            }
        }, durationMs + 1_000)
    }

    fun stop() {
        token += 1
        val holder = activeHolder
        activeHolder = null
        main.removeCallbacksAndMessages(null)
        holder?.let { GlyphController.release(it) }
        releaseWakeLock()
    }

    private fun stop(my: Int, holder: String) {
        if (my != token) return
        token += 1
        if (activeHolder == holder) activeHolder = null
        main.removeCallbacksAndMessages(null)
        GlyphController.release(holder)
        releaseWakeLock()
    }

    private fun postFrame(manager: GlyphMatrixManager, frame: IntArray, alreadyFellBack: Boolean): Boolean {
        return try {
            if (alreadyFellBack) {
                manager.setMatrixFrame(frame)
            } else {
                manager.setAppMatrixFrame(frame)
                GlyphController.markAppLayerOpen()
            }
            true
        } catch (error: GlyphException) {
            Log.w(TAG, "frame rejected fallback=$alreadyFellBack", error)
            if (!alreadyFellBack) {
                GlyphStatus.report("setAppMatrixFrame failed (${error.message}). Trying setMatrixFrame.")
            }
            false
        } catch (error: Exception) {
            Log.w(TAG, "frame failed", error)
            false
        }
    }

    private fun acquireWakeLock(context: Context, durationMs: Long) {
        releaseWakeLock()
        val power = context.getSystemService(PowerManager::class.java) ?: return
        val lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "grokbotglyphs:matrix")
        lock.setReferenceCounted(false)
        lock.acquire(durationMs + 2_000)
        wakeLock = lock
    }

    private fun releaseWakeLock() {
        val lock = wakeLock ?: return
        wakeLock = null
        try {
            if (lock.isHeld) lock.release()
        } catch (error: RuntimeException) {
            Log.w(TAG, "wake lock release", error)
        }
    }
}
