package watch.toob.common.app.presenters.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build.VERSION;

import watch.toob.mediaserviceinterfaces.data.MediaGroup;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.sharedutils.helpers.PermissionHelpers;
import watch.toob.common.R;
import watch.toob.common.app.models.playback.ui.OptionItem;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.app.presenters.service.SidebarService;
import watch.toob.common.app.views.TransferView;
import watch.toob.common.app.views.ViewManager;
import watch.toob.common.misc.BackupAndRestoreManager;
import watch.toob.common.misc.DeviceKind;
import watch.toob.common.misc.LocalDriveBackupWorker;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.transfer.TransferGate;
import watch.toob.common.utils.AppDialogUtil;

import java.util.ArrayList;
import java.util.List;

public class BackupSettingsPresenter extends BasePresenter<Void> {
    private static final String TAG = BackupSettingsPresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static BackupSettingsPresenter sInstance;
    private final GeneralData mGeneralData;
    private final SidebarService mSidebarService;

    private BackupSettingsPresenter(Context context) {
        super(context);
        mGeneralData = GeneralData.instance(context);
        mSidebarService = SidebarService.instance(context);
    }

    public static BackupSettingsPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new BackupSettingsPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public static void unhold() {
        sInstance = null;
    }

    public static boolean hasInstance() {
        return sInstance != null;
    }

    public void show() {
        createAndShowDialog();
    }

    public void showLocalRestoreDialogApi30() {
        BackupAndRestoreManager backupManager = new BackupAndRestoreManager(getContext(), true);

        backupManager.getBackupNames(names -> showLocalRestoreDialog(backupManager, names));
    }

    private void createAndShowDialog() {
        AppDialogPresenter settingsPresenter = AppDialogPresenter.instance(getContext());

        appendLocalBackupCategory(settingsPresenter);
        settingsPresenter.showDialog(getContext().getString(R.string.app_backup_restore), BackupSettingsPresenter::unhold);
    }

    private void appendLocalAutoBackupOption(List<OptionItem> options) {
        options.add(
                UiOptionItem.from(
                        getContext().getString(R.string.auto_backup_category), option -> {
                            AppDialogPresenter settingsPresenter2 = AppDialogPresenter.instance(getContext());
                            List<OptionItem> options2 = new ArrayList<>();

                            for (int[] pair : new int[][] {
                                    {R.string.dialog_account_none, -1},
                                    {R.string.once_a_day, 1},
                                    {R.string.once_a_week, 7},
                                    {R.string.once_a_month, 30},
                            }) {
                                options2.add(UiOptionItem.from(getContext().getString(pair[0]),
                                        optionItem -> {
                                            mGeneralData.setLocalDriveBackupFreqDays(pair[1]);
                                            if (pair[1] > 0) {
                                                LocalDriveBackupWorker.forceSchedule(getContext());
                                            } else {
                                                LocalDriveBackupWorker.cancel(getContext());
                                            }
                                        },
                                        mGeneralData.getLocalDriveBackupFreqDays() == pair[1]
                                ));
                            }

                            settingsPresenter2.appendRadioCategory(getContext().getString(R.string.auto_backup_category), options2);
                            settingsPresenter2.showDialog();
                        })
        );
    }

    private void appendLocalBackupCategory(AppDialogPresenter settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        appendTransferOption(options);
        appendLocalBackupRestoreOptions(options);
        appendLocalAutoBackupOption(options);

        settingsPresenter.appendStringsCategory(getContext().getString(R.string.app_backup_restore), options);
    }

    private void appendTransferOption(List<OptionItem> options) {
        options.add(UiOptionItem.from(
                getContext().getString(R.string.toob_transfer_entry),
                getContext().getString(R.string.toob_transfer_entry_text),
                option -> {
                    TransferGate.allow();
                    ViewManager.instance(getContext()).startView(TransferView.class);
                }));
    }

    private void appendLocalBackupRestoreOptions(List<OptionItem> options) {
        BackupAndRestoreManager backupManager = new BackupAndRestoreManager(getContext());

        String backupPath = backupManager.getBackupRootPath();
        String restorePath = backupManager.getRestoreRootPath();
        boolean hasFullStorageAccess = Helpers.equals(backupPath, restorePath);
        boolean isTouch = DeviceKind.isTouch(getContext());

        OptionItem[] backupOption = new OptionItem[1];
        backupOption[0] = UiOptionItem.from(
                isTouch ? getContext().getString(R.string.toob_backup_to_file) : getPathTitle(R.string.app_backup, backupPath),
                isTouch ? getPathNote(R.string.toob_backup_to_file_text, backupPath) : hasFullStorageAccess ? null : getContext().getString(R.string.app_backup_desc),
                option -> {
                    AppDialogUtil.showConfirmationDialog(getContext(), getContext().getString(R.string.app_backup), () -> {
                        mSidebarService.enableSection(MediaGroup.TYPE_SETTINGS, true);
                        backupManager.checkPermAndBackup(success -> {
                            if (success) {
                                if (!isTouch) ((UiOptionItem) backupOption[0]).setTitle(getPathTitle(R.string.app_backup, backupManager.getBackupRootPath()));
                                AppDialogPresenter.instance(getContext()).refresh();
                                MessageHelpers.showMessage(getContext(), R.string.msg_done);
                            } else {
                                MessageHelpers.showLongMessage(getContext(), R.string.backup_failed);
                            }
                        });
                    });
                });
        options.add(backupOption[0]);

        options.add(UiOptionItem.from(
                isTouch ? getContext().getString(R.string.toob_backup_from_file) : getPathTitle(R.string.app_restore, restorePath),
                isTouch ? getPathNote(R.string.toob_backup_from_file_text, restorePath) : hasFullStorageAccess ? null : getContext().getString(R.string.app_restore_desc),
                option -> {
                    backupManager.getBackupNames(names -> showLocalRestoreDialog(backupManager, names));
                }));
    }

    private String getPathTitle(int titleResId, String path) {
        String title = getContext().getString(titleResId);
        return path == null ? title : String.format("%s:\n%s", title, path);
    }

    private String getPathNote(int textResId, String path) {
        String text = getContext().getString(textResId);
        return path == null ? text : text + "\n" + path;
    }

    private void showLocalRestoreDialog(BackupAndRestoreManager backupManager, List<String> backups) {
        if (backups != null && !backups.isEmpty()) {
            showLocalRestoreSelectorDialog(backups, backupManager);
        } else {
            MessageHelpers.showLongMessage(getContext(), R.string.nothing_found);
            if (VERSION.SDK_INT >= 30 && !PermissionHelpers.hasStoragePermissions(getContext())) {
                PermissionHelpers.verifyStoragePermissions(getContext());
            }
        }
    }

    private void showLocalRestoreSelectorDialog(List<String> backups, BackupAndRestoreManager backupManager) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
        List<OptionItem> options = new ArrayList<>();

        for (String name : backups) {
            options.add(UiOptionItem.from(name, optionItem -> {
                AppDialogUtil.showConfirmationDialog(getContext(), getContext().getString(R.string.app_restore), () -> {
                    backupManager.checkPermAndRestore(name);
                });
            }));
        }

        dialog.appendStringsCategory(getContext().getString(R.string.app_restore), options);
        dialog.showDialog();
    }
}
