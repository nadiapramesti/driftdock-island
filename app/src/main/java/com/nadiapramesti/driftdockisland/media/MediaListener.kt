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
        val ranking = Ranking()
        val r = if (rankingMap?.getRanking(sbn.key, ranking) == true) ranking else null
        runCatching { NotifHub.posted(this, sbn, r) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        runCatching { NotifHub.removed(this, sbn) }
    }

    companion object {
        val connected = MutableStateFlow(false)
    }
}
