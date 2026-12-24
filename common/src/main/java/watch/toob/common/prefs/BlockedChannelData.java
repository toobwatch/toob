package watch.toob.common.prefs;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.Pair;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.prefs.AppPrefs.ProfileChangeListener;
import watch.toob.common.utils.Utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class BlockedChannelData implements ProfileChangeListener {
    private static final String BLOCKED_CHANNEL_DATA = "blocked_channel_data";
    private static final Pattern HIDDEN_CHARS = Pattern.compile("[\u200B-\u200F\u202A-\u202E\u2060-\u2069\uFEFF]");
    private static final Pattern SPACES = Pattern.compile("[\\s\u00A0\u2000-\u200A\u202F]+");
    @SuppressLint("StaticFieldLeak")
    private static BlockedChannelData sInstance;
    private final AppPrefs mPrefs;
    private volatile List<Channel> mChannels = Collections.emptyList();
    private final Runnable mPersistStateInt = this::persistStateInt;
    private final List<BlockedChannelListener> mListeners = new ArrayList<>();
    private final Map<String, String> mOwners = new ConcurrentHashMap<>();

    private static class Channel {
        public final String channelId;
        public final String channelName;
        private final String mPlainId;
        private final String mPlainName;

        public Channel(String channelId, String channelName) {
            this.channelId = channelId;
            this.channelName = firstPart(channelName);
            mPlainId = isChannelId(channelId) ? channelId : null;
            mPlainName = plain(this.channelName);
        }

        private static String firstPart(String name) {
            if (name == null) {
                return null;
            }

            String[] parts = Video.INFO_DELIM.split(name.trim());
            return parts.length > 0 && !parts[0].trim().isEmpty() ? parts[0].trim() : name;
        }

        private static String plain(String name) {
            if (name == null) {
                return null;
            }

            String result = SPACES.matcher(HIDDEN_CHARS.matcher(name).replaceAll("")).replaceAll(" ").trim().toLowerCase(Locale.ROOT);
            return result.isEmpty() ? null : result;
        }

        public boolean isSame(Channel channel) {
            if (mPlainId != null && channel.mPlainId != null) {
                return mPlainId.equals(channel.mPlainId);
            }

            return mPlainName != null && mPlainName.equals(channel.mPlainName);
        }

        public static Channel fromString(String specs) {
            String[] split = Helpers.splitObj(specs);

            if (split == null || split.length != 2) {
                return null;
            }

            return new Channel(Helpers.parseStr(split[0]), Helpers.parseStr(split[1]));
        }

        @Override
        public boolean equals(@Nullable Object obj) {
            if (obj instanceof Channel) {
                Channel channel = (Channel) obj;

                return Helpers.equals(channelId, channel.channelId) && Helpers.equals(channelName, channel.channelName);
            }

            return false;
        }

        @Override
        public int hashCode() {
            return Helpers.hashCodeAny(channelId, channelName);
        }

        @NonNull
        @Override
        public String toString() {
            return Helpers.mergeObj(channelId, channelName);
        }
    }

    public interface BlockedChannelListener {
        void onChanged();
    }

    private BlockedChannelData(Context context) {
        mPrefs = AppPrefs.instance(context);
        mPrefs.addListener(this);
        restoreState();
    }

    public static BlockedChannelData instance(Context context) {
        if (sInstance == null) {
            sInstance = new BlockedChannelData(context.getApplicationContext());
        }

        return sInstance;
    }

    public static boolean isChannelId(String channelId) {
        return Helpers.startsWith(channelId, "UC");
    }

    public synchronized void addChannel(String channelId, String channelName) {
        if (Helpers.allNulls(channelId, channelName)) {
            return;
        }

        Channel channel = new Channel(channelId, channelName);
        List<Channel> channels = without(channel);
        channels.add(channel);
        setChannels(channels);

        persistState();
        notifyListeners();
    }

    public synchronized void removeChannel(String channelId, String channelName) {
        if (Helpers.allNulls(channelId, channelName) || mChannels.isEmpty()) {
            return;
        }

        mChannels = without(new Channel(channelId, channelName));

        persistState();
        notifyListeners();
    }

    public synchronized void renameChannel(String channelId, String channelName) {
        Channel renamed = new Channel(channelId, channelName);

        if (renamed.mPlainId == null || renamed.mPlainName == null) {
            return;
        }

        for (Channel item : mChannels) {
            if (renamed.mPlainId.equals(item.mPlainId)) {
                List<Channel> channels = without(renamed);
                channels.add(renamed);
                setChannels(channels);
                persistState();
                return;
            }
        }
    }

    public boolean containsChannel(String channelId, String channelName) {
        if (Helpers.allNulls(channelId, channelName) || mChannels.isEmpty()) {
            return false;
        }

        Channel channel = new Channel(channelId, channelName);

        for (Channel item : mChannels) {
            if (item.isSame(channel)) {
                return true;
            }
        }

        return false;
    }

    public void rememberOwner(String videoId, String channelId) {
        if (videoId != null && isChannelId(channelId)) {
            mOwners.put(videoId, channelId);
        }
    }

    public boolean containsVideo(String videoId) {
        String channelId = videoId != null ? mOwners.get(videoId) : null;

        return channelId != null && containsChannel(channelId, null);
    }

    private List<Channel> without(Channel channel) {
        List<Channel> channels = new ArrayList<>();

        for (Channel item : mChannels) {
            if (!item.isSame(channel) && !item.equals(channel)) {
                channels.add(item);
            }
        }

        return channels;
    }

    private void setChannels(List<Channel> channels) {
        Collections.sort(channels, (channel1, channel2) -> Helpers.compareToIgnoreCase(channel1.channelName, channel2.channelName));
        mChannels = channels;
    }

    public List<Pair<String, String>> getChannelIdsWithNames() {
        List<Pair<String, String>> result = new ArrayList<>();

        for (Channel item : mChannels) {
            result.add(new Pair<>(item.channelId, item.channelName));
        }

        return result;
    }

    public Set<String> getChannelKeys() {
        Set<String> result = new HashSet<>();

        for (Channel item : mChannels) {
            result.add(item.mPlainId != null ? item.mPlainId : String.valueOf(item.mPlainName));
        }

        return result;
    }

    public int getChannelCount() {
        return mChannels.size();
    }

    public boolean isEmpty() {
        return mChannels.isEmpty();
    }

    public void clear() {
        mChannels = Collections.emptyList();
        persistState();
    }

    private synchronized void restoreState() {
        String data = mPrefs.getProfileData(BLOCKED_CHANNEL_DATA);

        String[] split = Helpers.splitData(data);

        setChannels(Helpers.parseList(split, 0, Channel::fromString));

        restoreOldData(split);
    }

    private void restoreOldData(String[] split) {
        Map<String, String> channelIdsWithNames = Helpers.parseMap(split, 1, Helpers::parseStr, Helpers::parseStr);

        if (!channelIdsWithNames.isEmpty()) {
            for (Entry<String, String> entry : channelIdsWithNames.entrySet()) {
                Channel channel = new Channel(entry.getKey(), entry.getValue());
                List<Channel> channels = without(channel);

                if (channels.size() == mChannels.size()) {
                    channels.add(channel);
                    setChannels(channels);
                }
            }
        }
    }

    public void persistNow() {
        Utils.post(mPersistStateInt);
    }

    private void persistState() {
        Utils.postDelayed(mPersistStateInt, 300);
    }

    private void persistStateInt() {
        mPrefs.setProfileData(BLOCKED_CHANNEL_DATA, Helpers.mergeData(
                mChannels, null));
    }

    public void addListener(BlockedChannelListener listener) {
        if (!mListeners.contains(listener)) {
            mListeners.add(listener);
        }
    }

    public void removeListener(BlockedChannelListener listener) {
        mListeners.remove(listener);
    }

    private void notifyListeners() {
        for (BlockedChannelListener listener : mListeners) {
            listener.onChanged();
        }
    }

    @Override
    public void onProfileChanged() {
        restoreState();
    }
}