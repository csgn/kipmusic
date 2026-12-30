package dev.kipmusic.device

import java.time.Duration
import dev.kipmusic.data.Settings
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import dev.kipmusic.MainActivity
import dev.kipmusic.R
import dev.kipmusic.data.total
import dev.kipmusic.graph
import dev.kipmusic.localized
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

const val NOTE_RUN = 21
const val NOTE_EPISODE = 22
const val NOTE_WATER = 23
const val NOTE_DAY = 24
const val NOTE_UPDATE = 25
const val NOTE_DOWNLOAD = 26
const val NOTE_UPDATE_LOADING = 27

/** From this hour on the report of the day is offered. */
const val DAY_REPORT_HOUR = 20

enum class Channel(@StringRes val label: Int, val importance: Int) {
    Run(R.string.run, NotificationManager.IMPORTANCE_LOW),
    Playing(R.string.podcast, NotificationManager.IMPORTANCE_LOW),
    Water(R.string.water, NotificationManager.IMPORTANCE_DEFAULT),
    Day(R.string.day_report, NotificationManager.IMPORTANCE_DEFAULT),
    Update(R.string.update, NotificationManager.IMPORTANCE_DEFAULT),
    Download(R.string.downloads, NotificationManager.IMPORTANCE_LOW),
}

const val EXTRA_OPEN = "open"
const val OPEN_RUN = "run"
const val OPEN_WATER = "water"
const val OPEN_DAY = "day"
const val OPEN_UPDATE = "update"
const val OPEN_ADD = "add"

fun notification(context: Context, channel: Channel, title: String, text: String, open: String? = null): NotificationCompat.Builder {
    context.getSystemService(NotificationManager::class.java)
        .createNotificationChannel(NotificationChannel(channel.name, context.getString(channel.label), channel.importance))
    val intent = Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN, open)
    return NotificationCompat.Builder(context, channel.name)
        .setSmallIcon(R.drawable.ic_run)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(PendingIntent.getActivity(context, channel.ordinal, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .setOnlyAlertOnce(channel != Channel.Water)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
}

/** Water reminder. The next time is set, and when it rings it sets the one after itself. */
object WaterAlarm {
    private fun intent(context: Context) = PendingIntent.getBroadcast(
        context, NOTE_WATER, Intent(context, WaterReceiver::class.java).setAction(REMIND), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    suspend fun schedule(context: Context, now: LocalDateTime = context.graph.surroundings.localNow(), zone: ZoneId = context.graph.surroundings.world.value.zone) {
        val graph = context.graph
        val settings = graph.store.settings.first()
        val drunk = graph.water.all.first().total(now.toLocalDate())
        val alarms = context.getSystemService(AlarmManager::class.java)
        val next = settings.reminder.next(now, drunk >= settings.waterGoal)
        if (next == null) alarms.cancel(intent(context))
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atZone(zone).toInstant().toEpochMilli(), intent(context))
    }

    /** Shows nothing outside the chosen hours or once the goal is reached. */
    suspend fun remind(context: Context, now: LocalDateTime = context.graph.surroundings.localNow()) {
        val graph = context.graph
        val settings = graph.store.settings.first()
        val left = settings.waterGoal - graph.water.all.first().total(now.toLocalDate())
        val hours = settings.reminder.startHour..settings.reminder.endHour
        if (settings.reminder.on && left > 0 && now.hour in hours) show(context, left)
    }

    suspend fun afterRun(context: Context) {
        val graph = context.graph
        val settings = graph.store.settings.first()
        val left = settings.waterGoal - graph.water.all.first().total(graph.surroundings.localNow().toLocalDate())
        if (settings.reminder.on && settings.reminder.afterRun && left > 0) show(context, left)
    }

    private suspend fun show(context: Context, leftMl: Int) {
        val settings = context.graph.store.settings.first()
        val words = context.localized(settings.language)
        val left = settings.units(words.resources.configuration.locales[0]).water(leftMl)
        val note = notification(words, Channel.Water, words.getString(R.string.water_time), words.getString(R.string.amount_left, left), OPEN_WATER).setAutoCancel(true)
        context.getSystemService(NotificationManager::class.java).notify(NOTE_WATER, note.build())
    }

    const val REMIND = "dev.kipmusic.WATER"
}

/** Announces the report of the day once in the evening. During a run it waits. */
object DayAlarm {
    private fun intent(context: Context) = PendingIntent.getBroadcast(
        context, NOTE_DAY, Intent(context, WaterReceiver::class.java).setAction(REMIND), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    suspend fun schedule(context: Context, now: LocalDateTime = context.graph.surroundings.localNow(), zone: ZoneId = context.graph.surroundings.world.value.zone) {
        val settings = context.graph.store.settings.first()
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (!settings.dayReport) return alarms.cancel(intent(context))
        val evening = now.toLocalDate().atTime(DAY_REPORT_HOUR, 0)
        val next = when {
            settings.knows(now) -> evening.plusDays(1)
            now < evening -> evening
            // The phone was off at the time or a run is on.
            else -> now.plusMinutes(15)
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atZone(zone).toInstant().toEpochMilli(), intent(context))
    }

    suspend fun remind(context: Context, now: LocalDateTime = context.graph.surroundings.localNow()) {
        val graph = context.graph
        val settings = graph.store.settings.first()
        if (!settings.dayReport || now.hour < DAY_REPORT_HOUR || settings.knows(now) || graph.run.now.value != null) return
        val today = now.toLocalDate()
        val kcal = settings.body.dayKcal + graph.runs.runs.first().filter { it.day == today }.sumOf { it.kcal }
        val words = context.localized(settings.language)
        val number = String.format(words.resources.configuration.locales[0], "%,d", kcal)
        val note = notification(words, Channel.Day, words.getString(R.string.day_report_ready), words.getString(R.string.needs_kcal, number), OPEN_DAY)
            .setAutoCancel(true)
            // Calories tell about the body, a locked screen may hide them.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            // After midnight it would open the report of another day.
            .setTimeoutAfter(Duration.between(now, today.plusDays(1).atStartOfDay()).toMillis())
        graph.store.change { it.copy(toldDay = today.toString()) }
        context.getSystemService(NotificationManager::class.java).notify(NOTE_DAY, note.build())
    }

    private fun Settings.knows(now: LocalDateTime) = now.toLocalDate().toString().let { it == toldDay || it == seenDay }

    const val REMIND = "dev.kipmusic.DAY"
}

/** Reminder time, the phone starting up, the clock changing or a new version of the app. */
class WaterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        app.graph.scope.launch {
            try {
                when (intent.action) {
                    WaterAlarm.REMIND -> WaterAlarm.remind(app)
                    DayAlarm.REMIND -> DayAlarm.remind(app)
                    Intent.ACTION_MY_PACKAGE_REPLACED -> app.graph.updates.replaced()
                }
                WaterAlarm.schedule(app)
                DayAlarm.schedule(app)
            } finally {
                pending?.finish()
            }
        }
    }
}
