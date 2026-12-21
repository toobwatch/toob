package watch.toob.youtubeapi.notifications

import watch.toob.mediaserviceinterfaces.data.MediaGroup
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.mediaserviceinterfaces.data.NotificationState
import watch.toob.youtubeapi.actions.ActionsServiceWrapper
import watch.toob.youtubeapi.common.models.impl.mediagroup.NotificationsMediaGroup
import watch.toob.googlecommon.common.helpers.RetrofitHelper
import watch.toob.youtubeapi.common.models.impl.NotificationStateImpl
import watch.toob.youtubeapi.common.models.impl.mediaitem.NotificationMediaItem

internal open class NotificationsServiceInt {
    private val mService: NotificationsApi = RetrofitHelper.create(NotificationsApi::class.java)

    open fun getItems(): MediaGroup? {
        val result = mService.getNotifications(NotificationsApiHelper.getNotificationsQuery())

        return RetrofitHelper.getWithErrors(result)?.let { NotificationsMediaGroup(it) }
    }

    open fun hideNotification(item: MediaItem?) {
        if (item is NotificationMediaItem) {
            hideNotification(item.hideNotificationToken)
        }
    }

    open fun modifyNotification(notificationState: NotificationState?) {
        if (notificationState is NotificationStateImpl) {
            notificationState.setSelected()

            ActionsServiceWrapper.instance().subscribe(notificationState.channelId, notificationState.params)

            modifyNotification(notificationState.stateParams)
        }
    }

    private fun hideNotification(hideNotificationToken: String?) {
        if (hideNotificationToken == null) {
            return
        }

        val result = mService.getHideNotification(NotificationsApiHelper.getHideNotificationQuery(hideNotificationToken))

        RetrofitHelper.get(result)
    }

    private fun modifyNotification(modifyNotificationParams: String?) {
        if (modifyNotificationParams == null) {
            return
        }

        val result = mService.getModifyNotification(NotificationsApiHelper.getModifyNotificationQuery(modifyNotificationParams))

        RetrofitHelper.getWithErrors(result)
    }
}