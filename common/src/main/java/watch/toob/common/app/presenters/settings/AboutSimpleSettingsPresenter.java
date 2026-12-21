package watch.toob.common.app.presenters.settings;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import watch.toob.appupdatechecker2.AppUpdateChecker;
import watch.toob.sharedutils.helpers.AppInfoHelpers;
import watch.toob.common.R;
import watch.toob.common.app.models.playback.ui.OptionItem;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.app.presenters.dialogs.AppUpdatePresenter;
import watch.toob.common.misc.DeviceKind;
import watch.toob.common.remote.Remote;
import watch.toob.common.utils.QrDialog;
import watch.toob.common.utils.Utils;

public class AboutSimpleSettingsPresenter extends BasePresenter<Void> {
    private final AppUpdateChecker mUpdateChecker;

    public AboutSimpleSettingsPresenter(Context context) {
        super(context);

        mUpdateChecker = new AppUpdateChecker(getContext(), null);
    }

    public static AboutSimpleSettingsPresenter instance(Context context) {
        return new AboutSimpleSettingsPresenter(context);
    }

    public void show() {
        String mainTitle = String.format("%s %s",
                getContext().getString(R.string.app_name),
                AppInfoHelpers.getAppVersionName(getContext()));

        AppDialogPresenter settingsPresenter = AppDialogPresenter.instance(getContext());

        if (getContext().getResources().getStringArray(R.array.update_urls).length > 0) {
            appendAutoUpdateSwitch(settingsPresenter);

            appendUpdateCheckButton(settingsPresenter);
        }

        if (Remote.isEnabled("feedback")) {
            settingsPresenter.appendSingleButton(UiOptionItem.from(
                    getContext().getString(R.string.toob_feedback),
                    option -> openFeedback()));
        }

        settingsPresenter.appendSingleSwitch(UiOptionItem.from(getContext().getString(R.string.toob_send_stats),
                option -> Remote.setStatsEnabled(option.isSelected()), Remote.isStatsEnabled()));
        settingsPresenter.appendSingleSwitch(UiOptionItem.from(getContext().getString(R.string.toob_send_crashes),
                option -> Remote.setCrashReportEnabled(option.isSelected()), Remote.isCrashReportEnabled()));

        appendLicenses(settingsPresenter, getContext().getString(R.string.toob_licenses));

        settingsPresenter.showDialog(mainTitle);
    }

    private void openFeedback() {
        String url = Remote.feedbackUrl(getContext());

        if (DeviceKind.isTouch(getContext())) {
            Utils.openLinkExt(getContext(), url);
        } else {
            QrDialog.show(getContext(), getContext().getString(R.string.toob_feedback_scan), url);
        }
    }

    private void appendLicenses(AppDialogPresenter settingsPresenter, String title) {
        List<OptionItem> options = new ArrayList<>();

        addLicense(options, "TOOB License (PolyForm Strict 1.0.0)", R.raw.toob_license_polyform_strict, false);
        addLicense(options, getContext().getString(R.string.toob_licenses), R.raw.toob_notice_components, true);
        addLicense(options, "MIT License (yuliskov)", R.raw.toob_license_mit_yuliskov, false);
        addLicense(options, "MIT License (DoubleTapPlayerView)", R.raw.toob_license_mit_doubletap, false);
        addLicense(options, "Apache License 2.0", R.raw.toob_license_apache2, false);
        addLicense(options, "BSD 2-Clause License", R.raw.toob_license_bsd2, false);
        addLicense(options, "BSD 3-Clause License", R.raw.toob_license_bsd3, false);
        addLicense(options, "Eclipse Public License 1.0", R.raw.toob_license_epl1, false);
        addLicense(options, "SIL Open Font License 1.1", R.raw.toob_license_ofl, false);

        settingsPresenter.appendStringsCategory(title, options);
    }

    private void addLicense(List<OptionItem> options, String title, int rawId, boolean withIntro) {
        options.add(UiOptionItem.from(title, option -> {
            String text = readRaw(rawId);
            if (withIntro) {
                text = getContext().getString(R.string.toob_licenses_intro) + "\n\n" + text;
            }
            AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
            dialog.appendLongTextCategory(title, UiOptionItem.from(text));
            dialog.showDialog(title);
        }));
    }

    private String readRaw(int rawId) {
        try (InputStream in = getContext().getResources().openRawResource(rawId)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return out.toString("UTF-8");
        } catch (IOException e) {
            return "";
        }
    }

    private void appendAutoUpdateSwitch(AppDialogPresenter settingsPresenter) {
        settingsPresenter.appendSingleSwitch(UiOptionItem.from(getContext().getString(R.string.check_updates_auto), optionItem -> {
            mUpdateChecker.setUpdateCheckEnabled(optionItem.isSelected());
        }, mUpdateChecker.isUpdateCheckEnabled()));
    }

    private void appendUpdateCheckButton(AppDialogPresenter settingsPresenter) {
        OptionItem updateCheckOption = UiOptionItem.from(
                getContext().getString(R.string.check_for_updates),
                option -> AppUpdatePresenter.instance(getContext()).start(true));

        settingsPresenter.appendSingleButton(updateCheckOption);
    }

}
