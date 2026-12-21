package watch.toob.mediaserviceinterfaces;

import watch.toob.mediaserviceinterfaces.data.MediaGroup;
import watch.toob.mediaserviceinterfaces.data.MediaItem;
import watch.toob.mediaserviceinterfaces.data.NotificationState;
import io.reactivex.Observable;

public interface NotificationsService {
    MediaGroup getNotificationItems();
    void hideNotification(MediaItem item);
    void setNotificationState(NotificationState state);

    Observable<MediaGroup> getNotificationItemsObserve();
    Observable<Void> hideNotificationObserve(MediaItem item);
    Observable<Void> setNotificationStateObserve(NotificationState state);
}
