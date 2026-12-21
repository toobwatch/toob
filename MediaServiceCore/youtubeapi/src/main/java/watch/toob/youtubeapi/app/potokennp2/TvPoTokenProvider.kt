package watch.toob.youtubeapi.app.potokennp2

import watch.toob.googlecommon.common.helpers.DefaultHeaders
import watch.toob.sharedutils.mylogger.Log
import watch.toob.sharedutils.rx.RxHelper
import watch.toob.youtubeapi.app.AppService
import watch.toob.youtubeapi.app.potokennp2.core.PoTokenException
import watch.toob.youtubeapi.app.potokennp2.core.PoTokenGenerator
import watch.toob.youtubeapi.app.potokennp2.core.PoTokenResult
import watch.toob.youtubeapi.app.potokennp2.core.describePoTokenFailure
import watch.toob.youtubeapi.app.potokennp2.generators.TvPoTokenWebView4
import watch.toob.youtubeapi.app.potokennp2.misc.runOnMainThread
import watch.toob.youtubeapi.app.potokennp2.misc.runOnMainThreadSync
import watch.toob.youtubeapi.common.helpers.AppClient
import watch.toob.youtubeapi.service.internal.KeptTokens
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.atomic.AtomicInteger

internal object TvPoTokenProvider {
    private val TAG = TvPoTokenProvider::class.simpleName
    private val lock = Any()
    private const val FORCE_ATT_CHALLENGE = true
    private const val REFRESH_BEFORE_MS = 60 * 60 * 1_000L
    private const val REFRESH_RETRY_MS = 10 * 60 * 1_000L
    internal const val MAX_TRUSTED_POT_LENGTH = 120
    internal const val MAX_MINT_ATTEMPTS = 3
    @Volatile
    private var refreshFailedMs: Long = -1
    private val resets = AtomicInteger()
    @Volatile
    private var result: PoTokenResult? = null
    @Volatile
    private var refreshedResult: PoTokenResult? = null
    @Volatile
    private var expirationMs: Long = -1
    @Volatile
    private var issuedMs: Long = -1
    @Volatile
    private var endedAttempts = 0
    @Volatile
    private var mayTakeKept = true

    @Volatile
    var livingRoomPoTokenId: String? = null
        private set

    enum class Source {
        MADE,
        KEPT,
        VALID,
        REFRESHED,
        WAITED,
        NONE
    }

    class Taken(val result: PoTokenResult?, val source: Source, val cause: String? = null)

    const val CAUSE_NO_LIVING_ROOM_ID = "no living room id"

    fun isPotExpired(): Boolean = System.currentTimeMillis() > expirationMs

    fun isPotExpiring(): Boolean {
        val nowMs = System.currentTimeMillis()

        return !isPotExpired() && nowMs >= refreshAtMs(issuedMs, expirationMs)
                && (refreshFailedMs < 0 || nowMs - refreshFailedMs >= REFRESH_RETRY_MS)
    }

    internal fun refreshAtMs(issuedMs: Long, expirationMs: Long): Long {
        val lifeMs = if (issuedMs >= 0) expirationMs - issuedMs else Long.MAX_VALUE

        return expirationMs - minOf(REFRESH_BEFORE_MS, lifeMs / 2)
    }

    fun hasKeptToTake(): Boolean = mayTakeKept && KeptTokens.loadTvPoToken(TvPoTokenWebView4.USER_AGENT) != null

    fun currentResult(): PoTokenResult? = validResult()

