package dev.adam.grokbotglyphs.notify

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dev.adam.grokbotglyphs.art.Bot
import dev.adam.grokbotglyphs.data.GlyphStore
import dev.adam.grokbotglyphs.data.LogEntry
import dev.adam.grokbotglyphs.glyph.MatrixPlayer
import dev.adam.grokbotglyphs.match.AgentMatcher

/**
 * Watches notifications and, when the text matches a bot, plays that bot on
 * the matrix. The system starts this service only after the user grants
 * Notification access. It is not a foreground service and it does not draw
 * its own notification.
 */
class GrokGlyphListenerService : NotificationListenerService() {
    private val main = Handler(Looper.getMainLooper())
    private val lastPlay = mutableMapOf<Bot, Long>()
    private val lastSeen = mutableMapOf<String, Long>()

    override fun onListenerConnected() {
        GlyphStore.load(this)
        Log.i(TAG, "notification listener connected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val posted = sbn
        main.post { handle(posted) }
    }

    private fun handle(posted: StatusBarNotification) {
        if (posted.packageName == packageName) return
        val settings = GlyphStore.readSettings(this)
        val learning = settings.learnArmed
        if (learning && posted.packageName in LEARN_SKIP) return
        if (!learning && !settings.watched(posted.packageName)) return

        val now = SystemClock.elapsedRealtime()
        val previous = lastSeen[posted.key]
        if (!learning && previous != null && now - previous < LOG_GAP_MS) return
        lastSeen[posted.key] = now

        val notice = NotificationText.read(posted)
        val matched = AgentMatcher.match(notice.matchBlob, settings.aliases)
        var played = false
        if (matched != null && !notice.summary && now - (lastPlay[matched] ?: 0L) > PLAY_GAP_MS) {
            lastPlay[matched] = now
            MatrixPlayer.play(
                context = this,
                bot = matched,
                durationMs = settings.playMs.toLong(),
                reason = "notify",
            )
            played = true
        }
        GlyphStore.appendLog(
            this,
            LogEntry(
                atMillis = System.currentTimeMillis(),
                packageName = notice.packageName,
                channel = notice.channel,
                title = notice.title,
                text = notice.text,
                extras = notice.extras,
                matched = matched?.label,
                played = played,
                learned = learning,
            ),
        )
        if (learning) {
            GlyphStore.update(this) { it.copy(learnArmed = false) }
        }
        Log.i(TAG, "pkg=${notice.packageName} match=${matched?.name} play=$played title=${notice.title}")
    }

    private companion object {
        const val TAG = "GrokBotGlyph"
        const val LOG_GAP_MS = 2_500L
        const val PLAY_GAP_MS = 2_500L
        val LEARN_SKIP = setOf(
            "android",
            "com.android.systemui",
            "com.android.providers.downloads",
        )
    }
}
