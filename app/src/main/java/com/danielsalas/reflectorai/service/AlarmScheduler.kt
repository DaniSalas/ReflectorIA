package com.danielsalas.reflectorai.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.danielsalas.reflectorai.R
import com.danielsalas.reflectorai.ai.assistant.AssistantAction
import org.json.JSONException
import org.json.JSONObject
import java.time.ZonedDateTime

class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
        ?: error("AlarmManager is unavailable.")
    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun schedule(action: AssistantAction.SetAlarm): ZonedDateTime {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !alarmManager.canScheduleExactAlarms()
        ) {
            throw SecurityException(
                context.getString(R.string.assistant_exact_alarm_permission_required)
            )
        }

        val now = ZonedDateTime.now()
        val requested = now.withHour(action.hour)
            .withMinute(action.minute)
            .withSecond(0)
            .withNano(0)
        val triggerAt = if (requested.isAfter(now)) requested else requested.plusDays(1)
        val pendingIntent = createPendingIntent(action.id, action.label)
        val saved = preferences.edit().putString(
            preferenceKey(action.id),
            JSONObject()
                .put(KEY_TRIGGER_AT, triggerAt.toInstant().toEpochMilli())
                .put(KEY_LABEL, action.label)
                .toString()
        ).commit()
        if (!saved) {
            throw IllegalStateException(context.getString(R.string.assistant_action_execution_failed))
        }

        return try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt.toInstant().toEpochMilli(),
                pendingIntent
            )
            triggerAt
        } catch (exception: RuntimeException) {
            pendingIntent.cancel()
            preferences.edit().remove(preferenceKey(action.id)).commit()
            throw exception
        }
    }

    fun restoreScheduledAlarms() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !alarmManager.canScheduleExactAlarms()
        ) {
            Log.w(TAG, "Exact alarm access is unavailable; saved alarms were not restored.")
            return
        }

        val now = System.currentTimeMillis()
        preferences.all.forEach { (key, value) ->
            if (!key.startsWith(ALARM_KEY_PREFIX) || value !is String) return@forEach
            val id = key.removePrefix(ALARM_KEY_PREFIX)
            try {
                val alarm = JSONObject(value)
                val triggerAt = alarm.getLong(KEY_TRIGGER_AT)
                if (triggerAt <= now) {
                    preferences.edit().remove(key).apply()
                } else {
                    createPendingIntent(id, alarm.optString(KEY_LABEL))
                        .also {
                            alarmManager.setExactAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP,
                                triggerAt,
                                it
                            )
                        }
                }
            } catch (exception: JSONException) {
                Log.e(TAG, "Saved alarm data is invalid; removing $key.", exception)
                preferences.edit().remove(key).apply()
            } catch (exception: SecurityException) {
                Log.e(TAG, "Could not restore saved alarm $id.", exception)
            }
        }
    }

    fun remove(id: String) {
        preferences.edit().remove(preferenceKey(id)).apply()
    }

    private fun createPendingIntent(id: String, label: String): PendingIntent {
        val intent = Intent(context, AlarmAlertReceiver::class.java)
            .setAction(ACTION_ALARM_ALERT)
            .setData(Uri.parse("reflectorai://alarm/$id"))
            .putExtra(EXTRA_ALARM_ID, id)
            .putExtra(EXTRA_ALARM_LABEL, label)
        return PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun preferenceKey(id: String) = ALARM_KEY_PREFIX + id

    private companion object {
        const val PREFERENCES_NAME = "scheduled_alarms"
        const val ALARM_KEY_PREFIX = "alarm_"
        const val KEY_TRIGGER_AT = "trigger_at"
        const val KEY_LABEL = "label"
        const val ACTION_ALARM_ALERT = "com.danielsalas.reflectorai.ACTION_ALARM_ALERT"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_ALARM_LABEL = "alarm_label"
        const val TAG = "AlarmScheduler"
    }
}
