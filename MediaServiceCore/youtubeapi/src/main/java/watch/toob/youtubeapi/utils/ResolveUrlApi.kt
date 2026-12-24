package watch.toob.youtubeapi.utils

import watch.toob.googlecommon.common.converters.gson.WithGson
import watch.toob.googlecommon.common.helpers.DefaultHeaders
import watch.toob.youtubeapi.common.models.gen.NavigationEndpointItem
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

@WithGson
internal interface ResolveUrlApi {
    @Headers(
        "Content-Type: application/json",
        "User-Agent: " + DefaultHeaders.USER_AGENT_WEB,
        "Referer: https://www.youtube.com/"
    )
    @POST("https://www.youtube.com/youtubei/v1/navigation/resolve_url")
    fun resolveUrl(@Body query: String?): Call<ResolveUrlResult?>
}

internal data class ResolveUrlResult(
    val endpoint: NavigationEndpointItem?
)
