package watch.toob.youtubeapi.common.helpers

import watch.toob.sharedutils.helpers.Helpers
import watch.toob.youtubeapi.app.AppService
import watch.toob.googlecommon.common.locale.LocaleManager
import watch.toob.youtubeapi.innertube.ytcfg.YtCfgService

internal enum class PostDataType { Player, Browse }

private const val GEO_PARAMS: String = "CgIQBg%3D%3D"

internal class QueryBuilder(private val client: AppClient) {
    private val localeManager by lazy { LocaleManager.instance() }
    private val appService by lazy { AppService.instance() }
    private var type: PostDataType = PostDataType.Player
    private var acceptLanguage: String? = null
    private var acceptRegion: String? = null
    private var utcOffsetMinutes: Int? = null
    private var visitorData: String? = null
    private var cpn: String? = null
    private var browseId: String? = null
    private var continuationId: String? = null
    private var videoId: String? = null
    private var playlistId: String? = null
    private var playlistIndex: Int? = null
    private var clickTrackingParams: String? = null
    private var panelId: String? = null
    private var params: String? = null
    private var poToken: String? = null
    private var livingRoomPoTokenId: String? = null
    private var reloadPlaybackToken: String? = null
    private var signatureTimestamp: Int? = null
    private var isGeoFixEnabled: Boolean = false

    fun setType(type: PostDataType) = apply { this.type = type }
    fun setLanguage(lang: String?) = apply { acceptLanguage = lang }
    fun setCountry(country: String?) = apply { acceptRegion = country }
    fun setUtcOffsetMinutes(offset: Int?) = apply { utcOffsetMinutes = offset }
    fun setBrowseId(browseId: String?) = apply { this.browseId = browseId }
    fun setContinuationId(continuationId: String?) = apply { this.continuationId = continuationId }
    fun setVideoId(videoId: String?) = apply { this.videoId = videoId }
    fun setPlaylistId(playlistId: String?) = apply { this.playlistId = playlistId }
    fun setPlaylistIndex(playlistIndex: Int?) = apply { this.playlistIndex = playlistIndex }
    fun setPoToken(poToken: String?) = apply { this.poToken = poToken }
    fun setLivingRoomPoTokenId(poTokenId: String?) = apply { livingRoomPoTokenId = poTokenId }
    fun setReloadPlaybackToken(token: String?) = apply { reloadPlaybackToken = token }
    fun setClientPlaybackNonce(cpn: String?) = apply { this.cpn = cpn }
    fun setSignatureTimestamp(timestamp: Int?) = apply { signatureTimestamp = timestamp }
    fun setClickTrackingParams(params: String?) = apply { clickTrackingParams = params }
    fun setPanelId(panelId: String?) = apply { this.panelId = panelId }
    fun setParams(params: String?) = apply { this.params = params }
    fun setVisitorData(visitorData: String?) = apply { this.visitorData = visitorData }
    fun enableGeoFix(enableGeoFix: Boolean) = apply { isGeoFixEnabled = enableGeoFix }

    fun build(): String {
        if (browseId != null || continuationId != null || params != null)
            type = PostDataType.Browse

        if (acceptLanguage == null)
            acceptLanguage = localeManager.language

        if (acceptRegion == null)
            acceptRegion = localeManager.country

        if (utcOffsetMinutes == null)
            utcOffsetMinutes = localeManager.utcOffsetMinutes

        if (playerDataCheck() || browseDataCheck()) {
            if (visitorData == null)
                visitorData = appService.visitorData
        }

        if (playerDataCheck()) {
            if (cpn == null)
                cpn = appService.getClientPlaybackNonce(client)

            if (signatureTimestamp == null || signatureTimestamp == -1)
                signatureTimestamp = if (client == AppClient.WEB_DUMMY) 20522
                    else Helpers.parseInt(appService.getSignatureTimestamp(client))
        }

        val json = """
             {
                "context": {
                     ${createClientChunk()}
                     ${createClickTrackingChunk()}
                     ${createUserChunk()}
                     ${createWebEmbeddedChunk()}
                },
                ${createTimestampChunk()}
                ${createPotChunk()}
                ${createVideoDataChunk()}
                ${createBrowseDataChunk()}
             }
        """

        val result = buildString {
            json.lineSequence().forEach { append(it.trim()) }
        }

        return result.replace(",}", "}")
    }

