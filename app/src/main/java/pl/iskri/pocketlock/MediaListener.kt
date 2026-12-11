package pl.iskri.pocketlock

import android.service.notification.NotificationListenerService

class MediaListener : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: MediaListener? = null

        fun notificationCount(): Int = try {
            instance?.activeNotifications?.count { it.isClearable && !it.isOngoing } ?: 0
        } catch (_: Exception) {
            0
        }
    }
}
