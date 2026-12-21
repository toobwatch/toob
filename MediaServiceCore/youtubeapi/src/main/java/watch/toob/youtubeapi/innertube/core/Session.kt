package watch.toob.youtubeapi.innertube.core

import watch.toob.googlecommon.common.converters.gson.WithGson
import watch.toob.googlecommon.common.converters.jsonpath.WithJsonPathSkip
import watch.toob.googlecommon.common.helpers.RetrofitHelper
import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.innertube.utils.ApiHelpers
import watch.toob.youtubeapi.innertube.utils.URLS
import watch.toob.youtubeapi.innertube.models.InnertubeConfigResult
import watch.toob.youtubeapi.innertube.models.InnertubeContext
import watch.toob.youtubeapi.innertube.models.SessionArgs
import watch.toob.youtubeapi.innertube.models.SessionData
import watch.toob.youtubeapi.innertube.models.SessionDataResult
import watch.toob.youtubeapi.innertube.utils.CLIENTS
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.Headers
import retrofit2.http.POST

@WithJsonPathSkip
private interface SessionApi {
    @GET("${URLS.YT_BASE}/sw.js_data")
    fun getSessionData(@HeaderMap headers: Map<String, String>): Call<SessionDataResult?>
}

@WithGson
private interface InnertubeConfigApi {
    @Headers(
        "Content-Type: application/json"
    )
    @POST("${URLS.API.PRODUCTION_1}v1/config")
    fun retrieveInnertubeConfig(@HeaderMap headers: Map<String, String>, @Body jsonConfig: String): Call<InnertubeConfigResult?>
}

internal class Session private constructor(
    val context: InnertubeContext,
    val apiKey: String,
    val apiVersion: String,
    val appClient: AppClient,
    val accountIndex: Int,
    val configData: String?,
    val userAgent: String,
    val player: Player,
    val cookie: String? = null,
    val poToken: String? = null
) {
    companion object {
        private var cached: Pair<String?, Session>? = null

        fun create(options: SessionOptions? = null): Session? {
            cached?.let {
                if (it.first == options?.playerId)
                    return it.second
            }

            val (apiKey, apiVersion, appClient, configData, context, userAgent, accountIndex) = getSessionData(options) ?: return null

            val session =
                Session(context, apiKey, apiVersion, appClient, accountIndex, configData, userAgent, Player.create(options?.poToken, options?.playerId))

            cached = Pair(options?.playerId, session)

            return session
        }

        fun getSessionData(options: SessionOptions? = null): SessionData? {

            val args = SessionArgs()

            val sessionData = getSessionDataResult(args) ?: return null

            val context = buildContext(sessionData, args) ?: return null

            val innertubeConfig = retrieveInnertubeConfig(sessionData, context) ?: return null
            val coldConfigData = innertubeConfig.responseContext?.globalConfigGroup?.rawColdConfigGroup?.configData
            val coldHashData = innertubeConfig.responseContext?.globalConfigGroup?.coldHashData
            val hotHashData = innertubeConfig.responseContext?.globalConfigGroup?.hotHashData
            val configData = innertubeConfig.configData

            return SessionData(
                sessionData.apiKey ?: return null,
                CLIENTS.WEB.API_VERSION,
                AppClient.WEB,
                configData ?: return null,
                context.apply {
                    client.configInfo?.coldConfigData = coldConfigData ?: return null
                    client.configInfo?.coldHashData = coldHashData ?: return null
                    client.configInfo?.hotHashData = hotHashData ?: return null
                }
            )
        }

        fun getSessionDataResult(args: SessionArgs): SessionDataResult? {
            val sessionApi = RetrofitHelper.create(SessionApi::class.java)
            val sessionDataResult = sessionApi.getSessionData(ApiHelpers.createSessionDataHeaders(args))
            return RetrofitHelper.get(sessionDataResult, false)
        }

        fun retrieveInnertubeConfig(sessionData: SessionDataResult, context: InnertubeContext): InnertubeConfigResult? {
            val innertubeConfigApi = RetrofitHelper.create(InnertubeConfigApi::class.java)

            val innertubeConfigResult =
                innertubeConfigApi.retrieveInnertubeConfig(
                    ApiHelpers.createInnertubeConfigHeaders(sessionData),
                    ApiHelpers.createInnertubeJsonConfig(context)
                )
            return RetrofitHelper.get(innertubeConfigResult, false)
        }

        fun invalidate() {
            cached = null
        }

        private fun buildContext(sessionData: SessionDataResult, options: SessionArgs): InnertubeContext? {
            val deviceInfo = sessionData.deviceInfo ?: return null
            return InnertubeContext(options, deviceInfo)
        }
    }
}

internal data class SessionOptions(
    val lang: String?,
    val location: String?,
    val userAgent: String?,
    val poToken: String?,
    val playerId: String?,
    val retrieveInnertubeConfig: Boolean = true,
    val accountIndex: Int = 0
)