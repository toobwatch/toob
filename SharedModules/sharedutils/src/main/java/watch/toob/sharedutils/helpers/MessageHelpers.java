package watch.toob.sharedutils.helpers;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import watch.toob.sharedutils.R;

public class MessageHelpers {
    private static final int MAX_LEN = 300;
    private static final int CLEANUP_TIMEOUT_MS = 5_000;
    private static @Nullable Toast sLastToast;
    private static final Runnable sCleanupContext = MessageHelpers::cancelToasts;
    private static final Handler sHandler = new Handler(Looper.getMainLooper());
    private static float sTextSize;
    private static volatile @Nullable Presenter sPresenter;

    public interface Presenter {
        boolean show(String message, boolean isLong);
    }

    public static void setPresenter(@Nullable Presenter presenter) {
        sPresenter = presenter;
    }

    public static void showMessage(final Context ctx, final String TAG, final Throwable ex) {
        showMessage(ctx, TAG + ": %s", Helpers.toString(ex));
    }

    public static void showMessage(final Context ctx, final String template, Object... params) {
        showMessage(ctx, String.format(template, params));
    }

    public static void showMessage(final Context ctx, final String msg) {
        showMessage(ctx, msg, false);
    }

    public static void showMessage(final Context ctx, final String msg, final boolean isLong) {
        if (ctx == null || msg == null || msg.isEmpty()) {
            return;
        }

        Presenter presenter = sPresenter;

        if (presenter == null || !presenter.show(Helpers.ellipsize(msg, MAX_LEN), isLong)) {
            showToast(ctx, msg, isLong);
        }
    }

    public static void showToast(final Context ctx, final String msg, final boolean isLong) {
        if (ctx == null || msg == null || msg.isEmpty()) {
            return;
        }

        final Context context = ctx.getApplicationContext();

        Runnable toast = () -> {
            try {
                String finalMsg = Helpers.ellipsize(msg, MAX_LEN);
                Toast currentToast = Toast.makeText(context, finalMsg, isLong ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
                fixTextSize(currentToast, context);
                addAndCancelPrev(currentToast);
                currentToast.show();

                setupCleanup();
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        };

        if (Looper.myLooper() == Looper.getMainLooper()) {
            toast.run();
        } else {
            new Handler(Looper.getMainLooper()).post(toast);
        }
    }

    public static void showMessage(Context ctx, int resId) {
        if (ctx != null) {
            showMessage(ctx, ctx.getResources().getString(resId));
        }
    }

    public static void showMessage(Context ctx, int resId, Object... formatArgs) {
        if (ctx != null) {
            showMessage(ctx, ctx.getResources().getString(resId, formatArgs));
        }
    }

    public static void showLongMessage(Context ctx, int resId) {
        if (ctx != null) {
            showLongMessage(ctx, ctx.getResources().getString(resId));
        }
    }

    public static void showLongMessage(Context ctx, String msg) {
        if (ctx != null) {
            showMessage(ctx, msg, true);
        }
    }

    public static void showLongMessage(Context ctx, String template, Object... params) {
        if (ctx != null) {
            showMessage(ctx, String.format(template, params), true);
        }
    }

    public static void showLongMessageEndPause(Context context, int resId) {
        showLongMessage(context, resId);

        try {
            Thread.sleep(5_000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    public static void cancelToasts() {
        if (sLastToast != null) {
            sLastToast.cancel();
            sLastToast = null;
        }
    }

    private static void fixTextSize(Toast toast, Context context) {
        if (sTextSize == 0) {
            sTextSize = context.getResources().getDimension(R.dimen.dialog_text_size);
        }

        TextView messageTextView = extractMessageView(toast);

        if (messageTextView != null) {
            messageTextView.setTextSize(TypedValue.COMPLEX_UNIT_PX, sTextSize);
        }
    }

    private static void addAndCancelPrev(Toast newToast) {
        cancelToasts();

        sLastToast = newToast;
    }

    private static @Nullable TextView extractMessageView(Toast toast) {
        ViewGroup group = (ViewGroup) toast.getView();

        if (group == null) {
            return null;
        }

        return (TextView) group.getChildAt(0);
    }

    private static void setupCleanup() {
        sHandler.removeCallbacks(sCleanupContext);
        sHandler.postDelayed(sCleanupContext, CLEANUP_TIMEOUT_MS);
    }
}
