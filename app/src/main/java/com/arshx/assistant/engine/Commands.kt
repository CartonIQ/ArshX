package com.arshx.assistant.engine

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import java.text.DateFormat
import java.util.Calendar

/** Something ArshX offers to do. It only runs after the user confirms (button or saying "yes"). */
sealed interface Proposal {
    val summary: String
    val done: String

    data class Alarm(val hour: Int, val minute: Int) : Proposal {
        private val time get() = DateFormat.getTimeInstance(DateFormat.SHORT).format(Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute) }.time)
        override val summary get() = "Set an alarm for $time"
        override val done get() = "Alarm set for $time."
    }

    data class Timer(val seconds: Int) : Proposal {
        private val text: String get() {
            val h = seconds / 3600; val m = seconds % 3600 / 60; val s = seconds % 60
            return listOfNotNull(if (h > 0) "$h hour${if (h > 1) "s" else ""}" else null, if (m > 0) "$m minute${if (m > 1) "s" else ""}" else null, if (s > 0) "$s second${if (s > 1) "s" else ""}" else null).joinToString(" ")
        }
        override val summary get() = "Start a timer for $text"
        override val done get() = "Timer started for $text."
    }

    data class Event(val title: String, val startMillis: Long?) : Proposal {
        override val summary get() = "Add \"$title\" to your calendar" + (startMillis?.let { " on " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(it) } ?: "")
        override val done get() = "Opening your calendar so you can save \"$title\"."
    }
}

/** Plain-English command understanding (no AI involved), so alarms and timers work even without a loaded model. */
object Commands {
    private val ci = RegexOption.IGNORE_CASE
    private val yes = Regex("""^\W*(yes|yeah|yep|yup|confirm|confirmed|ok|okay|sure|do it|go ahead|please do)\b""", ci)
    private val no = Regex("""^\W*(no|nope|cancel|stop|never ?mind|don'?t)\b""", ci)
    private val dur = Regex("""(\d+(?:\.\d+)?)\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)\b""", ci)
    private val clock12 = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*([ap])\.?m\b\.?""", ci)
    private val clock24 = Regex("""\b(\d{1,2}):(\d{2})\b""")
    private val atHour = Regex("""\bat\s+(\d{1,2})\b(?!\s*(?:minutes?|mins?|hours?))""", ci)
    private val days = mapOf("sunday" to 1, "monday" to 2, "tuesday" to 3, "wednesday" to 4, "thursday" to 5, "friday" to 6, "saturday" to 7)

    fun isYes(t: String) = yes.containsMatchIn(t)
    fun isNo(t: String) = no.containsMatchIn(t)

    private fun timeOf(t: String): Pair<Int, Int>? {
        val l = t.lowercase()
        if (Regex("""\bnoon\b""").containsMatchIn(l)) return 12 to 0
        if (Regex("""\bmidnight\b""").containsMatchIn(l)) return 0 to 0
        clock12.find(t)?.let { m ->
            var h = m.groupValues[1].toInt() % 12
            if (m.groupValues[3].equals("p", true)) h += 12
            val min = m.groupValues[2].ifEmpty { "0" }.toInt()
            if (min in 0..59) return h to min
        }
        clock24.find(t)?.let { m -> val h = m.groupValues[1].toInt(); val min = m.groupValues[2].toInt(); if (h in 0..23 && min in 0..59) return h to min }
        atHour.find(t)?.let { m -> val h = m.groupValues[1].toInt(); if (h in 0..23) return h to 0 }
        return null
    }

    private fun tidy(s: String): String = s.replace(Regex("""\b(tomorrow|today|tonight)\b""", ci), "").replace(clock12, "")
        .replace(clock24, "").replace(atHour, "").replace(Regex("\\s+"), " ").replace(Regex("""\s+(at|on|for)\s*$""", ci), "").trim(' ', ',')

    private fun seconds(t: String): Int {
        var total = 0.0
        for (m in dur.findAll(t)) {
            val u = m.groupValues[2].lowercase()
            total += m.groupValues[1].toDouble() * when { u.startsWith("h") -> 3600; u.startsWith("m") -> 60; else -> 1 }
        }
        val l = t.lowercase()
        if (total == 0.0) {
            if (Regex("""\bhalf an hour\b""").containsMatchIn(l)) total = 1800.0
            else if (Regex("""\ban hour\b|\bone hour\b""").containsMatchIn(l)) total = 3600.0
            else if (Regex("""\ba minute\b|\bone minute\b""").containsMatchIn(l)) total = 60.0
        }
        return total.toInt()
    }

    fun parse(text: String, now: Calendar = Calendar.getInstance()): Proposal? {
        val l = text.lowercase()
        if (Regex("""\btimer\b""").containsMatchIn(l)) {
            val s = seconds(text)
            if (s in 1..86400) return Proposal.Timer(s)
        }
        if (Regex("""\balarm\b|\bwake me\b|\bwake up\b""").containsMatchIn(l)) {
            timeOf(text)?.let { (h, m) -> return Proposal.Alarm(h, m) }
        }
        val wantsEvent = Regex("""\b(calendar|appointment|meeting|event)\b""").containsMatchIn(l) &&
            Regex("""\b(add|put|schedule|create|book|set up|make|new)\b""").containsMatchIn(l)
        if (wantsEvent) {
            val cal = (now.clone() as Calendar)
            var dayOffset = 0
            var dayGiven = false
            if (Regex("""\btomorrow\b""").containsMatchIn(l)) { dayOffset = 1; dayGiven = true }
            else if (Regex("""\btoday\b|\btonight\b""").containsMatchIn(l)) dayGiven = true
            else for ((name, n) in days) if (Regex("""\b$name\b""").containsMatchIn(l)) {
                dayOffset = (n - now.get(Calendar.DAY_OF_WEEK) + 7) % 7
                if (dayOffset == 0) dayOffset = 7
                dayGiven = true
            }
            val tm = timeOf(text)
            var start: Long? = null
            if (tm != null || dayGiven) {
                cal.add(Calendar.DAY_OF_YEAR, dayOffset)
                cal.set(Calendar.HOUR_OF_DAY, tm?.first ?: 9); cal.set(Calendar.MINUTE, tm?.second ?: 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                start = cal.timeInMillis
            }
            val named = Regex("""(?:called|titled|named)\s+(.+?)(?:\s+(?:on|at|tomorrow|today|for)\b|[.?!]?$)""", ci).find(text)?.groupValues?.get(1)?.trim()
            val viaCalendar = Regex("""(?:add|put|schedule|create|book)\s+(?:a\s+|an\s+|the\s+)?(.+?)\s+(?:to|on|onto|in)\s+(?:my\s+|the\s+)?calendar""", ci)
                .find(text)?.groupValues?.get(1)?.let { tidy(it) }?.takeIf { it.isNotEmpty() }
            val title = (named?.takeIf { it.isNotEmpty() } ?: viaCalendar
                ?: listOf("meeting", "appointment", "event").firstOrNull { it in l } ?: "event").replaceFirstChar { it.uppercase() }
            return Proposal.Event(title.take(60), start)
        }
        return null
    }

    fun run(ctx: Context, p: Proposal): Boolean {
        val i = when (p) {
            is Proposal.Alarm -> Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, p.hour).putExtra(AlarmClock.EXTRA_MINUTES, p.minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "ArshX").putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            is Proposal.Timer -> Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, p.seconds)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "ArshX").putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            is Proposal.Event -> Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, p.title).also { e ->
                p.startMillis?.let { e.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it + 3_600_000L) }
            }
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { ctx.startActivity(i); true } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }
    }
}
