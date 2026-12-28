package dev.kipmusic.device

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

enum class Channel(@StringRes val label: Int, val importance: Int) {
    Run(R.string.kosu, NotificationManager.IMPORTANCE_LOW),
    Playing(R.string.podcast, NotificationManager.IMPORTANCE_LOW),
    Water(R.string.su, NotificationManager.IMPORTANCE_DEFAULT),
}

const val EXTRA_OPEN = "open"

fun notification(context: Context, channel: Channel, title: String, text: String, open: String? = null): NotificationCompat.Builder {
    context.getSystemService(NotificationManager::class.java)
        .createNotificationChannel(NotificationChannel(channel.name, context.getString(channel.label), channel.importance))
    val intent = Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN, open)
    return NotificationCompat.Builder(context, channel.name)
        .setSmallIcon(R.drawable.ic_kosu)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(PendingIntent.getActivity(context, channel.ordinal, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .setOnlyAlertOnce(channel != Channel.Water)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
}

/** Su hatırlatması. Bir sonraki saat kurulur, çalınca kendinden sonrakini kurar. */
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

    /** Seçilen saatlerin dışında ve hedef dolunca bildirim göstermez. */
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
        val note = notification(words, Channel.Water, words.getString(R.string.su_zamani), words.getString(R.string.kaldi, left), "su").setAutoCancel(true)
        context.getSystemService(NotificationManager::class.java).notify(NOTE_WATER, note.build())
    }

    const val REMIND = "dev.kipmusic.SU"
}

/** Hatırlatma saati, telefonun açılması veya saatin değişmesi. */
class WaterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        app.graph.scope.launch {
            try {
                if (intent.action == WaterAlarm.REMIND) WaterAlarm.remind(app)
                WaterAlarm.schedule(app)
            } finally {
                pending?.finish()
            }
        }
    }
}
