package watch.toob.youtubeapi.search.v2;

import watch.toob.googlecommon.common.helpers.RetrofitHelper;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.ResponseBody;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SearchCallRetryTest {
    private static class SingleShotCall<T> implements Call<T> {
        private final List<Response<T>> mResponses;
        private final Request mRequest;
        private boolean mExecuted;
        private int mExecuteCount;

        SingleShotCall(List<Response<T>> responses) {
            mResponses = responses;
            mRequest = new Request.Builder().url("https://www.youtube.com/youtubei/v1/search").build();
        }

        @Override
        public Response<T> execute() {
            if (mExecuted) {
                throw new IllegalStateException("Already executed.");
            }
            mExecuted = true;
            mExecuteCount++;
            return mResponses.remove(0);
        }

        @Override
        public Call<T> clone() {
            return new SingleShotCall<>(mResponses);
        }

        @Override
        public boolean isExecuted() {
            return mExecuted;
        }

        @Override
        public Request request() {
            return mRequest;
        }

        @Override
        public void cancel() {
        }

        @Override
        public boolean isCanceled() {
            return false;
        }

        @Override
        public void enqueue(Callback<T> callback) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Timeout timeout() {
            return Timeout.NONE;
        }

        int getExecuteCount() {
            return mExecuteCount;
        }
    }

    private static Response<String> errorResponse() {
        return Response.error(403, ResponseBody.create(MediaType.parse("application/json"), "{}"));
    }

    @SafeVarargs
    private static List<Response<String>> responses(Response<String>... items) {
        return new ArrayList<>(Arrays.asList(items));
    }

    @Test
    public void retryOnAClonedCallReachesTheSecondRequest() {
        SingleShotCall<String> call = new SingleShotCall<>(responses(errorResponse(), Response.success("results")));

        String first = RetrofitHelper.get(call);
        String result = first != null ? first : RetrofitHelper.get(call.clone());

        assertEquals("results", result);
    }

    @Test(expected = IllegalStateException.class)
    public void retryOnTheSameCallThrowsInsteadOfFallingBack() {
        SingleShotCall<String> call = new SingleShotCall<>(responses(errorResponse(), Response.success("results")));

        String first = RetrofitHelper.get(call);
        assertNull(first);
        RetrofitHelper.get(call);
    }

    @Test
    public void nonSuccessResponseYieldsNullBodySoTheFallbackIsTriggered() {
        SingleShotCall<String> call = new SingleShotCall<>(responses(errorResponse()));

        assertNull(RetrofitHelper.get(call));
        assertEquals(1, call.getExecuteCount());
    }

    @Test
    public void aSpentCallIsMarkedExecutedEvenAfterAFailedResponse() {
        SingleShotCall<String> call = new SingleShotCall<>(responses(errorResponse()));

        RetrofitHelper.get(call);

        assertTrue(call.isExecuted());
    }
}
