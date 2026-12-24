package watch.toob.common.app.presenters.service;

import android.annotation.SuppressLint;
import android.content.Context;

import watch.toob.mediaserviceinterfaces.data.MediaGroup;
import watch.toob.mediaserviceinterfaces.data.MediaItem;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.common.R;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.local.LocalChanges;
import watch.toob.common.prefs.AppPrefs;
import watch.toob.common.prefs.AppPrefs.ProfileChangeListener;
import watch.toob.common.prefs.GeneralData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SidebarService implements ProfileChangeListener {
    @SuppressLint("StaticFieldLeak")
    private static SidebarService sInstance;
    private final Context mContext;
    private List<Video> mPinnedItems;
    private final Map<Integer, Integer> mDefaultSections = new LinkedHashMap<>();
    private final AppPrefs mPrefs;
    private boolean mIsSettingsSectionEnabled;
    private int mBootSectionId;
    private final static int RESERVED_ID = 100;

    private SidebarService(Context context) {
        mContext = context.getApplicationContext();
        mPrefs = AppPrefs.instance(context);
        mPrefs.addListener(this);
        initSections();
        restoreState();
    }

    public static SidebarService instance(Context context) {
        if (sInstance == null && context != null) {
            sInstance = new SidebarService(context.getApplicationContext());
        }

        return sInstance;
    }

    public Collection<Video> getPinnedItems() {
        return Collections.unmodifiableList(mPinnedItems);
    }

    public int addPinnedItem(Video item) {
        if (mPinnedItems.contains(item)) {
            return -1;
        }

        int idx = Helpers.indexOfFirst(mPinnedItems, obj -> obj.getId() > RESERVED_ID);

        if (idx != -1) {
            mPinnedItems.add(idx, item);
        } else {
            mPinnedItems.add(item);
        }
        persistState();

        return idx;
    }

    public void removePinnedItem(Video item) {
        mPinnedItems.remove(item);
        persistState();
    }

    public List<Video> getFavorites() {
        List<Video> result = new ArrayList<>();
        Set<String> known = new HashSet<>();

        for (Video item : mPinnedItems) {
            String id = favoriteId(item);
            if (id != null && known.add(id)) {
                result.add(item);
            }
        }

        return result;
    }

    public void replaceFavorites(List<Video> items) {
        List<Video> fresh = distinctFavorites(items, new HashSet<>());
        Helpers.removeIf(mPinnedItems, item -> favoriteId(item) != null);
        mPinnedItems.addAll(fresh);
        persistState();
        LocalChanges.favoritesChanged();
    }

    public void mergeFavorites(List<Video> items) {
        Set<String> known = new HashSet<>();
        for (Video item : getFavorites()) {
            known.add(favoriteId(item));
        }

        List<Video> fresh = distinctFavorites(items, known);
        if (fresh.isEmpty()) {
            return;
        }

        mPinnedItems.addAll(fresh);
        persistState();
        LocalChanges.favoritesChanged();
    }

    public boolean isFavorite(Video item) {
        return findFavorite(favoriteId(item)) != null;
    }

    public Video findFavoriteChannel(String title) {
        if (title == null || title.isEmpty()) {
            return null;
        }

        for (Video item : getFavorites()) {
            if (item.playlistId == null && !item.isPlaylistAsChannel() && title.equalsIgnoreCase(item.title)) {
                return item;
            }
        }

        return null;
    }

    public void addFavorite(Video item) {
        mergeFavorites(Collections.singletonList(item));
    }

    public void removeFavorite(Video item) {
        String id = favoriteId(item);
        if (findFavorite(id) == null) {
            return;
        }

        Iterator<Video> items = mPinnedItems.iterator();
        while (items.hasNext()) {
            if (id.equals(favoriteId(items.next()))) {
                items.remove();
            }
        }
        persistState();
        LocalChanges.favoritesChanged();
    }

    public void describeFavorite(String id, String title, String imageUrl) {
        Video found = findFavorite(id);
        if (found == null) {
            return;
        }

        boolean changed = false;
        if (found.title == null && title != null) {
            found.title = title;
            changed = true;
        }
        if (found.cardImageUrl == null && imageUrl != null) {
            found.cardImageUrl = imageUrl;
            changed = true;
        }
        if (changed) {
            persistState();
            LocalChanges.favoritesChanged();
        }
    }

    public static String favoriteId(Video item) {
        if (item == null || item.sectionId != -1 || item.channelGroupId != null) {
            return null;
        }

        String id = item.playlistId != null ? item.playlistId : item.channelId;

        return id != null && id.startsWith("VL") ? id.substring(2) : id;
    }

    private Video findFavorite(String id) {
        if (id == null) {
            return null;
        }

        for (Video item : mPinnedItems) {
            if (id.equals(favoriteId(item))) {
                return item;
            }
        }

        return null;
    }

    private static List<Video> distinctFavorites(List<Video> items, Set<String> known) {
        List<Video> result = new ArrayList<>();

        if (items == null) {
            return result;
        }

        for (Video item : items) {
            String id = favoriteId(item);
            if (id != null && known.add(id)) {
                result.add(createFavorite(item));
            }
        }

        return result;
    }

    private static Video createFavorite(Video item) {
        boolean isChannel = item.playlistId == null && item.itemType != MediaItem.TYPE_PLAYLIST;
        Video result = new Video();
        result.title = item.title;
        result.secondTitle = isChannel ? null : describeOwner(item);
        result.itemType = isChannel ? MediaItem.TYPE_CHANNEL : MediaItem.TYPE_PLAYLIST;
        result.playlistId = item.playlistId;
        result.playlistParams = item.playlistParams;
        result.channelId = item.playlistId == null ? item.channelId : null;
        result.cardImageUrl = item.cardImageUrl;
        result.badge = isChannel ? null : item.badge;
        return result;
    }

    private static CharSequence describeOwner(Video item) {
        String author = item.author;

        if (author == null || author.isEmpty() || item.secondTitle != null && item.secondTitle.toString().contains(author)) {
            return item.secondTitle;
        }

        return item.secondTitle == null ? author : author + " • " + item.secondTitle;
    }

    public void enableSection(int sectionId, boolean enabled) {
        if (enabled) {
            if (sectionId == MediaGroup.TYPE_SETTINGS) {
                mIsSettingsSectionEnabled = true;
            }

            Video section = Helpers.findFirst(mPinnedItems, item -> item != null && item.sectionId == sectionId);

            if (section != null) {
                return;
            }

            Video item = new Video();
            item.sectionId = sectionId;

            int index = getDefaultSectionIndex(sectionId);

            if (index == -1 || index > mPinnedItems.size()) {
                mPinnedItems.add(item);
            } else {
                mPinnedItems.add(index, item);
            }
        } else {
            Helpers.removeIf(mPinnedItems, item -> item == null || item.sectionId == sectionId);
        }

        persistState();
    }

    public Map<Integer, Integer> getDefaultSections() {
        return mDefaultSections;
    }

    private int getDefaultSectionIndex(int sectionId) {
        int index = -1;

        Collection<Integer> values = mDefaultSections.values();

        for (int item : values) {
            index++;
            if (item == sectionId) {
                break;
            }
        }

        return index;
    }

    public boolean isSectionPinned(int sectionId) {
        Video section = Helpers.findFirst(mPinnedItems, item -> getSectionId(item) == sectionId);
        return section != null;
    }

    public int getSectionIndex(int sectionId) {

        int index = findPinnedItemIndex(sectionId);

        return index;
    }

    public void renameSection(int sectionId, String newTitle) {
        int index = findPinnedItemIndex(sectionId);
        if (index != -1) {
            Video video = mPinnedItems.get(index);
            video.title = newTitle;
            persistState();
        }
    }

    public void moveSectionUp(int sectionId) {
        shiftSection(sectionId, -1);
    }

    public void moveSectionDown(int sectionId) {
        shiftSection(sectionId, 1);
    }

    public boolean canMoveSectionUp(int sectionId) {
        return canShiftSection(sectionId, -1);
    }

    public boolean canMoveSectionDown(int sectionId) {
        return canShiftSection(sectionId, 1);
    }

    private boolean canShiftSection(int sectionId, int shift) {
        int index = findPinnedItemIndex(sectionId);

        if (index != -1) {
            return  index + shift >= 0 && index + shift < mPinnedItems.size();
        }

        return false;
    }

    private void shiftSection(int sectionId, int shift) {
        if (!canShiftSection(sectionId, shift)) {
            return;
        }

        int index = findPinnedItemIndex(sectionId);

        if (index != -1) {
            Video current = mPinnedItems.get(index);
            mPinnedItems.remove(current);

            mPinnedItems.add(index + shift, current);
            persistState();
        }
    }

    private int findPinnedItemIndex(int sectionId) {
        int index = -1;

        for (Video item : mPinnedItems) {
            if (getSectionId(item) == sectionId) {
                index = mPinnedItems.indexOf(item);
                break;
            }
        }

        return index;
    }

    public void setBootSectionId(int sectionId) {
        mBootSectionId = sectionId;

        persistState();
    }

    public int getBootSectionId() {
        return mBootSectionId;
    }

    public void enableSettingsSection(boolean enabled) {
        mIsSettingsSectionEnabled = enabled;

        persistState();
    }

    public boolean isSettingsSectionEnabled() {
        return mIsSettingsSectionEnabled;
    }

    private int getSectionId(Video item) {
        if (item == null) {
            return -1;
        }

        return item.sectionId == -1 ? item.getId() : item.sectionId;
    }

    private void initSections() {
        mDefaultSections.put(R.string.header_notifications, MediaGroup.TYPE_NOTIFICATIONS);
        mDefaultSections.put(R.string.header_home, MediaGroup.TYPE_HOME);
        mDefaultSections.put(R.string.header_shorts, MediaGroup.TYPE_SHORTS);
        mDefaultSections.put(R.string.header_trending, MediaGroup.TYPE_TRENDING);
        mDefaultSections.put(R.string.header_kids_home, MediaGroup.TYPE_KIDS_HOME);
        mDefaultSections.put(R.string.header_sports, MediaGroup.TYPE_SPORTS);
        mDefaultSections.put(R.string.badge_live, MediaGroup.TYPE_LIVE);
        mDefaultSections.put(R.string.header_gaming, MediaGroup.TYPE_GAMING);
        mDefaultSections.put(R.string.header_news, MediaGroup.TYPE_NEWS);
        mDefaultSections.put(R.string.header_music, MediaGroup.TYPE_MUSIC);
        mDefaultSections.put(R.string.header_channels, MediaGroup.TYPE_CHANNEL_UPLOADS);
        mDefaultSections.put(R.string.header_subscriptions, MediaGroup.TYPE_SUBSCRIPTIONS);
        mDefaultSections.put(R.string.header_history, MediaGroup.TYPE_HISTORY);
        mDefaultSections.put(R.string.header_blocked_channels, MediaGroup.TYPE_BLOCKED_CHANNELS);
        mDefaultSections.put(R.string.header_playlists, MediaGroup.TYPE_USER_PLAYLISTS);
        mDefaultSections.put(R.string.my_videos, MediaGroup.TYPE_MY_VIDEOS);
        mDefaultSections.put(R.string.playback_queue_category_title, MediaGroup.TYPE_PLAYBACK_QUEUE);
        mDefaultSections.put(R.string.header_settings, MediaGroup.TYPE_SETTINGS);
    }

    private void initPinnedItems() {
        for (int sectionId : mDefaultSections.values()) {
            enableSection(sectionId, !Helpers.equalsAny(sectionId, new int[] {
                    MediaGroup.TYPE_NOTIFICATIONS,
                    MediaGroup.TYPE_PLAYBACK_QUEUE,
                    MediaGroup.TYPE_TRENDING,
                    MediaGroup.TYPE_BLOCKED_CHANNELS
            }));
        }
    }

    private void cleanupPinnedItems() {
        Helpers.removeDuplicates(mPinnedItems);

        Helpers.removeIf(mPinnedItems, item -> {
            if (item == null) {
                return true;
            }

            item.videoId = null;

            if (item.getId() < RESERVED_ID && item.getId() >= -1 && item.sectionId == -1) {
                return true;
            }

            return !item.hasPlaylist() && item.channelId == null && item.sectionId == -1 && item.channelGroupId == null && !item.hasReloadPageKey();
        });
    }

    private void restoreState() {
        String data = mPrefs.getSidebarData();

        String[] split = Helpers.splitData(data);

        mPinnedItems = Helpers.parseList(split, 0, Video::fromString);
        mBootSectionId = Helpers.parseInt(split, 1, MediaGroup.TYPE_HOME);
        mIsSettingsSectionEnabled = Helpers.parseBoolean(split, 2, true);

        transferOldPinnedItems();

        if (mPinnedItems.isEmpty()) {
            initPinnedItems();
        }

        enableSection(MediaGroup.TYPE_SETTINGS, true);

        cleanupPinnedItems();
    }

    private void transferOldPinnedItems() {
        if (mPinnedItems != null && !mPinnedItems.isEmpty()) {
            return;
        }

        List<Video> oldPinnedItems = GeneralData.instance(mContext).getOldPinnedItems();

        if (oldPinnedItems != null && !oldPinnedItems.isEmpty()) {
            mPinnedItems = oldPinnedItems;
        }
    }

    public void persistState() {
        mPrefs.setSidebarData(Helpers.mergeData(mPinnedItems, mBootSectionId, mIsSettingsSectionEnabled));
    }

    @Override
    public void onProfileChanged() {
        restoreState();
        LocalChanges.favoritesChanged();
    }
}
