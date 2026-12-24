package watch.toob.common.utils;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

public class CardDialog {
    private static final int CARD_COLOR = 0xFF141416;
    private static final int BORDER_COLOR = 0x24FFFFFF;
    private static final int BUTTON_COLOR = 0x1FFFFFFF;
    private static final int FIELD_COLOR = 0x14FFFFFF;
    private final Context mContext;
    private final Dialog mDialog;
    private final LinearLayout mCard;
    private final LinearLayout mButtons;

    public CardDialog(Context context, String title, int widthDp, int gravity) {
        mContext = context;
        mDialog = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar);
        mDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        mCard = new LinearLayout(context);
        mCard.setOrientation(LinearLayout.VERTICAL);
        mCard.setPadding(dp(30), dp(26), dp(30), dp(26));
        mCard.setBackground(rounded(CARD_COLOR, 16, BORDER_COLOR));

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, dp(23));
        titleView.setTypeface(font(context), Typeface.BOLD);
        mCard.addView(titleView);

        mButtons = new LinearLayout(context);
        mButtons.setOrientation(LinearLayout.HORIZONTAL);

        mDialog.setContentView(mCard, new ViewGroup.LayoutParams(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT));

        Window window = mDialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(gravity);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.72f);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
            if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.TOP) {
                WindowManager.LayoutParams params = window.getAttributes();
                params.y = dp(48);
                window.setAttributes(params);
            }
        }
    }

    public Dialog getDialog() {
        return mDialog;
    }

    public void addContent(View view, int topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(topDp);
        mCard.addView(view, params);
    }

    public void addNote(CharSequence text) {
        TextView note = new TextView(mContext);
        note.setText(text);
        note.setTextColor(0x99FFFFFF);
        note.setTextSize(TypedValue.COMPLEX_UNIT_PX, dp(14));
        note.setTypeface(font(mContext));
        addContent(note, 8);
    }

    public TextView addButton(CharSequence label, View.OnClickListener listener) {
        if (mButtons.getParent() == null) {
            addContent(mButtons, 20);
        }

        TextView button = new TextView(mContext);
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_PX, dp(14));
        button.setTypeface(font(mContext), Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true);
        button.setClickable(true);
        button.setMinWidth(dp(120));
        button.setPadding(dp(20), dp(11), dp(20), dp(11));
        button.setTextColor(new ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}}, new int[]{Color.BLACK, 0xCCFFFFFF}));
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, rounded(Color.WHITE, 9, 0));
        background.addState(new int[]{}, rounded(BUTTON_COLOR, 9, 0));
        button.setBackground(background);
        button.setOnClickListener(listener);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (mButtons.getChildCount() > 0) {
            params.setMarginStart(dp(10));
        }
        mButtons.addView(button, params);
        return button;
    }

    public void styleField(TextView field) {
        field.setTextColor(Color.WHITE);
        field.setHintTextColor(0x73FFFFFF);
        field.setTextSize(TypedValue.COMPLEX_UNIT_PX, dp(18));
        field.setTypeface(font(mContext));
        field.setPadding(dp(16), dp(12), dp(16), dp(12));
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, rounded(FIELD_COLOR, 9, Color.WHITE));
        background.addState(new int[]{}, rounded(FIELD_COLOR, 9, BORDER_COLOR));
        field.setBackground(background);
    }

    public int dp(float value) {
        return Math.round(value * mContext.getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color, int radiusDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) {
            drawable.setStroke(Math.max(1, dp(1)), strokeColor);
        }
        return drawable;
    }

    @SuppressLint("DiscouragedApi")
    private static Typeface font(Context context) {
        int id = context.getResources().getIdentifier("inter_variable", "font", context.getPackageName());
        try {
            Typeface typeface = id != 0 ? ResourcesCompat.getFont(context, id) : null;
            return typeface != null ? typeface : Typeface.SANS_SERIF;
        } catch (RuntimeException e) {
            return Typeface.SANS_SERIF;
        }
    }
}
