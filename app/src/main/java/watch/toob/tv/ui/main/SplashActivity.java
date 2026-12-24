package watch.toob.tv.ui.main;

import android.content.Intent;
import android.os.Bundle;
import watch.toob.common.app.presenters.SplashPresenter;
import watch.toob.common.app.views.SplashView;
import watch.toob.common.misc.DeviceKind;
import watch.toob.common.misc.MotherActivity;

public class SplashActivity extends MotherActivity implements SplashView {
    private static final String TAG = SplashActivity.class.getSimpleName();
    private Intent mNewIntent;
    private SplashPresenter mPresenter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mNewIntent = getIntent();

        mPresenter = SplashPresenter.instance(this);
        mPresenter.setView(this);
        mPresenter.onViewInitialized();

    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        mNewIntent = intent;

        mPresenter.onViewInitialized();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mPresenter.onViewDestroyed();
    }

    @Override
    protected void initTheme() {
        if (!DeviceKind.isTouch(this)) {
            super.initTheme();
        }
    }

    @Override
    protected void applyFullscreenModeIfNeeded() {
        if (!DeviceKind.isTouch(this)) {
            super.applyFullscreenModeIfNeeded();
        }
    }

    @Override
    public Intent getNewIntent() {
        return mNewIntent;
    }

    @Override
    public void finishView() {
        try {
            finish();
        } catch (NullPointerException e) {
            e.printStackTrace();
        }
    }
}
