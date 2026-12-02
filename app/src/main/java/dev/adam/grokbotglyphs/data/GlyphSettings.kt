package dev.adam.grokbotglyphs.data

import android.content.Context
import dev.adam.grokbotglyphs.art.Bot
import dev.adam.grokbotglyphs.match.AgentMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GlyphSettings(
    val packages: List<String>,
    val watchAll: Boolean,
    val learnArmed: Boolean,
    val playMs: Int,
    val aliases: Map<Bot, List<String>>,
) {
    fun watched(packageName: String): Boolean {
        if (watchAll) return true
        return packages.any { it.equals(packageName, ignoreCase = true) }
    }
}

data class LogEntry(
    val atMillis: Long,
    val packageName: String,
    val channel: String,
    val title: String,
    val text: String,
    val extras: String,
    val matched: String?,
    val played: Boolean,
    val learned: Boolean,
)

object GlyphStore {
    private const val PREFS = "grokbotglyphs"
    private const val LOG_KEY = "log"
    const val DEFAULT_PACKAGE = "ai.x.grok.bot"
    const val MIN_PLAY_MS = 1_500
    const val MAX_PLAY_MS = 12_000
    const val DEFAULT_PLAY_MS = 4_000

    private val settingsFlow = MutableStateFlow(defaults())
    private val logFlow = MutableStateFlow<List<LogEntry>>(emptyList())

    val settings: StateFlow<GlyphSettings> = settingsFlow.asStateFlow()
    val log: StateFlow<List<LogEntry>> = logFlow.asStateFlow()

    fun load(context: Context) {
        settingsFlow.value = readSettings(context)
        logFlow.value = readLog(context)
    }

    fun update(context: Context, transform: (GlyphSettings) -> GlyphSettings) {
        val next = transform(readSettings(context)).clamped()
        writeSettings(context, next)
        settingsFlow.value = next
    }

    fun appendLog(context: Context, entry: LogEntry) {
        val next = (listOf(entry) + readLog(context)).take(40)
        writeLog(context, next)
        logFlow.value = next
    }

    fun clearLog(context: Context) {
        context.prefs().edit().remove(LOG_KEY).apply()
        logFlow.value = emptyList()
    }

    fun readSettings(context: Context): GlyphSettings {
        val prefs = context.prefs()
        if (!prefs.contains("play_ms")) return defaults()
        val aliases = Bot.entries.associateWith { bot ->
            val stored = prefs.getString("alias_${bot.name}", null)
            if (stored.isNullOrBlank()) bot.defaultAliases else AgentMatcher.splitList(stored)
        }
        return GlyphSettings(
            packages = AgentMatcher.splitList(prefs.getString("packages", DEFAULT_PACKAGE).orEmpty()),
            watchAll = prefs.getBoolean("watch_all", false),
            learnArmed = prefs.getBoolean("learn_armed", false),
            playMs = prefs.getInt("play_ms", DEFAULT_PLAY_MS),
            aliases = aliases,
        ).clamped()
    }

    private fun writeSettings(context: Context, settings: GlyphSettings) {
        val editor = context.prefs().edit()
            .putString("packages", AgentMatcher.joinList(settings.packages))
            .putBoolean("watch_all", settings.watchAll)
            .putBoolean("learn_armed", settings.learnArmed)
            .putInt("play_ms", settings.playMs)
        for (bot in Bot.entries) {
            editor.putString("alias_${bot.name}", AgentMatcher.joinList(settings.aliases[bot].orEmpty()))
        }
        editor.apply()
    }

    private fun readLog(context: Context): List<LogEntry> {
        val raw = context.prefs().getString(LOG_KEY, null) ?: return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split("\u001f")
            if (parts.size < 9) null
            else LogEntry(
                atMillis = parts[0].toLongOrNull() ?: return@mapNotNull null,
                packageName = parts[1],
                channel = parts[2],
                title = parts[3],
                text = parts[4],
                extras = parts[5],
                matched = parts[6].ifBlank { null },
                played = parts[7] == "1",
                learned = parts[8] == "1",
            )
        }.toList()
    }

    private fun writeLog(context: Context, entries: List<LogEntry>) {
        val raw = entries.joinToString("\n") { entry ->
            listOf(
                entry.atMillis.toString(),
                entry.packageName.clean(),
                entry.channel.clean(),
                entry.title.clean(),
                entry.text.clean(),
                entry.extras.clean(),
                entry.matched.orEmpty().clean(),
                if (entry.played) "1" else "0",
                if (entry.learned) "1" else "0",
            ).joinToString("\u001f")
        }
        context.prefs().edit().putString(LOG_KEY, raw).apply()
    }

    private fun defaults() = GlyphSettings(
        packages = listOf(DEFAULT_PACKAGE),
        watchAll = false,
        learnArmed = false,
        playMs = DEFAULT_PLAY_MS,
        aliases = Bot.entries.associateWith { it.defaultAliases },
    )

    private fun GlyphSettings.clamped() = copy(
        playMs = playMs.coerceIn(MIN_PLAY_MS, MAX_PLAY_MS),
        packages = packages.map { it.trim() }.filter { it.isNotEmpty() },
    )

    private fun String.clean() = replace('\n', ' ').replace('\u001f', ' ').take(180)

    private fun Context.prefs() = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
