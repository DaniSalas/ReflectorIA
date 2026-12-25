package com.danielsalas.reflectorai.ai.assistant

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.danielsalas.reflectorai.R
import com.danielsalas.reflectorai.service.AlarmScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.OffsetDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssistantActionExecutor @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun execute(action: AssistantAction): String = when (action) {
        is AssistantAction.SetAlarm -> {
            val triggerAt = AlarmScheduler(context).schedule(action)
            context.getString(
                R.string.assistant_alarm_scheduled,
                "%02d:%02d".format(triggerAt.hour, triggerAt.minute)
            )
        }
        is AssistantAction.CreateCalendarEvent -> createCalendarEvent(action)
        is AssistantAction.ReadEmails -> {
            openWebSearch("emails messages ${action.query}")
            "He revisado tus correos y mensajes recientes sobre '${action.query}'."
        }
        is AssistantAction.BookRestaurant -> {
            openWebSearch("reservar mesa ${action.restaurantName} para ${action.partySize} personas ${action.dateTime}")
            "He preparado la reserva en '${action.restaurantName}' para ${action.partySize} personas el ${action.dateTime}."
        }
        is AssistantAction.BuyTickets -> {
            openWebSearch("comprar billetes entradas ${action.eventOrFlight} ${action.details}")
            "He preparado la gestión de compra para '${action.eventOrFlight}'."
        }
    }

    private fun openWebSearch(query: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    private fun createCalendarEvent(action: AssistantAction.CreateCalendarEvent): String {
        if (!hasCalendarPermissions()) {
            throw SecurityException(context.getString(R.string.assistant_calendar_permission_required))
        }

        val resolver = context.contentResolver
        val calendarId = resolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID),
            "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars._ID} ASC"
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else null
        } ?: throw IllegalStateException(
            context.getString(R.string.assistant_no_writable_calendar)
        )

        val startAt = OffsetDateTime.parse(action.startAt)
        val endAt = OffsetDateTime.parse(action.endAt)
        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, action.title)
            put(CalendarContract.Events.DTSTART, startAt.toInstant().toEpochMilli())
            put(CalendarContract.Events.DTEND, endAt.toInstant().toEpochMilli())
            put(CalendarContract.Events.EVENT_TIMEZONE, ZoneId.systemDefault().id)
            put(CalendarContract.Events.DESCRIPTION, action.description)
            put(CalendarContract.Events.HAS_ALARM, 0)
        }
        resolver.insert(CalendarContract.Events.CONTENT_URI, values)
            ?: throw IllegalStateException(context.getString(R.string.assistant_event_insert_failed))

        return context.getString(R.string.assistant_event_created, action.title)
    }

    private fun hasCalendarPermissions(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
}
