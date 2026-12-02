package dev.adam.grokbotglyphs.notify

import android.app.Notification
import android.app.Person
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.StatusBarNotification

/**
 * Everything we are willing to match on. Grok Bot's public docs say a phone
 * notification fires when a bot finishes or needs input. They do not publish
 * the title format. The fields below are the ones Android actually gives a
 * listener: title, text, subtext, conversation title, messaging-style sender,
 * channel, and shortcut id. Short string extras are kept so a real notification
 * can show which key carried the agent name.
 */
data class Notice(
    val packageName: String,
    val channel: String,
    val title: String,
    val text: String,
    val extras: String,
    val matchBlob: String,
    val summary: Boolean,
)

object NotificationText {
    fun read(posted: StatusBarNotification): Notice {
        val notification = posted.notification
        val extras = notification.extras ?: Bundle()
        val title = charOf(extras, Notification.EXTRA_TITLE)
        val text = charOf(extras, Notification.EXTRA_TEXT)
        val big = charOf(extras, Notification.EXTRA_BIG_TEXT)
        val sub = charOf(extras, Notification.EXTRA_SUB_TEXT)
        val conversation = charOf(extras, Notification.EXTRA_CONVERSATION_TITLE)
        val summaryText = charOf(extras, Notification.EXTRA_SUMMARY_TEXT)
        val info = charOf(extras, Notification.EXTRA_INFO_TEXT)
        val ticker = notification.tickerText?.toString().orEmpty()
        val messages = messagingLines(extras)
        val people = peopleLines(extras)
        val extraLines = stringExtras(extras)
        val snippet = listOf(text, big, messages)
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
            .take(80)
        val blob = listOf(
            title,
            text,
            big,
            sub,
            conversation,
            summaryText,
            info,
            ticker,
            messages,
            people,
            notification.channelId,
            notification.shortcutId,
            extraLines.joinToString("\n"),
        ).filter { it?.isNotBlank() == true }.joinToString("\n")
        return Notice(
            packageName = posted.packageName,
            channel = notification.channelId.orEmpty(),
            title = title.ifBlank { "(no title)" },
            text = snippet,
            extras = extraLines.joinToString(" | ").take(180),
            matchBlob = blob,
            summary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
        )
    }

    private fun charOf(extras: Bundle, key: String): String =
        extras.getCharSequence(key)?.toString()?.trim().orEmpty()

    private fun messagingLines(extras: Bundle): String {
        val parcels = extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java) ?: return ""
        return parcels.mapNotNull { item ->
            val bundle = item as? Bundle ?: return@mapNotNull null
            val sender = bundle.getCharSequence("sender")?.toString()
                ?: bundle.getParcelable("sender_person", Person::class.java)?.name?.toString()
            val text = bundle.getCharSequence("text")?.toString()
            listOfNotNull(sender, text).joinToString(": ").ifBlank { null }
        }.joinToString("\n")
    }

    private fun peopleLines(extras: Bundle): String {
        val people = extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST, Person::class.java)
            ?: return ""
        return people.mapNotNull { it.name?.toString() }.joinToString(" ")
    }

    private fun stringExtras(extras: Bundle): List<String> {
        val skip = setOf(
            Notification.EXTRA_TITLE,
            Notification.EXTRA_TEXT,
            Notification.EXTRA_BIG_TEXT,
            Notification.EXTRA_SUB_TEXT,
            Notification.EXTRA_CONVERSATION_TITLE,
            Notification.EXTRA_SUMMARY_TEXT,
            Notification.EXTRA_INFO_TEXT,
            Notification.EXTRA_MESSAGES,
            Notification.EXTRA_PEOPLE_LIST,
        )
        return extras.keySet().sorted().mapNotNull { key ->
            if (key in skip) return@mapNotNull null
            val text = extras.getCharSequence(key)
            if (text != null) return@mapNotNull "$key=${text.toString().take(60)}"
            val person = try {
                extras.getParcelable(key, Person::class.java)
            } catch (_: RuntimeException) {
                null
            }
            if (person != null) "$key=${person.name}" else key
        }
    }
}
