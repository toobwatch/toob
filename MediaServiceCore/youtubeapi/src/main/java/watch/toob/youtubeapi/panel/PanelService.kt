package watch.toob.youtubeapi.panel

import watch.toob.googlecommon.common.helpers.RetrofitHelper
import watch.toob.mediaserviceinterfaces.data.FeedbackEndpoint
import watch.toob.youtubeapi.browse.v2.gen.getFeedbackToken
import watch.toob.youtubeapi.next.v2.gen.getMenuItems

internal object PanelService {
    private val mPanelApi = RetrofitHelper.create(PanelApi::class.java)
    private var mCachedToken: CachedToken? = null

    private data class CachedToken(
        val panelId: String, val params: String, val tokens: List<String>?
    )

    fun getFeedbackTokens(endpoint: FeedbackEndpoint): List<String>? {
        return getFeedbackTokens(endpoint.panelId, endpoint.params)
    }

    private fun getFeedbackTokens(panelId: String, params: String): List<String>? {
        if (mCachedToken?.panelId == panelId && mCachedToken?.params == params) {
            return mCachedToken?.tokens
        }

        val panelResultWrapper = mPanelApi.getPanel(
            PanelApiHelper.getPanelQuery(panelId, params))

        val panelResult = RetrofitHelper.get(panelResultWrapper)

        val tokens = panelResult?.content?.getMenuItems()?.mapNotNull { it?.getFeedbackToken() }

        mCachedToken = CachedToken(panelId, params, tokens)

        return tokens
    }
}