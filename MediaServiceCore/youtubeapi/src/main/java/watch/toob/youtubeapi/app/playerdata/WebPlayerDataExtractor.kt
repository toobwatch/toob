package watch.toob.youtubeapi.app.playerdata

import watch.toob.youtubeapi.app.nsigsolver.impl.V8ChallengeProvider
import watch.toob.youtubeapi.app.nsigsolver.provider.JsChallengeProvider
import watch.toob.youtubeapi.service.internal.MediaServiceData

private const val CACHE_SECTION_NAME = "web-challenge-solver"

internal class WebPlayerDataExtractor(playerUrl: String): BasePlayerDataExtractor(playerUrl) {
    private val tag = WebPlayerDataExtractor::class.java.simpleName
    private val data
        get() = MediaServiceData.instance()

    override fun fixPlayerUrl(playerUrl: String): String {
        return playerUrl
            .replace("-tcl", "")
    }

    override val challengeProvider: JsChallengeProvider
        get() = V8ChallengeProvider.also { it.cacheSection = CACHE_SECTION_NAME }
    override var playerExtractorCache: PlayerExtractorCache?
        get() = data.playerExtractorCache
        set(cache) { data.playerExtractorCache = cache }
}