    fun getPoToken(): Taken {
        if (!WebPoTokenProvider.isWebViewSupported()) {
            return Taken(null, Source.NONE, WebPoTokenProvider.getUnsupportedCause())
        }

        validResult()?.let { return taken(it) }

        val endedBefore = endedAttempts

        return try {
            synchronized(lock) {
                if (endedAttempts != endedBefore) Taken(validResult(), Source.WAITED) else getPoTokenSync()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not obtain TV poToken", e)
            reset()
            Taken(null, Source.NONE, describePoTokenFailure(e))
        }
    }

    fun refreshPoToken(whenIdle: (() -> Unit) -> Unit) {
        if (!WebPoTokenProvider.isWebViewSupported() || !isPotExpiring()) {
            return
        }

        val resetsBefore = resets.get()

        try {
            val made = makeNext {}

            if (made == null) {
                refreshFailedMs = System.currentTimeMillis()
                return
            }

            if (!isTrusted(made.result.playerRequestPoToken)) {
                refreshFailedMs = System.currentTimeMillis()
                return
            }

            whenIdle {
                synchronized(lock) {
                    refreshedResult = made.result
                    useUnlessReset(made, resetsBefore)
                }
            }
        } catch (e: Exception) {
            refreshFailedMs = System.currentTimeMillis()
            Log.e(TAG, "Could not refresh TV poToken", e)
        }
    }

    fun reset() {
        resets.incrementAndGet()
        clear()
    }

    private fun clear() {
        mayTakeKept = false
        result = null
        livingRoomPoTokenId = null
        expirationMs = -1
        issuedMs = -1
    }

    private fun validResult(): PoTokenResult? = result?.takeIf { !isPotExpired() }

    private fun taken(valid: PoTokenResult): Taken = Taken(valid, if (valid === refreshedResult) Source.REFRESHED else Source.VALID)

    private fun getPoTokenSync(): Taken {
        validResult()?.let { return taken(it) }
        takeKept()?.let { return Taken(it, Source.KEPT) }

        try {
            val made = makePoTokenSync()

            return if (made != null) Taken(made, Source.MADE) else Taken(null, Source.NONE, CAUSE_NO_LIVING_ROOM_ID)
        } finally {
            endedAttempts++
        }
    }

    private fun takeKept(): PoTokenResult? {
        if (!mayTakeKept) {
            return null
        }

        mayTakeKept = false
        val kept = KeptTokens.loadTvPoToken(TvPoTokenWebView4.USER_AGENT) ?: return null
        val visitorId = KeptTokens.visitorIdOf(AppService.instance().getAppInfo(DefaultHeaders.APP_USER_AGENT)?.visitorData)

        if (visitorId == null || visitorId != KeptTokens.visitorIdOf(kept.visitorData)) {
            Log.d(TAG, "The kept TV poToken is of another visitor")
            return null
        }

        expirationMs = kept.expirationMs
        issuedMs = -1
        livingRoomPoTokenId = kept.livingRoomId
        result = PoTokenResult("", kept.visitorData, kept.poToken, kept.poToken)

        return result
    }

    private fun makePoTokenSync(): PoTokenResult? {
        var resetsAfterClear = 0
        val made = makeNext {
            resetsAfterClear = resets.incrementAndGet()
            clear()
        } ?: return null

        useUnlessReset(made, resetsAfterClear)

        return made.result
    }

    private fun useUnlessReset(made: Made, resetsBefore: Int): Boolean {
        if (resets.get() != resetsBefore) {
            return false
        }

        use(made)

        if (resets.get() != resetsBefore) {
            clear()

            return false
        }

        return true
    }

    private class Made(val result: PoTokenResult, val livingRoomId: String, val expirationMs: Long)

    private fun makeNext(beforeGenerator: () -> Unit): Made? {
        val tvConfig = runAsync { AppService.instance().tvConfig }
        val appInfo = runAsync { AppService.instance().getAppInfo(DefaultHeaders.APP_USER_AGENT) }
        val requestKey = {
            tvConfig.get()?.challengeRequestKey ?: throw PoTokenException("tv_config doesn't contain the BotGuard request key")
        }
        val challenge = if (FORCE_ATT_CHALLENGE) null else tvConfig.get()?.challenge

        if (challenge == null) {
            Log.w(TAG, "tv_config doesn't contain the BotGuard challenge. Using /att/get")
        }

        beforeGenerator()

        val newGenerator = { TvPoTokenWebView4.newPoTokenGenerator(AppService.instance().context, requestKey, challenge, AppClient.TV) }
        var firstGenerator: PoTokenGenerator? = newGenerator()
        val tvAppInfo = try {
            appInfo.get()
        } catch (e: ExecutionException) {
            null
        }
        val livingRoomId = tvAppInfo?.livingRoomPoTokenId
        val visitorData = tvAppInfo?.visitorData

        if (livingRoomId == null || visitorData == null) {
            Log.e(TAG, "The /tv page doesn't contain the living room token id or the visitor data")
            firstGenerator?.let { runOnMainThreadSync(3) { it.close() } }
            return null
        }

        val (madeGenerator, sessionPot) = mintTrusted(
            {
                val minter = firstGenerator ?: newGenerator()
                firstGenerator = null

                val pot = try {
                    minter.generatePoToken(livingRoomId)
                } catch (e: Exception) {
                    runOnMainThreadSync(3) { minter.close() }
                    throw e
                }

                Pair(minter, pot)
            },
            { it.second },
            { runOnMainThreadSync(3) { it.first.close() } }
        )

        val expirationMs = madeGenerator.expirationMs
        closeMinted(madeGenerator)

        return Made(PoTokenResult("", visitorData, sessionPot, sessionPot), livingRoomId, expirationMs)
    }

    private fun closeMinted(generator: PoTokenGenerator) {
        try {
            runOnMainThread { generator.close() }
        } catch (e: PoTokenException) {
            Log.e(TAG, "Could not close the TV poToken's generator: %s", e.message)
        }
    }

    internal fun <T> mintTrusted(mint: () -> T, potOf: (T) -> String, discard: (T) -> Unit): T {
        var best = mint()

        for (attempt in 2..MAX_MINT_ATTEMPTS) {
            val length = potOf(best).length

            if (isTrusted(potOf(best))) {
                break
            }

            Log.w(TAG, "TV poToken of %s characters: BotGuard didn't trust its run, made again (%s of %s)", length, attempt,
                MAX_MINT_ATTEMPTS)

            val next = try {
                mint()
            } catch (e: Exception) {
                Log.e(TAG, "Could not make the TV poToken again: %s", e.message)
                continue
            }

            if (potOf(next).length < length) {
                discard(best)
                best = next
            } else {
                discard(next)
            }
        }

        return best
    }

    private fun isTrusted(pot: String): Boolean = pot.length <= MAX_TRUSTED_POT_LENGTH

    private fun use(made: Made): PoTokenResult {
        issuedMs = System.currentTimeMillis()
        expirationMs = made.expirationMs
        livingRoomPoTokenId = made.livingRoomId
        result = made.result

        if (isTrusted(made.result.playerRequestPoToken)) {
            KeptTokens.storeTvPoToken(KeptTokens.TvPoToken(made.result.playerRequestPoToken, made.result.visitorData, made.livingRoomId,
                expirationMs, TvPoTokenWebView4.USER_AGENT))
        }

        return made.result
    }

    private fun <T> runAsync(fetch: () -> T): FutureTask<T> = FutureTask { fetch() }.also { RxHelper.runAsync(it) }
}
