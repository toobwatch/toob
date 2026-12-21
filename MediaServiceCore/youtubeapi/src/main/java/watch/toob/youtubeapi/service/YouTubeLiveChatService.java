package watch.toob.youtubeapi.service;

import watch.toob.mediaserviceinterfaces.LiveChatService;
import watch.toob.mediaserviceinterfaces.data.ChatItem;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.youtubeapi.chat.LiveChatServiceInt;
import io.reactivex.Observable;

class YouTubeLiveChatService implements LiveChatService {
    private static YouTubeLiveChatService sInstance;
    private final LiveChatServiceInt mLiveChatServiceInt;

    private YouTubeLiveChatService() {
        mLiveChatServiceInt = LiveChatServiceInt.INSTANCE;
    }

    public static YouTubeLiveChatService instance() {
        if (sInstance == null) {
            sInstance = new YouTubeLiveChatService();
        }

        return sInstance;
    }

    @Override
    public Observable<ChatItem> openLiveChatObserve(String chatKey) {
        return RxHelper.createLong(emitter -> {
            mLiveChatServiceInt.openLiveChat(
                    chatKey, emitter::onNext
            );

            emitter.onComplete();
        });
    }
}
