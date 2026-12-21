package watch.toob.youtubeapi.notifications.gen

import watch.toob.youtubeapi.common.models.gen.MenuWrapper
import watch.toob.youtubeapi.common.models.gen.NavigationEndpointItem
import watch.toob.youtubeapi.common.models.gen.TextItem
import watch.toob.youtubeapi.common.models.gen.ThumbnailItem

internal data class NotificationAction(
    val openPopupAction: OpenPopupAction?
) {
    data class OpenPopupAction(
        val popup: Popup?
    ) {
        data class Popup(
            val multiPageMenuRenderer: MultiPageMenuRenderer?
        ) {
            data class MultiPageMenuRenderer(
                val sections: List<MenuSection?>?
            ) {
                data class MenuSection(
                    val multiPageMenuNotificationSectionRenderer: MultiPageMenuNotificationSectionRenderer?
                ) {
                    data class MultiPageMenuNotificationSectionRenderer(
                        val items: List<NotificationItem?>?
                    )
                }
            }
        }
    }
}

internal data class NotificationItem(
    val notificationRenderer: NotificationRenderer?
) {
    data class NotificationRenderer(
        val thumbnail: ThumbnailItem?,
        val videoThumbnail: ThumbnailItem?,
        val shortMessage: TextItem?,
        val sentTimeText: TextItem?,
        val contextualMenu: MenuWrapper?,
        val navigationEndpoint: NavigationEndpointItem?
    )
}