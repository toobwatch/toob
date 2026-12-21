package watch.toob.common.app.presenters.dialogs.menu.providers;

import android.content.Context;

import watch.toob.common.app.presenters.dialogs.menu.providers.channelgroup.RemoveGroupMenuProvider;
import watch.toob.common.app.presenters.dialogs.menu.providers.channelgroup.RenameGroupMenuProvider;
import watch.toob.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupMenuProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ContextMenuManager {
    private final ArrayList<ContextMenuProvider> mProviders;

    public ContextMenuManager(Context context) {
        mProviders = new ArrayList<>();
        mProviders.add(new ChannelGroupMenuProvider(context, 0));
        mProviders.add(new RemoveGroupMenuProvider(context, 1));
        mProviders.add(new RenameGroupMenuProvider(context, 2));
    }

    public List<ContextMenuProvider> getProviders() {
        return Collections.unmodifiableList(mProviders);
    }
}
