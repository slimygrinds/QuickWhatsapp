package com.example.pillreminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MedicineItem(
    val id: Int,
    val name: String,
    val dosage: String,
    val hour: Int,
    val minute: Int
)

object ReminderStore {
    private const val PREFS_NAME = "pill_reminder_prefs"
    private const val KEY_MEDS = "medicines_json"
    private const val KEY_TAKEN_PREFIX = "taken_"
    const val CHANNEL_ID = "pill_reminders"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    fun todayDisplay(): String =
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())

    fun formatTime(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
    }

    fun getMedicines(context: Context): List<MedicineItem> {
        val raw = prefs(context).getString(KEY_MEDS, "[]").orEmpty()
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        val result = mutableListOf<MedicineItem>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            if (name.isNotBlank()) {
                result.add(
                    MedicineItem(
                        id = obj.optInt("id", i + 1),
                        name = name,
                        dosage = obj.optString("dosage").trim(),
                        hour = obj.optInt("hour", 8),
                        minute = obj.optInt("minute", 0)
                    )
                )
            }
        }
        return result.sortedWith(compareBy({ it.hour }, { it.minute }))
    }

    fun addMedicine(context: Context, name: String, dosage: String, hour: Int, minute: Int): MedicineItem {
        val list = getMedicines(context).toMutableList()
        val nextId = (list.maxOfOrNull { it.id } ?: 0) + 1
        val item = MedicineItem(
            id = nextId,
            name = name.trim(),
            dosage = dosage.trim(),
            hour = hour,
            minute = minute
        )
        list.add(item)
        persistMedicines(context, list)
        scheduleAlarm(context, item)
        return item
    }

    fun deleteMedicine(context: Context, id: Int) {
        cancelAlarm(context, id)
        val updated = getMedicines(context).filterNot { it.id == id }
        persistMedicines(context, updated)
        prefs(context).edit().remove("$KEY_TAKEN_PREFIX${todayKey()}_$id").apply()
    }

    private fun persistMedicines(context: Context, list: List<MedicineItem>) {
        val array = JSONArray()
        list.forEach { med ->
            array.put(
                JSONObject().apply {
                    put("id", med.id)
                    put("name", med.name)
                    put("dosage", med.dosage)
                    put("hour", med.hour)
                    put("minute", med.minute)
                }
            )
        }
        prefs(context).edit().putString(KEY_MEDS, array.toString()).apply()
    }

    fun getTakenTimeToday(context: Context, medId: Int): String? =
        prefs(context).getString("$KEY_TAKEN_PREFIX${todayKey()}_$medId", null)

    fun toggleTakenToday(context: Context, medId: Int): Boolean {
        val key = "$KEY_TAKEN_PREFIX${todayKey()}_$medId"
        val current = prefs(context).getString(key, null)
        return if (current == null) {
            val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            prefs(context).edit().putString(key, now).apply()
            true
        } else {
            prefs(context).edit().remove(key).apply()
            false
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Medicine Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Daily reminders to take your scheduled medicines"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun scheduleAllAlarms(context: Context) {
        getMedicines(context).forEach { scheduleAlarm(context, it) }
    }

    fun scheduleAlarm(context: Context, med: MedicineItem) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildAlarmPendingIntent(context, med)

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, med.hour)
            set(Calendar.MINUTE, med.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun cancelAlarm(context: Context, medId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            medId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
        }
    }

    private fun buildAlarmPendingIntent(context: Context, med: MedicineItem): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("med_id", med.id)
            putExtra("med_name", med.name)
            putExtra("med_dosage", med.dosage)
        }
        return PendingIntent.getBroadcast(
            context,
            med.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
