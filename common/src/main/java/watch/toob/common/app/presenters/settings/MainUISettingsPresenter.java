package watch.toob.common.app.presenters.settings;

import android.content.Context;
import android.os.Build;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.common.utils.AppDialogUtil;
import watch.toob.common.R;
import watch.toob.common.app.models.playback.ui.OptionItem;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.misc.DeviceKind;
import watch.toob.common.prefs.DeArrowData;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.prefs.MainUIData;
import watch.toob.common.prefs.PlayerData;

import java.util.ArrayList;
import java.util.List;

public class MainUISettingsPresenter extends BasePresenter<Void> {
    private final MainUIData mMainUIData;
    private final GeneralData mGeneralData;
    private final PlayerData mPlayerData;
    private final DeArrowData mDeArrowData;
    private boolean mRestartApp;
    private final Runnable mOnFinish = () -> {
        if (mRestartApp) {
            mRestartApp = false;
            MessageHelpers.showLongMessage(getContext(), R.string.msg_restart_app);
        }
    };

    private MainUISettingsPresenter(Context context) {
        super(context);
        mMainUIData = MainUIData.instance(context);
        mGeneralData = GeneralData.instance(context);
        mPlayerData = PlayerData.instance(context);
        mDeArrowData = DeArrowData.instance(context);
    }

    public static MainUISettingsPresenter instance(Context context) {
        return new MainUISettingsPresenter(context);
    }

    public void show() {
        AppDialogPresenter settingsPresenter = AppDialogPresenter.instance(getContext());

        if (!DeviceKind.isTouch(getContext())) {
            appendHomeLayout(settingsPresenter);
        }
        if (Build.VERSION.SDK_INT > 19 && !DeviceKind.isTouch(getContext())) {
            appendVideoGridScale(settingsPresenter);
        }
        appendMiscCategory(settingsPresenter);

        settingsPresenter.showDialog(getContext().getString(R.string.dialog_main_ui), mOnFinish);
    }

    private void appendHomeLayout(AppDialogPresenter settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        for (int[] pair : new int[][] {
                {R.string.home_layout_cinema, MainUIData.HOME_LAYOUT_CINEMA},
                {R.string.home_layout_large, MainUIData.HOME_LAYOUT_LARGE}}) {
            options.add(UiOptionItem.from(getContext().getString(pair[0]),
                    optionItem -> mMainUIData.setHomeLayout(pair[1]),
                    mMainUIData.getHomeLayout() == pair[1]));
        }

        settingsPresenter.appendRadioCategory(getContext().getString(R.string.home_layout), options);
    }

    private void appendVideoGridScale(AppDialogPresenter settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        for (float scale : new float[] {0.8f, 1.0f, 1.25f, 1.5f}) {
            options.add(UiOptionItem.from(AppDialogUtil.formatNumber(getContext(), scale) + "x",
                    optionItem -> mMainUIData.setVideoGridScale(scale),
                    MainUIData.gridColumns(scale) == mMainUIData.getVideoGridColumns()));
        }

        settingsPresenter.appendRadioCategory(getContext().getString(R.string.video_grid_scale), options);
    }

    private void appendMiscCategory(AppDialogPresenter settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();
        
        options.add(UiOptionItem.from(getContext().getString(R.string.card_unlocalized_titles),
                option -> {
                    mMainUIData.setUnlocalizedTitlesEnabled(option.isSelected());
                    mDeArrowData.setReplaceTitlesEnabled(false);
                },
                mMainUIData.isUnlocalizedTitlesEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.time_format_24) + " " + getContext().getString(R.string.time_format),
                option -> mGeneralData.set24HourLocaleEnabled(option.isSelected()),
                mGeneralData.is24HourLocaleEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.app_corner_clock),
                option -> mGeneralData.setGlobalClockEnabled(option.isSelected()),
                mGeneralData.isGlobalClockEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.player_corner_clock),
                option -> mPlayerData.setGlobalClockEnabled(option.isSelected()),
                mPlayerData.isGlobalClockEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.player_corner_ending_time),
                option -> mPlayerData.setGlobalEndingTimeEnabled(option.isSelected()),
                mPlayerData.isGlobalEndingTimeEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.fullscreen_mode),
                option -> {
                    mGeneralData.setFullscreenModeEnabled(option.isSelected());
                    mRestartApp = true;
                },
                mGeneralData.isFullscreenModeEnabled()));

        settingsPresenter.appendCheckedCategory(getContext().getString(R.string.player_other), options);
    }
}
