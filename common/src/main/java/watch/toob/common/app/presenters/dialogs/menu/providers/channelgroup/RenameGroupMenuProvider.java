package watch.toob.common.app.presenters.dialogs.menu.providers.channelgroup;

import android.content.Context;

import androidx.annotation.NonNull;

import watch.toob.mediaserviceinterfaces.data.ItemGroup;
import watch.toob.common.R;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.BrowsePresenter;
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback;
import watch.toob.common.app.presenters.dialogs.menu.providers.ContextMenuProvider;
import watch.toob.common.utils.SimpleEditDialog;

public class RenameGroupMenuProvider extends ContextMenuProvider {
    private final ChannelGroupServiceWrapper mService;

    public RenameGroupMenuProvider(@NonNull Context context, int idx) {
        super(context, idx);
        mService = ChannelGroupServiceWrapper.instance(context);
    }

    @Override
    public int getTitleResId() {
        return R.string.rename_group;
    }

    @Override
    public void onClicked(Video item, VideoMenuCallback callback) {
        AppDialogPresenter.instance(getContext()).closeDialog();
        SimpleEditDialog.show(
                getContext(),
                getContext().getString(R.string.rename_group),
                item.title,
                newValue -> {
                    item.title = newValue;
                    BrowsePresenter.instance(getContext()).renameSection(item);

                    ItemGroup channelGroup = mService.findChannelGroupById(item.channelGroupId);

                    if (channelGroup != null) {
                        mService.renameChannelGroup(channelGroup, newValue);
                    }

                    return true;
                });
    }

    @Override
    public boolean isEnabled(Video item) {
        return item != null && item.channelGroupId != null;
    }

    @Override
    public int getMenuType() {
        return MENU_TYPE_SECTION;
    }
}
