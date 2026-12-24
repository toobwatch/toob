package watch.toob.common.app.presenters.dialogs;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.SystemClock;
import watch.toob.appupdatechecker2.AppUpdateChecker;
import watch.toob.appupdatechecker2.AppUpdateCheckerListener;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.common.R;
import watch.toob.common.app.models.playback.ui.OptionItem;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.remote.Remote;
import watch.toob.common.utils.LoadingManager;
import watch.toob.common.utils.Utils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class AppUpdatePresenter extends BasePresenter<Void> implements AppUpdateCheckerListener {
    @SuppressLint("StaticFieldLeak")
    private static AppUpdatePresenter sInstance;
    private final AppUpdateChecker mUpdateChecker;
    private final AppDialogPresenter mSettingsPresenter;
    private final String[] mUpdateManifestUrls;
    private static final long CHECK_TIMEOUT_MS = 10 * 60 * 1_000;
    private static boolean sIsForceCheck;
    private static long sCheckStartedMs;
    private static PendingUpdate sPendingUpdate;

    private static class PendingUpdate {
        final String versionName;
        final List<String> changelog;
        final String apkPath;

        PendingUpdate(String versionName, List<String> changelog, String apkPath) {
            this.versionName = versionName;
            this.changelog = changelog;
            this.apkPath = apkPath;
        }

        boolean isValid() {
            return apkPath != null && new File(apkPath).length() > 0;
        }
    }

    public AppUpdatePresenter(Context context) {
        super(context);
        mUpdateChecker = new AppUpdateChecker(context, this);
        mSettingsPresenter = AppDialogPresenter.instance(context);
        String[] fallbackUrls = context.getResources().getStringArray(R.array.update_urls);
        mUpdateManifestUrls = new String[fallbackUrls.length + 1];
        mUpdateManifestUrls[0] = Remote.updateUrl(context);
        System.arraycopy(fallbackUrls, 0, mUpdateManifestUrls, 1, fallbackUrls.length);
    }

    public static AppUpdatePresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new AppUpdatePresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public static void unhold() {
        sInstance = null;
    }

    public void start(boolean forceCheck) {
        if (forceCheck) {
            sIsForceCheck = true;
            LoadingManager.showLoading(getContext(), true);

            if (!isCheckRunning()) {
                sCheckStartedMs = SystemClock.elapsedRealtime();
                mUpdateChecker.forceCheckForUpdates(mUpdateManifestUrls);
            }

            return;
        }

        if (isCheckRunning()) {
            return;
        }

        if (sPendingUpdate != null) {
            if (sPendingUpdate.isValid()) {
                showUpdateDialog(false);
                return;
            }

            sPendingUpdate = null;
        }

        if (Remote.isUpdateCheckDue(getContext())) {
            sIsForceCheck = false;
            sCheckStartedMs = SystemClock.elapsedRealtime();
            Remote.markUpdateTried(getContext());
            mUpdateChecker.checkForUpdates(mUpdateManifestUrls);
        }
    }

    private static boolean isCheckRunning() {
        return sCheckStartedMs > 0 && SystemClock.elapsedRealtime() - sCheckStartedMs < CHECK_TIMEOUT_MS;
    }

    @Override
    public void onUpdateFound(String versionName, List<String> changelog, String apkPath) {
        boolean isForceCheck = sIsForceCheck;
        sIsForceCheck = false;
        sCheckStartedMs = 0;

        if (isForceCheck) {
            LoadingManager.showLoading(getContext(), false);
        }

        sPendingUpdate = new PendingUpdate(versionName, changelog, apkPath);
        showUpdateDialog(isForceCheck);
    }

    @Override
    public void onUpdateError(Exception error) {
        boolean isForceCheck = sIsForceCheck;
        boolean isLatestVersion = AppUpdateCheckerListener.LATEST_VERSION.equals(error.getMessage());
        sIsForceCheck = false;
        sCheckStartedMs = 0;

        if (isLatestVersion) {
            sPendingUpdate = null;
            Remote.markUpdateChecked(getContext());
        }

        if (isForceCheck) {
            LoadingManager.showLoading(getContext(), false);

            if (isLatestVersion) {
                MessageHelpers.showMessage(getContext(), R.string.update_not_found);
            } else {
                MessageHelpers.showMessage(getContext(), String.format("%s: %s", getContext().getString(R.string.update_error),
                        error.getCause() != null ? error.getCause().getMessage() : error.getMessage()));
            }
        }

        onFinish();
    }

    private void showUpdateDialog(boolean isForceCheck) {
        PendingUpdate update = sPendingUpdate;

        if (update == null || getContext() == null || getViewManager().isPlayerInForeground() || !Utils.isAppInForegroundFixed()) {
            return;
        }

        if (mSettingsPresenter.isDialogShown() && !isForceCheck) {
            return;
        }

        mSettingsPresenter.appendSingleButton(
                UiOptionItem.from(getContext().getString(R.string.install_update), optionItem -> {
                    GeneralData.instance(getContext()).setChangelog(update.changelog);
                    mUpdateChecker.installUpdate();
                }, false));
        mSettingsPresenter.appendStringsCategory(getContext().getString(R.string.update_changelog), createChangelogOptions(update.changelog));

        mSettingsPresenter.setId(AppDialogPresenter.UPDATE_DIALOG_ID);
        mSettingsPresenter.showDialog(String.format("%s %s", getContext().getString(R.string.app_name), update.versionName), AppUpdatePresenter::unhold);

        sPendingUpdate = null;
        Remote.markUpdateChecked(getContext());
    }

    private List<OptionItem> createChangelogOptions(List<String> changelog) {
        List<OptionItem> options = new ArrayList<>();

        if (changelog != null) {
            for (String change : changelog) {
                options.add(UiOptionItem.from(change));
            }
        }

        return options;
    }

}
