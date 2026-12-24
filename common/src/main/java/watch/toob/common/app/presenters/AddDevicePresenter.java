package watch.toob.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;
import watch.toob.mediaserviceinterfaces.ServiceManager;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.app.views.AddDeviceView;
import watch.toob.common.prefs.RemoteControlData;
import watch.toob.common.utils.Utils;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.youtubeapi.service.YouTubeServiceManager;
import io.reactivex.disposables.Disposable;

public class AddDevicePresenter extends BasePresenter<AddDeviceView> {
    private static final String TAG = AddDevicePresenter.class.getSimpleName();
    private static final long TRIAL_TIME_MS = 10 * 60 * 1_000;
    @SuppressLint("StaticFieldLeak")
    private static AddDevicePresenter sInstance;
    @SuppressLint("StaticFieldLeak")
    private static Context sTrialContext;
    private static final Runnable sTrialEnd = AddDevicePresenter::disableUnusedLink;
    private final ServiceManager mService;
    private Disposable mDeviceCodeAction;

    private AddDevicePresenter(Context context) {
        super(context);
        mService = YouTubeServiceManager.instance();
    }

    public static AddDevicePresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new AddDevicePresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public void unhold() {
        RxHelper.disposeActions(mDeviceCodeAction);
        sInstance = null;
    }

    @Override
    public void onViewDestroyed() {
        super.onViewDestroyed();
        unhold();
    }

    @Override
    public void onViewInitialized() {
        enableLink();
        updateDeviceCode();
    }

    public void disconnect() {
        RemoteControlData data = RemoteControlData.instance(getContext());
        data.setConnectedBefore(false);
        data.setConnected(false);
        data.startTrial();
        watchTrial(data);

        RxHelper.disposeActions(mDeviceCodeAction);
        mDeviceCodeAction = RxHelper.execute(
                mService.getRemoteControlService().resetDataObserve(),
                error -> updateDeviceCode(),
                this::updateDeviceCode
        );
    }

    private void updateDeviceCode() {
        RxHelper.disposeActions(mDeviceCodeAction);
        mDeviceCodeAction = mService.getRemoteControlService().getPairingCodeObserve()
                .subscribe(
                        deviceCode -> {
                            RemoteControlData data = RemoteControlData.instance(getContext());
                            if (!data.isConnected()) {
                                data.restartListening();
                            }
                            showCode(deviceCode);
                        },
                        error -> {
                            Log.e(TAG, "Get pairing code error: %s", error.getMessage());
                            showCode(null);
                        }
                );
    }

    private void showCode(String code) {
        if (getView() != null) {
            getView().showCode(code);
        }
    }

    public void start() {
        RxHelper.disposeActions(mDeviceCodeAction);
        getViewManager().startView(AddDeviceView.class);
    }

    public static void endTrial() {
        Utils.removeCallbacks(sTrialEnd);
        sTrialContext = null;
    }

    private void enableLink() {
        RemoteControlData data = RemoteControlData.instance(getContext());

        if (!data.isDeviceLinkEnabled()) {
            data.startTrial();
            Utils.updateRemoteControlService(getContext());
        }

        watchTrial(data);
    }

    private void watchTrial(RemoteControlData data) {
        if (data.isTrial()) {
            sTrialContext = getContext().getApplicationContext();
            Utils.postDelayed(sTrialEnd, TRIAL_TIME_MS);
        }
    }

    public static void endStaleTrial(Context context) {
        if (context != null && sTrialContext == null) {
            closeTrial(context);
        }
    }

    private static void disableUnusedLink() {
        Context context = sTrialContext;

        if (context == null) {
            return;
        }

        if (sInstance != null && sInstance.getView() != null) {
            Utils.postDelayed(sTrialEnd, TRIAL_TIME_MS);
            return;
        }

        sTrialContext = null;
        closeTrial(context);
    }

    private static void closeTrial(Context context) {
        RemoteControlData data = RemoteControlData.instance(context);

        if (!data.isTrial()) {
            return;
        }

        if (data.isConnected() || data.isConnectedBefore()) {
            data.endTrial();
        } else {
            data.enableDeviceLink(false);
            Utils.updateRemoteControlService(context);
        }
    }
}
