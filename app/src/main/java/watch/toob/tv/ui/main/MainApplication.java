package watch.toob.tv.ui.main;

import android.os.Build.VERSION;

import androidx.annotation.NonNull;
import androidx.multidex.MultiDexApplication;
import androidx.work.Configuration;

import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.common.app.models.data.BrowseSection;
import watch.toob.common.app.presenters.BrowsePresenter;
import watch.toob.common.app.views.AddDeviceView;
import watch.toob.common.app.views.AppDialogView;
import watch.toob.common.app.views.BrowseView;
import watch.toob.common.app.views.ChannelUploadsView;
import watch.toob.common.app.views.ChannelView;
import watch.toob.common.app.views.PlaybackView;
import watch.toob.common.app.views.SearchView;
import watch.toob.common.app.views.SignInView;
import watch.toob.common.app.views.SplashView;
import watch.toob.common.app.views.ViewManager;
import watch.toob.common.app.views.WebBrowserView;
import watch.toob.common.exoplayer.ExoMediaSourceFactory;
import watch.toob.common.misc.DeviceKind;
import watch.toob.common.prefs.NetworkData;
import watch.toob.common.prefs.PlayerData;
import watch.toob.common.prefs.PlayerTweaksData;
import watch.toob.common.remote.Remote;
import watch.toob.tv.ui.adddevice.AddDeviceActivity;
import watch.toob.tv.redesign.HomeActivity;
import watch.toob.tv.redesign.phone.PhoneActivity;
import watch.toob.tv.redesign.channel.ToobChannelActivity;
import watch.toob.tv.redesign.channel.ToobChannelUploadsActivity;
import watch.toob.tv.redesign.dialog.ToobDialogActivity;
import watch.toob.tv.redesign.signin.ToobSignInActivity;
import android.app.Activity;
import watch.toob.tv.ui.dialogs.AppDialogActivity;
import watch.toob.tv.ui.dialogs.AppDialogActivityOpaque;
import watch.toob.tv.ui.playback.PlaybackActivity;
import watch.toob.tv.ui.search.tags.SearchTagsActivity;
import watch.toob.tv.ui.webbrowser.WebBrowserActivity;

import org.conscrypt.Conscrypt;

import java.lang.Thread.UncaughtExceptionHandler;
import java.security.Provider;
import java.security.Security;

public class MainApplication extends MultiDexApplication implements Configuration.Provider {
    static {
        System.setProperty("http.keepAlive", "false");
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Remote.init(this);

        Provider conscryptProvider = null;
        try {
            conscryptProvider = Conscrypt.newProvider();
        } catch (Throwable e) {
        }

        if (conscryptProvider != null && NetworkData.instance(this).isConscryptEnabled()) {
            try {
                Security.insertProviderAt(conscryptProvider, 1);
            } catch (Throwable e) {
            }
        }

        setupGlobalExceptionHandler();
        setupViewManager();
        ExoMediaSourceFactory.installSabrLiveHead();
    }

    @NonNull
    @Override
    public Configuration getWorkManagerConfiguration() {
        return new Configuration.Builder().build();
    }

    private void setupViewManager() {
        ViewManager viewManager = ViewManager.instance(this);

        boolean touch = DeviceKind.isTouch(this);
        Class<? extends Activity> home = touch ? PhoneActivity.class : HomeActivity.class;

        viewManager.setRoot(home);
        viewManager.register(SplashView.class, SplashActivity.class);
        viewManager.register(BrowseView.class, home);
        viewManager.register(AppDialogView.class, ToobDialogActivity.class, home);
        viewManager.register(SignInView.class, ToobSignInActivity.class, home);
        viewManager.register(AddDeviceView.class, AddDeviceActivity.class, home);
        viewManager.register(WebBrowserView.class, WebBrowserActivity.class, home);

        if (touch) {
            viewManager.register(PlaybackView.class, home);
            viewManager.register(SearchView.class, home);
            viewManager.register(ChannelView.class, home);
            viewManager.register(ChannelUploadsView.class, home);
        } else {
            viewManager.register(PlaybackView.class, PlaybackActivity.class, home);
            viewManager.register(SearchView.class, SearchTagsActivity.class, home);
            viewManager.register(ChannelView.class, ToobChannelActivity.class, home);
            viewManager.register(ChannelUploadsView.class, ToobChannelUploadsActivity.class, home);
        }
    }

