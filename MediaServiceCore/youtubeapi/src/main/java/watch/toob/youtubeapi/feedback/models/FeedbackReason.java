package watch.toob.youtubeapi.feedback.models;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.googlecommon.common.models.V2.TextItem;

public class FeedbackReason {
    @JsonPath("$.dismissalReasonTextRenderer.text")
    private TextItem mTitle;

    @JsonPath("$.dismissalReasonTextRenderer.feedback.feedbackEndpoint.feedbackToken")
    private String mToken;

    public String getTitle() {
        return mTitle != null ? mTitle.toString() : null;
    }

    public String getToken() {
        return mToken;
    }
}
