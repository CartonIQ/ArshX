package com.arshx.assistant.engine

import android.Manifest
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.util.Calendar

/** "Brief me": next alarm, today's calendar events (only if allowed) and a few saved memories. Built on the phone, no AI needed. */
object Briefing {
    private val ask = Regex("""\b(brief me|daily briefing|my briefing|what'?s my day|what is my day)\b""", RegexOption.IGNORE_CASE)

    fun isRequest(t: String) = ask.containsMatchIn(t)
    fun hasCalendar(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun build(ctx: Context, memories: List<String>, includeMemories: Boolean): String {
        val now = Calendar.getInstance()
        val h = now.get(Calendar.HOUR_OF_DAY)
        val sb = StringBuilder(when { h < 5 -> "Still up. "; h < 12 -> "Good morning. "; h < 17 -> "Good afternoon. "; else -> "Good evening. " })
        val tf = DateFormat.getTimeInstance(DateFormat.SHORT)
        val alarm = try { ctx.getSystemService(AlarmManager::class.java)?.nextAlarmClock } catch (_: Exception) { null }
        sb.append(if (alarm != null) "Your next alarm is at ${tf.format(alarm.triggerTime)}. " else "You have no alarm set. ")
        if (hasCalendar(ctx)) {
            val events = todayEvents(ctx, now)
            sb.append(if (events.isEmpty()) "Your calendar is clear for the rest of today. " else "On your calendar today: " + events.joinToString("; ") + ". ")
        } else sb.append("I can include your calendar if you allow access. ")
        if (includeMemories && memories.isNotEmpty()) sb.append("Things I am keeping in mind for you: " + memories.take(3).joinToString("; ") + ".")
        return sb.toString().trim()
    }

    private fun todayEvents(ctx: Context, now: Calendar): List<String> {
        val start = now.timeInMillis
        val end = (now.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59) }.timeInMillis
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, start); ContentUris.appendId(it, end) }.build()
        val out = ArrayList<String>()
        try {
            ctx.contentResolver.query(
                uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
                null, null, "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                val tf = DateFormat.getTimeInstance(DateFormat.SHORT)
                while (c.moveToNext() && out.size < 6) {
                    val title = c.getString(0)?.takeIf { it.isNotBlank() } ?: "Untitled"
                    out.add(if (c.getInt(2) == 1) "$title (all day)" else "$title at ${tf.format(c.getLong(1))}")
                }
            }
        } catch (_: Exception) {}
        return out
    }
}
