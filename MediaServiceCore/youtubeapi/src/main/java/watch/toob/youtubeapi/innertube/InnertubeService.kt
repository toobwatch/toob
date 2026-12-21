package watch.toob.youtubeapi.innertube

import watch.toob.mediaserviceinterfaces.data.MediaItemFormatInfo
import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.innertube.core.HTTPClient
import watch.toob.youtubeapi.innertube.core.RequestInit
import watch.toob.youtubeapi.innertube.core.RequestInitBody
import watch.toob.youtubeapi.innertube.core.Session
import watch.toob.youtubeapi.innertube.impl.MediaItemFormatInfoImpl
import watch.toob.youtubeapi.innertube.initialresponse.InitialResponseService

internal object InnertubeService {
    @JvmStatic
    fun createFormatInfo(client: AppClient, videoId: String): MediaItemFormatInfo? = createFormatInfo(videoId)

    @JvmStatic
    fun createFormatInfo(videoId: String): MediaItemFormatInfo? = createFormatInfoV1(videoId)

    internal fun createFormatInfoV1(videoId: String): MediaItemFormatInfo? {
        val session = Session.create() ?: return null
        val httpClient = HTTPClient(session)
        val playerResult = httpClient.fetch("/player", RequestInit(body = RequestInitBody(videoId, session = session)))
            ?: return null

        val formatInfo = MediaItemFormatInfoImpl(playerResult)
        session.player.decipher(formatInfo)

        if (formatInfo.isUnplayable) {
            Session.invalidate()
        }

        return formatInfo
    }

    internal fun createFormatInfoV2(videoId: String): MediaItemFormatInfo? {
        val session = Session.create() ?: return null

        val playerResult = InitialResponseService.getPlayerResult(videoId) ?: return null

        val formatInfo = MediaItemFormatInfoImpl(playerResult)
        session.player.decipher(formatInfo)

        return formatInfo
    }
}