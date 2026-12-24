package watch.toob.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;

import watch.toob.mediaserviceinterfaces.ServiceManager;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.common.app.presenters.dialogs.AccountSelectionPresenter;
import watch.toob.youtubeapi.service.YouTubeServiceManager;

import io.reactivex.disposables.Disposable;

public class YTSignInPresenter extends SignInPresenter {
    private static final String TAG = YTSignInPresenter.class.getSimpleName();
    private static final String SIGN_IN_URL = "https://yt.be/activate";
    private static final String QR_SIGN_IN_URL = "https://youtube.com/qr/activate/";
    @SuppressLint("StaticFieldLeak")
    private static YTSignInPresenter sInstance;
    private final ServiceManager mService;
    private Disposable mSignInAction;

    private YTSignInPresenter(Context context) {
        super(context);
        mService = YouTubeServiceManager.instance();
    }

    public static YTSignInPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new YTSignInPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public void unhold() {
        RxHelper.disposeActions(mSignInAction);
        sInstance = null;
    }

    @Override
    public void onViewDestroyed() {
        super.onViewDestroyed();
        unhold();
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();
        RxHelper.disposeActions(mSignInAction);
        updateUserCode();
    }

    @Override
    public void onActionClicked() {
        if (getView() != null) {
            getView().close();
        }
    }

    private void updateUserCode() {
        mSignInAction = mService.getSignInService().signInObserve()
                .subscribe(
                        userCode -> {
                            if (getView() != null) {
                                getView().showCode(userCode, SIGN_IN_URL, QR_SIGN_IN_URL + userCode.replace(" ", "-"));
                            }
                        },
                        error -> {
                            Log.e(TAG, "Sign in error: %s", error.getMessage());
                            if (getView() != null) {
                                getView().showCode("", "");
                            }
                        },
                        () -> {
                            if (getView() != null) {
                                getView().close();
                            }

                            AccountSelectionPresenter.instance(getContext()).show(true);
                        }
                 );
    }

    public void start() {
        super.start();
        RxHelper.disposeActions(mSignInAction);
    }
}
