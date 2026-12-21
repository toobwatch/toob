package watch.toob.tv.ui.webbrowser;

import android.os.Bundle;

import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.tv.R;
import watch.toob.tv.ui.common.LeanbackActivity;

public class WebBrowserActivity extends LeanbackActivity {
    private static final String TAG = WebBrowserActivity.class.getSimpleName();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            setContentView(R.layout.fragment_webbrowser);
        } catch (Exception e) {
            e.printStackTrace();
            MessageHelpers.showMessage(this, e.getMessage());
            finish();
        }
    }
}
