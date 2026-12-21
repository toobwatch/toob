package watch.toob.youtubeapi.innertube.utils

import watch.toob.youtubeapi.innertube.models.InnertubeContext
import watch.toob.youtubeapi.innertube.models.SessionArgs
import watch.toob.youtubeapi.innertube.models.SessionDataResult

internal object ApiHelpers {
    fun createSessionDataHeaders(options: SessionArgs): Map<String, String> {
        val lang = options.lang ?: "en-US"
        val visitorId = generateRandomString(11)

        return mapOf(
            "Accept-Language" to lang,
            "User-Agent" to options.userAgent,
            "Accept" to "*/*",
            "Referer" to "${URLS.YT_BASE}/sw.js",
            "Cookie" to "PREF=tz=${options.timeZone.replace('/', '.')};VISITOR_INFO1_LIVE=$visitorId;"
        )
    }

    fun createInnertubeConfigHeaders(sessionData: SessionDataResult): Map<String, String> {
        return buildMap {
            put("Accept-Language", "")
            put("Accept", "*/*")
            put("Referer", URLS.YT_BASE)
            put("X-Origin", URLS.YT_BASE)

            sessionData.ytcfg?.deviceInfo?.visitorData
                ?.let { put("X-Goog-Visitor-Id", it) }

            sessionData.ytcfg?.deviceInfo?.clientVersion
                ?.let { put("X-Youtube-Client-Version", it) }
        }
    }

    fun createInnertubeJsonConfig(innertubeContext: InnertubeContext): String {
        return toJsonString(mapOf("context" to innertubeContext))
    }
}