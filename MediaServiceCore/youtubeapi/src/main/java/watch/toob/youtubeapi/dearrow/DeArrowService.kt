package watch.toob.youtubeapi.dearrow

import watch.toob.mediaserviceinterfaces.data.DeArrowData
import watch.toob.googlecommon.common.helpers.RetrofitHelper

internal object DeArrowService {
    private val mDeArrowApi = RetrofitHelper.create(DeArrowApi::class.java)

    @JvmStatic
    fun getData(videoId: String?): DeArrowData? {
        if (videoId == null) {
            return null
        }

        val branding = mDeArrowApi.getBranding(videoId)

        return RetrofitHelper.get(branding)?.let {
            object : DeArrowData {
                override fun getVideoId(): String {
                    return videoId
                }

                override fun getTitle(): String? {
                    return it.titles?.firstOrNull()?.takeIf { top -> isWanted(top.original, top.votes, top.locked) }?.title?.replace(">", "")
                }

                override fun getThumbnailUrl(): String? {
                    return it.thumbnails?.firstOrNull()?.takeIf { top -> top.timestamp != null && isWanted(top.original, top.votes, top.locked) }?.let { top -> "${DeArrowApiHelper.THUMBNAIL_URL}?videoID=$videoId&time=${top.timestamp}" }
                }
            }
        }
    }

    private fun isWanted(original: Boolean?, votes: Int?, locked: Boolean?): Boolean =
        original != true && (locked == true || (votes ?: 0) >= 0)
}
