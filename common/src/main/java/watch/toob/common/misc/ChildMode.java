package watch.toob.common.misc;

import android.content.Context;

import watch.toob.common.R;
import watch.toob.common.app.views.ChannelView;
import watch.toob.common.app.views.SearchView;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.prefs.MainUIData;
import watch.toob.sharedutils.helpers.MessageHelpers;

public final class ChildMode {
    public static final long MENU_ITEMS = MainUIData.MENU_ITEM_SHOW_QUEUE | MainUIData.MENU_ITEM_ADD_TO_QUEUE | MainUIData.MENU_ITEM_PLAY_NEXT |
            MainUIData.MENU_ITEM_SELECT_ACCOUNT | MainUIData.MENU_ITEM_STREAM_REMINDER | MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST;

    private ChildMode() {
    }

    public static boolean isMenuItemBlocked(Context context, long menuItem) {
        return isEnabled(context) && ((MENU_ITEMS | MainUIData.MENU_ITEM_OPEN_PLAYLIST) & menuItem) != menuItem;
    }

    public static boolean isEnabled(Context context) {
        return context != null && GeneralData.instance(context).isChildModeEnabled();
    }

    public static boolean isViewBlocked(Context context, Class<?> viewClass) {
        return (viewClass == ChannelView.class || viewClass == SearchView.class) && isEnabled(context);
    }

    public static boolean isButtonBlocked(Context context, int buttonId) {
        return (buttonId == R.id.action_channel || buttonId == R.id.action_search || buttonId == R.id.action_subscribe
                || buttonId == R.id.action_chat || buttonId == R.id.action_share || buttonId == R.id.action_content_block) && isEnabled(context);
    }

    public static boolean denyView(Context context, Class<?> viewClass) {
        return deny(context, isViewBlocked(context, viewClass));
    }

    public static boolean denyButton(Context context, int buttonId) {
        return deny(context, isButtonBlocked(context, buttonId));
    }

    public static boolean denyLink(Context context) {
        return deny(context, isEnabled(context));
    }

    private static boolean deny(Context context, boolean isBlocked) {
        if (isBlocked) {
            MessageHelpers.showMessage(context, R.string.toob_child_mode_blocked);
        }

        return isBlocked;
    }
}