    private fun createClientChunk(): String {
        val clientVars = """
            "clientName": "${client.clientName}",
            "clientVersion": "${client.clientVersion}",
            "clientScreen": "${client.clientScreen}",
            "userAgent": "${client.userAgent}",
        """
        val browserVars = if (client.browserName != null && client.browserVersion != null)
            """
                "browserName": "${client.browserName}",
                "browserVersion": "${client.browserVersion}",
            """
            else ""
        val postVars = client.postData ?: ""
        val tvAppInfo = if (type == PostDataType.Player)
                livingRoomPoTokenId?.let { """ "tvAppInfo": { "livingRoomPoTokenId": "$it" }, """ } ?: ""
            else ""
        val postBrowseVars = if (requireNotNull(type) == PostDataType.Browse)
                client.postDataBrowse ?: ""
            else ""
        val regionVars = """
            "acceptLanguage": "${requireNotNull(acceptLanguage)}",
            "acceptRegion": "${requireNotNull(acceptRegion)}",
            "utcOffsetMinutes": "${requireNotNull(utcOffsetMinutes)}",
        """
        val visitorVar = visitorData?.let { """ "visitorData": "$visitorData" """ } ?: ""
        return """
             "client": {
                $clientVars
                $browserVars
                $postVars
                $tvAppInfo
                $postBrowseVars
                $regionVars
                $visitorVar
             },
        """
    }

    private fun createClickTrackingChunk(): String {
        return clickTrackingParams?.let {
            """
                "clickTracking": {
                    "clickTrackingParams": "$it"
                },
            """
        } ?: ""
    }

    private fun createWebEmbeddedChunk(): String {
        return if (client.isEmbedded)
            """
                "thirdParty": {
                    "embedUrl": "https://www.reddit.com/"
                },
            """
           else ""
    }

    private fun createUserChunk(): String {
        return """
           "user":{
                "enableSafetyMode": false,
                "lockedSafetyMode":false
           }, 
        """
    }

    private fun createPotChunk(): String {
        return poToken?.let {
            """
               "serviceIntegrityDimensions": {
                    "poToken": "$it"
               }, 
            """
        } ?: ""
    }

    private fun createVideoDataChunk(): String {
        val data = """
                    "racyCheckOk": true,
                    "contentCheckOk": true,
                    ${createVideoIdChunk()}
                    ${createCPNChunk()}
                """
        return if (client.isReelClient)
            """
                "playerRequest": {
                    $data
                },
            """
        else
            """
                $data
            """
    }

    private fun createBrowseDataChunk(): String {
        return """
                    ${createBrowseIdChunk()}
                    ${createContinuationIdChunk()}
                    ${createPlaylistIdChunk()}
                    ${createPanelIdChunk()}
                    ${createParamsChunk()}
                """
    }

    private fun createVideoIdChunk(): String {
        return videoId?.let {
            """
                "videoId": "$it",
            """
        } ?: ""
    }

    private fun createBrowseIdChunk(): String {
        return browseId?.let {
            """
                "browseId": "$it",
            """
        } ?: ""
    }

    private fun createContinuationIdChunk(): String {
        return continuationId?.let {
            """
                "continuation": "$it",
            """
        } ?: ""
    }

    private fun createPlaylistIdChunk(): String {
        return playlistId?.let {
            """
                "playlistId": "$it",
                "playlistIndex": "${playlistIndex?.coerceAtLeast(0) ?: 0}",
            """
        } ?: ""
    }

    private fun createPanelIdChunk(): String {
        return panelId?.let {
            """
                "panelId": "$it",
            """
        } ?: ""
    }

    private fun createCPNChunk(): String {
        return cpn?.let {
            """
                "cpn": "$it",
            """
        } ?: ""
    }

    private fun createParamsChunk(): String {
        val params = if (isGeoFixEnabled) GEO_PARAMS else params ?: client.params
        return params?.let {
            """
                "params": "$it",
            """
        } ?: ""
    }

    private fun createTimestampChunk(): String {
        return signatureTimestamp?.let {
            """
                "playbackContext": {
                    "contentPlaybackContext": {
                        "html5Preference": "HTML5_PREF_WANTS",
                        "lactMilliseconds": 60000,
                        "isInlinePlaybackNoAd": true,
                        "signatureTimestamp": $it,
                        ${createEncryptedHostFlags()}
                    },
                    "devicePlaybackCapabilities": {
                        "supportsVp9Encoding": true,
                        "supportXhr": ${!client.isTVClient}
                    },
                    ${createReloadPlaybackChunk()}
                },
            """
        } ?: ""
    }

    private fun createEncryptedHostFlags(): String {
        return if (client.isEmbedded)
            YtCfgService.getCachedEncryptedHostFlags(videoId)?.let {
                """
                   "encryptedHostFlags":"$it",
                """
            } ?: ""
        else ""
    }

    private fun createReloadPlaybackChunk(): String {
        return reloadPlaybackToken?.let {
            """
                "reloadPlaybackContext": {
                    "reloadPlaybackParams": {
                        "token": "$it"
                    }
                },
            """
        } ?: ""
    }

    private fun playerDataCheck() = videoId != null && type == PostDataType.Player
    private fun browseDataCheck() = type == PostDataType.Browse
}