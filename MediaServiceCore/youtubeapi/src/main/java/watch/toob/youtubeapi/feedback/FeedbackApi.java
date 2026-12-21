package watch.toob.youtubeapi.feedback;

import watch.toob.googlecommon.common.converters.jsonpath.WithJsonPath;
import watch.toob.youtubeapi.feedback.models.FeedbackResponse;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Headers;
import retrofit2.http.POST;

@WithJsonPath
public interface FeedbackApi {
    @Headers("Content-Type: application/json")
    @POST("https://www.youtube.com/youtubei/v1/feedback")
    Call<FeedbackResponse> setNotInterested(@Body String feedbackQuery);
}
