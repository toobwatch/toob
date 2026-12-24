package watch.toob.common.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import watch.toob.sharedutils.helpers.MessageHelpers;

public class QrDialog {
    private static final int QUIET_ZONE = 4;
    private static final int SIZE_DP = 260;
    private static final int WIDTH_DP = 340;
    private static final int CARD_PADDING_DP = 30;

    public static void show(Context context, String title, String text) {
        show(context, title, text, null);
    }

    public static void show(Context context, String title, String text, String note) {
        boolean[][] matrix = QrEncoder.encode(text);

        if (matrix == null) {
            MessageHelpers.showLongMessage(context, text);
            return;
        }

        int widthDp = SimpleEditDialog.fitWidth(context, WIDTH_DP);
        CardDialog card = new CardDialog(context, title, widthDp, Gravity.CENTER);
        ImageView image = new ImageView(context);
        image.setImageBitmap(toBitmap(matrix, card.dp(Math.min(SIZE_DP, widthDp - CARD_PADDING_DP * 2))));
        FrameLayout frame = new FrameLayout(context);
        frame.addView(image, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        card.addContent(frame, 18);
        if (note != null) {
            card.addNote(note);
        }
        TextView button = card.addButton(context.getString(android.R.string.ok), v -> card.getDialog().dismiss());

        try {
            card.getDialog().show();
            button.requestFocus();
        } catch (RuntimeException e) {
            MessageHelpers.showLongMessage(context, text);
        }
    }

    private static Bitmap toBitmap(boolean[][] matrix, int targetSize) {
        int modules = matrix.length + QUIET_ZONE * 2;
        int scale = Math.max(1, targetSize / modules);
        int size = modules * scale;
        int[] pixels = new int[size * size];

        for (int y = 0; y < size; y++) {
            int row = y / scale - QUIET_ZONE;
            for (int x = 0; x < size; x++) {
                int col = x / scale - QUIET_ZONE;
                boolean dark = row >= 0 && col >= 0 && row < matrix.length && col < matrix.length && matrix[row][col];
                pixels[y * size + x] = dark ? Color.BLACK : Color.WHITE;
            }
        }

        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
    }
}
