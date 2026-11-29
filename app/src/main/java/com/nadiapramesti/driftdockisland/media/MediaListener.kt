package com.nadiapramesti.driftdockisland.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Notification access powers the music card, chats-in-the-pill, edge lighting and download
 * progress. Notification contents are only held in memory while on screen; never stored or sent.
 */
class MediaListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        connected.value = true
        com.nadiapramesti.driftdockisland.island.IslandBus.diag("musik", "tersambung")
        MediaHub.start(this)
        // pick up players that were already playing before we connected
        runCatching { activeNotifications?.forEach { feedToken(it) } }
    }

    override fun onListenerDisconnected() {
        connected.value = false
        com.nadiapramesti.driftdockisland.island.IslandBus.diag("musik", "terputus")
        MediaHub.stop()
        NotifHub.clear()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        sbn ?: return
        feedToken(sbn)
        val ranking = Ranking()
        val r = if (rankingMap?.getRanking(sbn.key, ranking) == true) ranking else null
        runCatching { NotifHub.posted(this, sbn, r) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        runCatching { NotifHub.removed(this, sbn) }
    }

    @Suppress("DEPRECATION")
    private fun feedToken(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val t = sbn.notification?.extras?.getParcelable<android.media.session.MediaSession.Token>(android.app.Notification.EXTRA_MEDIA_SESSION)
            ?: return
        MediaHub.addToken(this, t)
    }

    companion object {
        val connected = MutableStateFlow(false)
    }
}
