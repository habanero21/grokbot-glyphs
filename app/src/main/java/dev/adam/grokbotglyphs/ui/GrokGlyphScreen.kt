package dev.adam.grokbotglyphs.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.adam.grokbotglyphs.art.Bot
import dev.adam.grokbotglyphs.art.CharacterArt
import dev.adam.grokbotglyphs.data.GlyphSettings
import dev.adam.grokbotglyphs.data.GlyphStore
import dev.adam.grokbotglyphs.glyph.GlyphStatus
import dev.adam.grokbotglyphs.glyph.MatrixPlayer
import dev.adam.grokbotglyphs.match.AgentMatcher
import dev.adam.grokbotglyphs.notify.GrokGlyphListenerService
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay

@Composable
fun GrokGlyphScreen() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { GlyphStore.load(context) }
    val settings by GlyphStore.settings.collectAsStateWithLifecycle()
    val log by GlyphStore.log.collectAsStateWithLifecycle()
    val status by GlyphStatus.message.collectAsStateWithLifecycle()
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(CharacterArt.FRAME_MS)
            frame += 1
        }
    }
    var accessGranted by remember { mutableStateOf(notificationAccessGranted(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessGranted = notificationAccessGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var note by remember { mutableStateOf("") }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Unofficial GrokBot Glyphs for Nothing 3",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Hex, Cloud, Burst, Drop, and Triangle on the Phone (3) Glyph Matrix. The back of the phone is white LEDs. Eyes stay unlit.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (bot in Bot.entries) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MatrixFace(bot, frame, 72.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(bot.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            SectionTitle("Glyph Toys")
            Text(
                "Each character is its own toy. Enable the ones you want, then short-press the Glyph button to land on one. A long press winks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    note = if (openGlyphToys(context)) "" else "Nothing's Glyph Toys screen is not on this phone."
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Open Glyph Toys") }

            SectionTitle("When a bot notifies")
            Text(
                if (accessGranted) "Notification access is on." else "Notification access is off. The matrix will not react to Grok Bot until you allow it.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (accessGranted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            )
            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (accessGranted) "Notification access settings" else "Grant notification access") }
            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:${context.packageName}"))
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("App info, for unrestricted battery") }

            PlayLength(settings)
            PackageField(settings)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = settings.watchAll,
                    onCheckedChange = { checked ->
                        GlyphStore.update(context) { it.copy(watchAll = checked) }
                    },
                )
                Spacer(Modifier.width(12.dp))
                Text("Watch every app, not just the packages above")
            }
            Button(
                onClick = { GlyphStore.update(context) { it.copy(learnArmed = true) } },
                enabled = !settings.learnArmed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (settings.learnArmed) "Waiting for the next notification" else "Record the next notification")
            }
            Text(
                "Recording stores the package, title, a short snippet, and the names of text extras on this phone, then turns itself off. System UI is skipped. Use it once to see what Grok Bot actually sends.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionTitle("Who is who")
            Text(
                "Aliases are matched as whole words. The longest one wins. Defaults are the shape names. Add the words your own notifications use. Those words stay on this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AliasEditor(settings)

            SectionTitle("Matrix")
            Text(status, style = MaterialTheme.typography.bodyMedium)
            if (note.isNotEmpty()) {
                Text(note, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }
            for (bot in Bot.entries) {
                OutlinedButton(
                    onClick = { MatrixPlayer.play(context, bot, settings.playMs.toLong(), "preview") },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Play ${bot.label} on the matrix") }
            }

            SectionTitle("Recent notifications")
            if (log.isEmpty()) {
                Text(
                    "Nothing recorded yet. Grant access, then let a bot notify, or record the next notification.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                TextButton(onClick = { GlyphStore.clearLog(context) }) { Text("Clear log") }
                val clock = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
                for (entry in log) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            "${clock.format(Date(entry.atMillis))}  ${entry.packageName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(entry.title, fontWeight = FontWeight.SemiBold)
                        if (entry.text.isNotBlank()) {
                            Text(entry.text, style = MaterialTheme.typography.bodySmall)
                        }
                        val outcome = when {
                            entry.matched == null -> "No bot matched"
                            entry.played -> "Played ${entry.matched}"
                            else -> "Matched ${entry.matched}, did not play"
                        }
                        Text(
                            outcome + if (entry.learned) " · recorded on purpose" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        if (entry.channel.isNotBlank() || entry.extras.isNotBlank()) {
                            Text(
                                listOfNotNull(
                                    entry.channel.takeIf { it.isNotBlank() }?.let { "channel $it" },
                                    entry.extras.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun PlayLength(settings: GlyphSettings) {
    val context = LocalContext.current
    var seconds by remember(settings.playMs) { mutableFloatStateOf(settings.playMs / 1000f) }
    Text("Play for ${"%.1f".format(seconds)} seconds, then release the matrix")
    Slider(
        value = seconds,
        onValueChange = { seconds = it },
        onValueChangeFinished = {
            GlyphStore.update(context) { it.copy(playMs = (seconds * 1000).toInt()) }
        },
        valueRange = 1.5f..12f,
    )
}

@Composable
private fun PackageField(settings: GlyphSettings) {
    val context = LocalContext.current
    var text by remember(settings.packages) { mutableStateOf(AgentMatcher.joinList(settings.packages)) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Packages") },
        supportingText = {
            Text("Comma separated. ai.x.grok.bot is the Android package name reported for Grok Bot. Trust the log over that default.")
        },
        singleLine = true,
    )
    TextButton(
        onClick = {
            GlyphStore.update(context) { it.copy(packages = AgentMatcher.splitList(text)) }
        },
    ) { Text("Save packages") }
}

@Composable
private fun AliasEditor(settings: GlyphSettings) {
    val context = LocalContext.current
    var drafts by remember { mutableStateOf(Bot.entries.associateWith { "" }) }
    LaunchedEffect(settings.aliases) {
        drafts = Bot.entries.associateWith { bot ->
            AgentMatcher.joinList(settings.aliases[bot].orEmpty())
        }
    }
    for (bot in Bot.entries) {
        OutlinedTextField(
            value = drafts[bot].orEmpty(),
            onValueChange = { value -> drafts = drafts + (bot to value) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(bot.label) },
            supportingText = { Text(bot.role) },
            singleLine = true,
        )
    }
    Row {
        TextButton(
            onClick = {
                GlyphStore.update(context) { current ->
                    current.copy(
                        aliases = Bot.entries.associateWith { bot -> AgentMatcher.splitList(drafts[bot].orEmpty()) },
                    )
                }
            },
        ) { Text("Save aliases") }
        TextButton(
            onClick = {
                drafts = Bot.entries.associateWith { AgentMatcher.joinList(it.defaultAliases) }
                GlyphStore.update(context) { current ->
                    current.copy(aliases = Bot.entries.associateWith { it.defaultAliases })
                }
            },
        ) { Text("Reset aliases") }
    }
}

private fun notificationAccessGranted(context: android.content.Context): Boolean {
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?: return false
    val component = ComponentName(context, GrokGlyphListenerService::class.java)
    return flat.contains(component.flattenToString()) || flat.contains(packageName(context))
}

private fun packageName(context: android.content.Context): String = context.packageName

private fun openGlyphToys(context: android.content.Context): Boolean {
    val intent = Intent().setComponent(
        ComponentName(
            "com.nothing.thirdparty",
            "com.nothing.thirdparty.matrix.toys.manager.ToysManagerActivity",
        ),
    )
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
