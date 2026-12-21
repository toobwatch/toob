package watch.toob.youtubeapi.innertube.core

import watch.toob.googlecommon.common.api.FileApi
import watch.toob.googlecommon.common.api.FileContent
import watch.toob.googlecommon.common.helpers.RetrofitHelper
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.sharedutils.mylogger.Log
import watch.toob.youtubeapi.app.AppService
import watch.toob.youtubeapi.app.PoTokenGate
import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.formatbuilders.utils.MediaFormatUtils
import watch.toob.youtubeapi.innertube.impl.MediaFormatImpl
import watch.toob.youtubeapi.innertube.impl.MediaItemFormatInfoImpl
import watch.toob.youtubeapi.innertube.utils.CLIENTS
import watch.toob.youtubeapi.innertube.utils.DeviceCategory
import watch.toob.youtubeapi.innertube.utils.URLS
import watch.toob.youtubeapi.innertube.utils.getRandomUserAgent
import watch.toob.youtubeapi.innertube.utils.getStringBetweenStrings
import watch.toob.youtubeapi.service.internal.MediaServiceData
import watch.toob.youtubeapi.videoinfo.V2.DashInfoApi
import watch.toob.youtubeapi.videoinfo.models.DashInfo
import watch.toob.youtubeapi.videoinfo.models.DashInfoContent
import watch.toob.youtubeapi.videoinfo.models.DashInfoHeaders
import watch.toob.youtubeapi.videoinfo.models.DashInfoSabr
import watch.toob.youtubeapi.videoinfo.FormatUrlRefusedException
import watch.toob.youtubeapi.videoinfo.SabrLiveHead
import watch.toob.youtubeapi.videoinfo.models.DashInfoUrl
import watch.toob.youtubeapi.videoinfo.models.VideoUrlHolder

