package watch.toob.common.app.models.data;

import watch.toob.common.utils.Utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Playlist {
    private static final int LOW_RAM_PLAYLIST_MAX_SIZE = 50;
    private static final int HIGH_RAM_PLAYLIST_MAX_SIZE = 300;
    private final int mPlaylistMaxSize;
    private final List<Video> mPlaylist;
    private final List<Video> mSyncedItems;
    private final List<Video> mQueued;
    private final List<Video> mPlayNext;
    private int mCurrentIndex;
    private static Playlist sInstance;

    private Playlist() {
        mPlaylist = new ArrayList<>();
        mSyncedItems = new ArrayList<>();
        mQueued = new ArrayList<>();
        mPlayNext = new ArrayList<>();
        mCurrentIndex = -1;
        mPlaylistMaxSize = Utils.isEnoughRam() ? HIGH_RAM_PLAYLIST_MAX_SIZE : LOW_RAM_PLAYLIST_MAX_SIZE;
    }

    public static Playlist instance() {
        if (sInstance == null) {
            sInstance = new Playlist();
        }

        return sInstance;
    }

    public void clear() {
        mPlaylist.clear();
        mQueued.clear();
        mPlayNext.clear();
        mCurrentIndex = -1;
    }

    public void clearPosition() {
        mCurrentIndex = -1;
    }

    public void addAll(List<Video> videos) {
        mPlaylist.removeAll(videos);
        mPlaylist.addAll(videos);
    }

    public void add(Video video) {
        if (Video.isEmpty(video)) {
            return;
        }

        Video current = getCurrent();

        if (video.equals(current)) {
            replace(current, video);
            return;
        }

        boolean isLastElement = !mPlaylist.isEmpty() && video.equals(mPlaylist.get(mPlaylist.size() - 1));

        remove(video);

        mPlaylist.add(video);

        if (isLastElement) {
            mCurrentIndex++;
        }

        trimPlaylist();
        stripPrevItem();
    }

    public void addToQueue(Video video) {
        if (Video.isEmpty(video)) {
            return;
        }

        add(video);

        if (!video.equals(getCurrent()) && !mQueued.contains(video)) {
            mQueued.add(video);
        }
    }

    public void start(Video video) {
        if (Video.isEmpty(video)) {
            return;
        }

        add(video);

        mQueued.remove(video);
        mPlayNext.remove(video);

        List<Video> waiting = new ArrayList<>();

        for (Video item : mPlaylist) {
            if (mQueued.contains(item)) {
                waiting.add(item);
            }
        }

        for (Video item : waiting) {
            moveToEnd(item);
        }

        mQueued.retainAll(waiting);
        mPlayNext.retainAll(waiting);
    }

    private void moveToEnd(Video video) {
        int index = mPlaylist.indexOf(video);
        Video item = mPlaylist.remove(index);
        mPlaylist.add(item);

        if (index < mCurrentIndex) {
            mCurrentIndex--;
        }
    }

    public void next(Video video) {
        if (Video.isEmpty(video)) {
            return;
        }

        remove(video);

        int nextIdx = mPlaylist.size() > mCurrentIndex ? mCurrentIndex + 1 : mPlaylist.size() - 1;

        if (nextIdx < 0) {
            return;
        }

        while (nextIdx < mPlaylist.size() && mPlayNext.contains(mPlaylist.get(nextIdx))) {
            nextIdx++;
        }

        mPlaylist.add(nextIdx, video);
        mQueued.add(video);
        mPlayNext.add(video);

        trimPlaylist();
        stripPrevItem();
    }

    public void remove(Video video) {
        if (Video.isEmpty(video)) {
            return;
        }

        mQueued.remove(video);
        mPlayNext.remove(video);

        int index = mPlaylist.indexOf(video);

        if (index >= 0) {
            mPlaylist.remove(video);

            if (index < mCurrentIndex) {
                mCurrentIndex--;
            }

            if (mCurrentIndex >= mPlaylist.size()) {
                mCurrentIndex = mPlaylist.size() - 1;
            }
        }
    }

    public boolean contains(Video video) {
        if (Video.isEmpty(video)) {
            return false;
        }

        return mPlaylist.contains(video);
    }

    public boolean containsAfterCurrent(Video video) {
        if (Video.isEmpty(video)) {
            return false;
        }

        List<Video> afterCurrent = getAllAfterCurrent();

        return afterCurrent != null && afterCurrent.contains(video);
    }

    public Video getNext() {
        if (mCurrentIndex >= 0 && (mCurrentIndex + 1) < mPlaylist.size()) {
            return mPlaylist.get(mCurrentIndex + 1);
        }

        return null;
    }

    public Video getPrevious() {
        if ((mCurrentIndex - 1) >= 0) {
            return mPlaylist.get(mCurrentIndex - 1);
        }

        return null;
    }

    public void setCurrent(Video video) {
        if (Video.isEmpty(video)) {
            return;
        }

        int currentPosition = mPlaylist.indexOf(video);

        if (currentPosition >= 0) {
            mCurrentIndex = currentPosition;
            mQueued.remove(video);
            mPlayNext.remove(video);
        } else {
            start(video);
            mCurrentIndex = mPlaylist.indexOf(video);
        }
    }

    public Video getCurrent() {
        if (mCurrentIndex < mPlaylist.size() && mCurrentIndex >= 0) {
            return mPlaylist.get(mCurrentIndex);
        }

        return null;
    }

    public List<Video> getAll() {
        return Collections.unmodifiableList(mPlaylist);
    }

    public List<Video> getAllReversed() {
        List<Video> reversed = new ArrayList<>(mPlaylist.size());
        for (int i = mPlaylist.size() - 1; i >= 0; i--) {
            reversed.add(mPlaylist.get(i));
        }

        return reversed;
    }

    public List<Video> getChangedItems() {
        return Collections.unmodifiableList(mSyncedItems);
    }

    public boolean hasNext() {
        return getNext() != null;
    }

    public List<Video> getAllAfterCurrent() {
        if (mCurrentIndex == -1) {
            return mPlaylist;
        }

        int fromIndex = mCurrentIndex + 1;
        if (fromIndex > 0 && fromIndex < mPlaylist.size()) {
            return mPlaylist.subList(fromIndex, mPlaylist.size());
        }

        return null;
    }

    public void removeAllAfterCurrent() {
        if (mCurrentIndex == -1) {
            return;
        }

        int fromIndex = mCurrentIndex + 1;
        int size = mPlaylist.size();
        if (fromIndex > 0 && fromIndex < size) {
            mPlaylist.subList(fromIndex, size).clear();
        }
    }

    private void trimPlaylist() {
        int size = mPlaylist.size();
        boolean playlistTooBig = size > mPlaylistMaxSize;

        if (playlistTooBig) {
            int toIndex = size - mPlaylistMaxSize;
            mPlaylist.subList(0, toIndex).clear();
            mCurrentIndex -= toIndex;
        }
    }

    private void stripPrevItem() {
        if (mCurrentIndex == -1) {
            return;
        }

        int prevPosition = mCurrentIndex - 1;

        if (prevPosition < mPlaylist.size() && prevPosition >= 0) {
            Video prevItem = mPlaylist.get(prevPosition);
            if (prevItem != null) {
                prevItem.nextMediaItem = null;
                prevItem.shuffleMediaItem = null;
            }
        }
    }

    private void replace(Video origin, Video newItem) {
        int index = mPlaylist.indexOf(origin);

        if (index != -1) {
            mPlaylist.set(index, newItem);
        }
    }

    public void onNewSession() {
        mSyncedItems.clear();
    }

    public void sync(Video origin) {
        if (origin == null) {
            return;
        }

        for (Video video : mPlaylist) {
            if (video.equals(origin)) {
                video.sync(origin);
                break;
            }
        }

        mSyncedItems.remove(origin);
        mSyncedItems.add(origin);
    }
}