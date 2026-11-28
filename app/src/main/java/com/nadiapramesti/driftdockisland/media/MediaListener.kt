package com.nadiapramesti.driftdockisland.media

import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Notification access is only used to read which media sessions are active
 * (title, artist, cover, play/pause). Notification contents are never stored or sent anywhere.
 */
class MediaListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        connected.value = true
    }

    override fun onListenerDisconnected() {
        connected.value = false
        super.onListenerDisconnected()
    }

    companion object {
        val connected = MutableStateFlow(false)
    }
}