    private static Class<? extends AppDialogActivity> getDialogClass() {
        Class<? extends AppDialogActivity> dialogClass;

        if (VERSION.SDK_INT == 26
                && Helpers.equalsAny(Helpers.getCrashlyticsDeviceName(),
                "4S806_Z51S1 (Panasonic)",
                "5S72Z_G20S (Panasonic)",
                "9S60Z_ZQ21S (Panasonic)",
                "Android Smart TV (MStar)",
                "Xgimi TV (Xgimi Technology Co.,Ltd)",
                "XGIMI TV (Xgimi Technology Co.,Ltd)"
        )) {
            dialogClass = AppDialogActivityOpaque.class;
        } else {
            dialogClass = AppDialogActivity.class;
        }
        return dialogClass;
    }

    private void setupGlobalExceptionHandler() {
        UncaughtExceptionHandler defaultHandler = Thread.getDefaultUncaughtExceptionHandler();

        if (defaultHandler == null) {
            return;
        }

        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            if (shouldIgnore(e)) {
                MessageHelpers.showLongMessage(this, e.getMessage());
                return;
            }

            Remote.recordCrash(e);
            applyCrashFixes(e);

            defaultHandler.uncaughtException(t, e);
        });
    }

    private boolean shouldIgnore(Throwable e) {

        return Helpers.containsAny(e.getMessage(),
                "KatnissVoiceInteractionService", "ListenableFuture", "Missing android.support.FILE_PROVIDER_PATHS meta-data",
                "Error receiving broadcast Intent { act=android.hardware.usb.action.USB_DEVICE_ATTACHED flg=0x10 }")
                || e.getClass().getName().startsWith("org.chromium");
    }

    private Throwable wrapWithAdditionalInfo(Throwable e) {
        if (Helpers.equalsAny(e.getMessage(),
                "parameter must be a descendant of this view",
                "Attempt to invoke virtual method 'android.view.ViewGroup$LayoutParams android.view.View.getLayoutParams()' on a null object reference")) {
            Class<?> view = ViewManager.instance(getApplicationContext()).getTopView();
            BrowseSection section = null;

            if (view == BrowseView.class) {
                section = BrowsePresenter.instance(getApplicationContext()).getCurrentSection();
            }

            e = new RuntimeException("A crash in the view " + view.getSimpleName() + ", section id " + (section != null ? section.getId() : "-1"), e);
        }
        return e;
    }

    private void applyCrashFixes(Throwable e) {
        if (e instanceof OutOfMemoryError || e.getCause() instanceof OutOfMemoryError) {
            Class<?> view = ViewManager.instance(getApplicationContext()).getTopView();
            if (view == PlaybackView.class) {
                PlayerTweaksData tweaksData = PlayerTweaksData.instance(getApplicationContext());
                PlayerData playerData = PlayerData.instance(getApplicationContext());
                int playerDataSource = tweaksData.getPlayerDataSource();
                int videoBufferType = playerData.getVideoBufferType();
                if (playerDataSource == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP) {
                    tweaksData.setPlayerDataSource(PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT);
                    tweaksData.persistNow();
                } else if (videoBufferType == PlayerData.BUFFER_HIGH || videoBufferType == PlayerData.BUFFER_HIGHEST) {
                    playerData.setVideoBufferType(PlayerData.BUFFER_MEDIUM);
                    playerData.persistNow();
                }
            }
        }
    }
}
