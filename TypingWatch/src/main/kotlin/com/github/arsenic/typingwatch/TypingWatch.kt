package com.github.arsenic.typingwatch

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.aliucord.Logger
import com.aliucord.annotations.AliucordPlugin
import com.aliucord.entities.Plugin
import com.aliucord.patcher.before
import com.aliucord.wrappers.ChannelWrapper
import com.discord.api.user.TypingUser
import com.discord.stores.StoreStream
import com.discord.stores.StoreUserTyping

@AliucordPlugin
class TypingWatch : Plugin() {
    private val log = Logger("TypingWatch")
    private val lastSent = HashMap<String, Long>()

    companion object {
        const val CHANNEL = "typingwatch_alerts"
        const val KEY_IDS = "watched_ids"
        const val KEY_SKIP_VIEWING = "skip_viewing"
        const val KEY_COOLDOWN = "cooldown_sec"
    }

    override fun start(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Typing alerts", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        settingsTab = SettingsTab(WatchSettings::class.java, SettingsTab.Type.BOTTOM_SHEET)
            .withArgs(settings)

        patcher.before<StoreUserTyping>("handleTypingStart", TypingUser::class.java) { param ->
            try {
                onTyping(context, param.args[0] as TypingUser)
            } catch (t: Throwable) {
                log.error(t)
            }
        }
    }

    override fun stop(context: Context) {
        patcher.unpatchAll()
    }

    private fun watchedIds(): Set<Long> =
        settings.getString(KEY_IDS, "")
            .split(',', ' ', '\n')
            .mapNotNull { it.trim().toLongOrNull() }
            .toSet()

    private fun appInForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun onTyping(context: Context, tu: TypingUser) {
        val userId = tu.userId
        val channelId = tu.channelId

        if (userId !in watchedIds()) return
        if (userId == StoreStream.getUsers().me.id) return

        if (settings.getBool(KEY_SKIP_VIEWING, true) &&
            appInForeground() &&
            StoreStream.getChannelsSelected().id == channelId
        ) return

        val key = "$userId:$channelId"
        val now = System.currentTimeMillis()
        val cooldownMs = settings.getString(KEY_COOLDOWN, "60").toLongOrNull()?.times(1000) ?: 60_000L
        if (now - (lastSent[key] ?: 0L) < cooldownMs) return
        lastSent[key] = now

        val name = StoreStream.getUsers().users[userId]?.username ?: "Someone"
        val channel = StoreStream.getChannels().getChannel(channelId)
        val w = channel?.let { ChannelWrapper(it) }
        val guildId = w?.guildId ?: 0L
        val chName = w?.name?.toString()?.takeIf { it.isNotBlank() }

        val place = when {
            guildId != 0L -> {
                val guild = StoreStream.getGuilds().getGuild(guildId)?.name
                "#${chName ?: "channel"}" + (guild?.let { " in $it" } ?: "")
            }
            chName != null -> "group \"$chName\""
            else -> "your DMs"
        }

        val link = "https://discord.com/channels/${if (guildId != 0L) guildId.toString() else "@me"}/$channelId"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(context.packageName)
        val pi = PendingIntent.getActivity(
            context, key.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("$name is typing…")
            .setContentText("in $place")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        context.getSystemService(NotificationManager::class.java).notify(key.hashCode(), notif)
    }
}
