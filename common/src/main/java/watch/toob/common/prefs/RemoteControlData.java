package watch.toob.common.prefs;

import android.annotation.SuppressLint;
import android.content.Context;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.prefs.common.DataChangeBase;
import java.util.UUID;

public class RemoteControlData extends DataChangeBase {
    private static final String DEVICE_LINK_DATA = "device_link_data";
    @SuppressLint("StaticFieldLeak")
    private static RemoteControlData sInstance;
    private final Context mContext;
    private final AppPrefs mAppPrefs;
    private boolean mIsDeviceLinkEnabled;
    private boolean mIsRunInBackgroundEnabled;
    private boolean mIsFinishOnDisconnectEnabled;
    private boolean mIsConnectMessagesEnabled;
    private boolean mIsRemoteHistoryDisabled;
    private Video mLastVideo;
    private boolean mIsConnectedBefore;
    private boolean mIsDialEnabled;
    private String mDialUdn;

    private RemoteControlData(Context context) {
        mContext = context;
        mAppPrefs = AppPrefs.instance(mContext);
        restoreState();
    }

    public static RemoteControlData instance(Context context) {
        if (sInstance == null) {
            sInstance = new RemoteControlData(context.getApplicationContext());
        }

        return sInstance;
    }

    public void enableDeviceLink(boolean select) {
        mIsDeviceLinkEnabled = select;
        persistState();
    }

    public boolean isDeviceLinkEnabled() {
        return mIsDeviceLinkEnabled;
    }

    public void enableFinishOnDisconnect(boolean enable) {
        mIsFinishOnDisconnectEnabled = enable;
        persistState();
    }

    public boolean isFinishOnDisconnectEnabled() {
        return mIsFinishOnDisconnectEnabled;
    }

    public void enableConnectMessages(boolean enable) {
        mIsConnectMessagesEnabled = enable;
        persistState();
    }

    public boolean isConnectMessagesEnabled() {
        return mIsConnectMessagesEnabled;
    }

    public void disableRemoteHistory(boolean disable) {
        mIsRemoteHistoryDisabled = disable;
        persistState();
    }

    public boolean isRemoteHistoryDisabled() {
        return mIsRemoteHistoryDisabled;
    }

    public Video getLastVideo() {
        return mLastVideo;
    }

    public void setLastVideo(Video video) {
        mLastVideo = video;
        persistState();
    }

    public void enableDial(boolean enable) {
        mIsDialEnabled = enable;
        persistState();
    }

    public boolean isDialEnabled() {
        return mIsDialEnabled;
    }

    public boolean isRemoteListeningEnabled() {
        return mIsDeviceLinkEnabled || mIsDialEnabled;
    }

    public String getDialUdn() {
        if (mDialUdn == null) {
            mDialUdn = UUID.randomUUID().toString();
            persistState();
        }
        return mDialUdn;
    }

    public void setConnectedBefore(boolean connected) {
        mIsConnectedBefore = connected;
        persistState();
    }

    public boolean isConnectedBefore() {
        return mIsConnectedBefore;
    }

    private void restoreState() {
        String data = mAppPrefs.getData(DEVICE_LINK_DATA);

        String[] split = Helpers.splitData(data);

        mIsDeviceLinkEnabled = Helpers.parseBoolean(split, 2, false);
        mIsFinishOnDisconnectEnabled = Helpers.parseBoolean(split, 3, false);
        mIsConnectMessagesEnabled = Helpers.parseBoolean(split, 4, false);
        mIsRemoteHistoryDisabled = Helpers.parseBoolean(split, 5, false);
        mLastVideo = Helpers.parseItem(split, 6, Video::fromString);
        mIsConnectedBefore = Helpers.parseBoolean(split, 7, false);
        mIsDialEnabled = Helpers.parseBoolean(split, 8, false);
        mDialUdn = Helpers.parseStr(split, 9);
    }

    private void persistState() {
        mAppPrefs.setData(DEVICE_LINK_DATA, Helpers.mergeData(
                null, null, mIsDeviceLinkEnabled, mIsFinishOnDisconnectEnabled, mIsConnectMessagesEnabled,
                mIsRemoteHistoryDisabled, mLastVideo, mIsConnectedBefore, mIsDialEnabled, mDialUdn
        ));

        onDataChange();
    }
}
