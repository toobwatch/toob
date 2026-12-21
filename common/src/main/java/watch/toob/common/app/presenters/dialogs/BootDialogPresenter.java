package watch.toob.common.app.presenters.dialogs;

import android.annotation.SuppressLint;
import android.content.Context;
import watch.toob.common.app.presenters.base.BasePresenter;

public class BootDialogPresenter extends BasePresenter<Void> {
    @SuppressLint("StaticFieldLeak")
    private static BootDialogPresenter sInstance;

    public BootDialogPresenter(Context context) {
        super(context);
    }

    public static BootDialogPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new BootDialogPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public void start() {
        startUpdatePresenter();
    }

    public void checkNow() {
        AppUpdatePresenter.instance(getContext()).start(true);
    }

    private void startUpdatePresenter() {
        AppUpdatePresenter updatePresenter = AppUpdatePresenter.instance(getContext());
        updatePresenter.start(false);
    }

}
