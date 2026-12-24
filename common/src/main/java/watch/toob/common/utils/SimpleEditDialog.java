package watch.toob.common.utils;

import android.content.Context;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import watch.toob.common.R;
import watch.toob.common.misc.DeviceKind;
import watch.toob.sharedutils.helpers.KeyHelpers;
import watch.toob.sharedutils.helpers.MessageHelpers;

public class SimpleEditDialog {
    private static final int WIDTH_DP = 430;
    private static final int SCREEN_MARGIN_DP = 16;

    public interface OnChange {
        boolean onChange(String newValue);
    }

    public static void show(Context context, String dialogTitle, String defaultValue, OnChange onChange) {
        show(context, dialogTitle, dialogTitle, defaultValue, onChange, null);
    }

    public static void show(Context context, String dialogTitle, String dialogHint, String defaultValue, OnChange onChange) {
        show(context, dialogTitle, dialogHint, defaultValue, onChange, null);
    }

    public static void show(Context context, String dialogTitle, String dialogHint, String defaultValue, OnChange onChange, Runnable onDismiss) {
        show(context, dialogTitle, dialogHint, defaultValue, onChange, onDismiss, false);
    }

    public static void showPassword(Context context, String dialogTitle, String defaultValue, OnChange onChange) {
        showPassword(context, dialogTitle, defaultValue, onChange, null);
    }

    public static void showPassword(Context context, String dialogTitle, String defaultValue, OnChange onChange, Runnable onDismiss) {
        show(context, dialogTitle, null, defaultValue, onChange, onDismiss, true);
    }

    static int fitWidth(Context context, int widthDp) {
        if (!DeviceKind.isTouch(context)) {
            return widthDp;
        }

        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int screenDp = (int) (metrics.widthPixels / metrics.density);
        return Math.min(widthDp, screenDp - SCREEN_MARGIN_DP * 2);
    }

    private static void show(Context context, String dialogTitle, String dialogHint, String defaultValue, OnChange onChange, Runnable onDismiss, boolean isPassword) {
        CardDialog card = new CardDialog(context, dialogTitle, fitWidth(context, WIDTH_DP), Gravity.CENTER_HORIZONTAL | Gravity.TOP);

        EditText field = new EditText(context);
        field.setSingleLine(true);
        field.setInputType(isPassword ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        card.styleField(field);
        KeyHelpers.fixShowKeyboard(field);
        field.setText(defaultValue);

        boolean isNote = dialogHint != null && !dialogHint.equals(dialogTitle);

        if (isNote) {
            card.addNote(dialogHint);
        } else {
            field.setHint(dialogHint);
        }

        if (defaultValue != null) {
            field.setSelection(field.getText().length());
        }

        Runnable submit = () -> {
            String newValue = field.getText().toString();

            if (newValue.isEmpty()) {
                field.setHint(R.string.enter_value);
                return;
            }

            if (onChange.onChange(newValue)) {
                card.getDialog().dismiss();
            } else if (isPassword) {
                field.setText("");
                field.setHint(R.string.wrong_password);
                field.requestFocus();
            }
        };

        field.setOnEditorActionListener((v, actionId, event) -> {
            if (event != null && event.getAction() != KeyEvent.ACTION_DOWN) {
                return true;
            }
            submit.run();
            return true;
        });

        card.addContent(field, 16);
        card.addButton(context.getString(android.R.string.ok), v -> submit.run());
        card.addButton(context.getString(android.R.string.cancel), v -> card.getDialog().dismiss());

        if (onDismiss != null) {
            card.getDialog().setOnDismissListener(dialog -> onDismiss.run());
        }

        try {
            card.getDialog().show();
            field.requestFocus();
        } catch (RuntimeException e) {
            MessageHelpers.showMessage(context, e.getMessage());
        }
    }
}