internal class Player private constructor(
    val playerUrl: String?
) {
    private val TAG = Player::class.simpleName

    private val appService by lazy { AppService.instance() }
    private val dashInfoApi by lazy { RetrofitHelper.create(DashInfoApi::class.java) }
    private val fileApi by lazy { RetrofitHelper.create(FileApi::class.java) }

    fun getSignatureTimestamp(appClient: AppClient): String? = appService.getSignatureTimestamp(appClient)

    fun decipher(formatInfo: MediaItemFormatInfoImpl) {
        if (formatInfo.isUnplayable()) {
            return
        }

        decipherFormats(formatInfo)

        if (formatInfo.isLive) {
            Log.d(TAG, "Enable seeking support on live streams...")
            formatInfo.sync(getDashInfo(formatInfo))
        }

        formatInfo.visitorCookie = MediaServiceData.instance().visitorCookie
    }

    private fun decipherFormats(formatInfo: MediaItemFormatInfoImpl) {
        val adaptiveFormats: List<MediaFormatImpl>? = formatInfo.getAdaptiveFormats()
        val regularFormats: List<MediaFormatImpl>? = formatInfo.getUrlFormats()

        val urlHolders: MutableList<VideoUrlHolder> = mutableListOf()
        if (adaptiveFormats != null) for (videoFormat in adaptiveFormats) {
            urlHolders.add(videoFormat.urlHolder)
        }
        if (regularFormats != null) for (videoFormat in regularFormats) {
            urlHolders.add(videoFormat.urlHolder)
        }
        urlHolders.add(formatInfo.sabrUrlHolder)

        val result: Pair<MutableList<String?>?, MutableList<String?>?>? =
            appService.bulkSigExtract(formatInfo.clientInfo,extractNParams(urlHolders), extractSParams(urlHolders))

        if (result != null) {
            val nParams = result.first
            val signatures = result.second

            applyNParams(urlHolders, nParams)
            applySignatures(urlHolders, signatures)
        }

        applyClientVer(urlHolders)

        val poToken = PoTokenGate.getPoToken(formatInfo.clientInfo, formatInfo.videoId)
        formatInfo.poToken = poToken
        applySessionPoToken(urlHolders, poToken)
    }

    private fun extractSParams(urlHolders: List<VideoUrlHolder>): List<String?> = urlHolders.map { it.getSParam() }

    private fun extractNParams(urlHolders: List<VideoUrlHolder>): List<String?> = urlHolders.map { it.getNParam() }
    
    private fun applyNParams(urlHolders: List<VideoUrlHolder>, nParams: List<String?>?) {
        if (nParams == null || nParams.isEmpty()) {
            return
        }

        val sameSize = nParams.size == urlHolders.size

        for (i in urlHolders.indices) {
            urlHolders[i].setNParam(nParams[if (sameSize) i else 0])
        }
    }
    
    private fun applySignatures(urlHolders: List<VideoUrlHolder>, signatures: List<String?>?) {
        if (signatures == null) {
            return
        }

        if (signatures.size != urlHolders.size) {
            throw IllegalStateException("Sizes of urlHolders and signatures should match!")
        }

        for (i in urlHolders.indices) {
            urlHolders[i].setSignature(signatures[i])
        }
    }

    private fun applyClientVer(urlHolders: List<VideoUrlHolder>) {
        val clientParam = "c"
        val clientVersionParam = "cver"
        for (url in urlHolders) {
            val client = url.getParam(clientParam)
            client?.let {
                when (it) {
                    "WEB" -> url.setParam(clientVersionParam, CLIENTS.WEB.VERSION)
                    "MWEB" -> url.setParam(clientVersionParam, CLIENTS.MWEB.VERSION)
                    "WEB_REMIX" -> url.setParam(clientVersionParam, CLIENTS.YTMUSIC.VERSION)
                    "WEB_KIDS" -> url.setParam(clientVersionParam, CLIENTS.WEB_KIDS.VERSION)
                    "TVHTML5" -> url.setParam(clientVersionParam, CLIENTS.TV.VERSION)
                    "TVHTML5_SIMPLY" -> url.setParam(clientVersionParam, CLIENTS.TV_SIMPLY.VERSION)
                    "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> url.setParam(clientVersionParam, CLIENTS.TV_EMBEDDED.VERSION)
                    "WEB_EMBEDDED_PLAYER" -> url.setParam(clientVersionParam, CLIENTS.WEB_EMBEDDED.VERSION)
                }
            }
        }
    }
    
    private fun applySessionPoToken(urlHolders: List<VideoUrlHolder>, poToken: String?) {
        if (poToken == null) {
            return
        }

        for (i in urlHolders.indices) {
            urlHolders[i].setPoToken(poToken)
        }
    }

    private fun getDashInfo(formatInfo: MediaItemFormatInfoImpl): DashInfo? {
        if (formatInfo.getAdaptiveFormats().isNullOrEmpty()) {
            return null
        }

        var info = getCumulativeDashInfo(formatInfo)

        if (info == null || info.getSegmentDurationUs() <= 0 || info.getStartTimeMs() <= 0 || info.getStartSegmentNum() < 0) {
            info = getCumulativeDashInfo(formatInfo)
        }

        return info
    }

    private fun getCumulativeDashInfo(formatInfo: MediaItemFormatInfoImpl): DashInfo? {
        val format = getSmallestAudio(formatInfo)

        if (format == null) {
            return null
        }

        if (format.getUrl() == null) {
            return getDashInfoSabr(formatInfo, format)
        }

        return try {
            getDashInfoHeaders(format.getUrl())
        } catch (_: FormatUrlRefusedException) {
            getDashInfoSabr(formatInfo, format)
        } catch (_: Exception) {
            fallbackDashInfo(format)
        }
    }

    private fun getDashInfoSabr(formatInfo: MediaItemFormatInfoImpl, audio: MediaFormatImpl): DashInfo? {
        val source = SabrLiveHead.getSource() ?: return null
        val sabrUrl = formatInfo.getServerAbrStreamingUrl() ?: return null
        val ustreamerConfig = formatInfo.getVideoPlaybackUstreamerConfig() ?: return null
        val clientInfo = formatInfo.getClientInfo() ?: return null

        val video = Helpers.findLast(formatInfo.getAdaptiveFormats(),
            Helpers.Filter { item -> MediaFormatUtils.isVideo(item!!.getMimeType()) })

        return try {
            source.fetch(sabrUrl, ustreamerConfig, formatInfo.getPoToken(), clientInfo, toSabrFormat(audio), video?.let { toSabrFormat(it) })
                ?.let { DashInfoSabr(it) }
        } catch (e: Exception) {
            Log.e(TAG, "SABR live head: ${e.message}")
            null
        }
    }

    private fun toSabrFormat(format: MediaFormatImpl) = SabrLiveHead.Format(Helpers.parseInt(format.getITag()),
        Helpers.parseLong(format.getLmt()), format.getXtags(), Helpers.parseInt(format.getBitrate()))

    private fun fallbackDashInfo(format: MediaFormatImpl): DashInfo? {
        return try {
            getDashInfoUrl(format.getUrl())
        } catch (_: Exception) {
            getDashInfoContent(format.getUrl())
        }
    }

    private fun getSmallestAudio(formatInfo: MediaItemFormatInfoImpl): MediaFormatImpl? {
        val format = Helpers.findFirst(
            formatInfo.getAdaptiveFormats(),
            Helpers.Filter { item -> MediaFormatUtils.isAudio(item!!.getMimeType()) })
        return format
    }

    private fun getDashInfoUrl(url: String?): DashInfoUrl? {
        if (url == null) {
            return null
        }

        return RetrofitHelper.get(dashInfoApi.getDashInfoUrl(url))
    }

    private fun getDashInfoHeaders(url: String?): DashInfoHeaders? {
        if (url == null) {
            return null
        }

        val response = RetrofitHelper.getResponse(fileApi.getHeaders(url))

        if (response?.code() == 403) {
            throw FormatUrlRefusedException(response.code())
        }

        return DashInfoHeaders(response?.headers())
    }
    
    private fun getDashInfoContent(url: String?): DashInfoContent? {
        if (url == null) {
            return null
        }

        return RetrofitHelper.get(dashInfoApi.getDashInfoContent(url))
    }
    
    companion object {
        fun create(poToken: String?, playerId: String?): Player {
            val realPLayerId = playerId ?: getPlayerId()
            val playerUrl = realPLayerId?.let { getPlayerUrl(it) }

            return Player(playerUrl)
        }

        fun getPlayerId(): String? {
            val fileApi = RetrofitHelper.create(FileApi::class.java)
            val js = RetrofitHelper.get(fileApi.getContent("${URLS.YT_BASE}/iframe_api"))

            return getStringBetweenStrings(js!!.content!!, "player\\/", "\\/")
        }

        fun getPlayerJs(playerUrl: String): FileContent? {
            val fileApi = RetrofitHelper.create(FileApi::class.java)
            return RetrofitHelper.get(
                fileApi.getContent(mapOf("User-Agent" to getRandomUserAgent(DeviceCategory.DESKTOP)), playerUrl))
        }

        fun getPlayerUrl(playerId: String): String {
            return "${URLS.YT_BASE}/s/player/${playerId}/player_ias.vflset/en_US/base.js"
        }
    }
}
