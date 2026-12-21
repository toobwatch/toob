package watch.toob.youtubeapi.app.playerdata

import watch.toob.youtubeapi.app.nsigsolver.impl.V8ChallengeProvider
import watch.toob.youtubeapi.app.nsigsolver.provider.JsChallengeProvider
import watch.toob.youtubeapi.service.internal.MediaServiceData

private const val TCL_URL = "/tv-player-es6-tcl.vflset/tv-player-es6-tcl.js"
private const val CACHE_SECTION_NAME = "tcl-challenge-solver"

internal class TclPlayerDataExtractor(playerUrl: String): BasePlayerDataExtractor(playerUrl) {
    private val tag = TclPlayerDataExtractor::class.java.simpleName
    private val data
        get() = MediaServiceData.instance()

    override fun fixPlayerUrl(playerUrl: String): String {
        return playerUrl
            .replace("/tv-player-es6.vflset/tv-player-es6.js", TCL_URL)
            .replace("/tv-player-ias.vflset/tv-player-ias.js", TCL_URL)
            .replace("/player_es6.vflset/en_US/base.js", TCL_URL)
            .replace("/player_ias.vflset/en_US/base.js", TCL_URL)
    }

    override val challengeProvider: JsChallengeProvider
        get() = V8ChallengeProvider.also { it.cacheSection = CACHE_SECTION_NAME }

    override var playerExtractorCache: PlayerExtractorCache?
        get() = data.tclPlayerExtractorCache
        set(cache) { data.tclPlayerExtractorCache = cache }
}