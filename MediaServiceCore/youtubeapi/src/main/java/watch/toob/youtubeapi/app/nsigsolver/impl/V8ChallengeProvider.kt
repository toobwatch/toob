package watch.toob.youtubeapi.app.nsigsolver.impl

import android.os.SystemClock
import com.eclipsesource.v8.V8
import com.eclipsesource.v8.V8ScriptExecutionException
import com.eclipsesource.v8.V8Value
import com.google.gson.Gson
import watch.toob.sharedutils.mylogger.Log
import watch.toob.sharedutils.rx.RxHelper
import watch.toob.youtubeapi.app.nsigsolver.common.CachedData
import watch.toob.youtubeapi.app.nsigsolver.common.loadScript
import watch.toob.youtubeapi.app.nsigsolver.common.withLock
import watch.toob.youtubeapi.app.nsigsolver.provider.JsChallengeProviderError
import watch.toob.youtubeapi.app.nsigsolver.provider.JsChallengeRequest
import watch.toob.youtubeapi.app.nsigsolver.runtime.JsRuntimeChalBaseJCP
import watch.toob.youtubeapi.app.nsigsolver.runtime.Script
import watch.toob.youtubeapi.app.nsigsolver.runtime.ScriptSource
import watch.toob.youtubeapi.app.nsigsolver.runtime.ScriptType
import watch.toob.youtubeapi.app.nsigsolver.runtime.ScriptVariant
import watch.toob.youtubeapi.app.nsigsolver.runtime.SolverOutput
import java.util.concurrent.atomic.AtomicBoolean

internal object V8ChallengeProvider: JsRuntimeChalBaseJCP() {
    private val tag = V8ChallengeProvider::class.simpleName
    private val v8NpmLibFilename = listOf("${libPrefix}polyfill.js", "${libPrefix}meriyah-6.1.4.min.js", "${libPrefix}astring-1.9.0.min.js")
    @Volatile
    private var v8Runtime: V8? = null
    private var loadedPlayerUrl: String? = null
    private val v8Lock = Any()
    private var lastUsedMs = 0L
    private const val RELEASE_IDLE_MS = 30 * 60 * 1_000L
    private val isReleaseScheduled = AtomicBoolean()
    private const val SOURCE_GLOBAL = "webPlayerSource"
    private const val PREPROCESSED_GLOBAL = "webPreprocessedPlayer"
    private const val SOLVE_FUNCTION_SCRIPT = """
        var webSolveLoaded = function (requests) {
            var solvers = { n: null, sig: null };
            webSolverFactory(solvers);
            var responses = requests.map(function (request) {
                if (request.type !== 'n' && request.type !== 'sig') {
                    return { type: 'error', error: 'Unknown request type: ' + request.type };
                }
                var solver = solvers[request.type];
                if (!solver) {
                    return { type: 'error', error: 'Failed to extract ' + request.type + ' function' };
                }
                try {
                    var data = {};
                    for (var i = 0; i < request.challenges.length; i++) {
                        data[request.challenges[i]] = solver(request.challenges[i]);
                    }
                    return { type: 'result', data: data };
                } catch (error) {
                    return { type: 'error', error: error instanceof Error ? error.message + '\n' + error.stack : '' + error };
                }
            });
            return { type: 'result', responses: responses };
        };
        "";
    """

    override fun iterScriptSources(): Sequence<Pair<ScriptSource, (ScriptType) -> Script?>> = sequence {
        for ((source, func) in super.iterScriptSources()) {
            if (source == ScriptSource.WEB || source == ScriptSource.BUILTIN)
                yield(Pair(ScriptSource.BUILTIN, ::v8NpmSource))
            yield(Pair(source, func))
        }
    }

    private fun v8NpmSource(scriptType: ScriptType): Script? {
        if (scriptType != ScriptType.LIB)
            return null
        val code = loadScript(v8NpmLibFilename, "Failed to read v8 challenge solver lib script")
        return Script(scriptType, ScriptVariant.V8_NPM, ScriptSource.BUILTIN, scriptVersion, code)
    }

    override fun solvePlayer(playerUrl: String, requests: List<JsChallengeRequest>): SolverOutput {
        val output = synchronized(v8Lock) {
            try {
                loadPlayer(playerUrl)
                solveLoaded(requests)
            } catch (e: Exception) {
                disposeRuntime()

                if (e is V8ScriptExecutionException && e.message?.contains("Invalid or unexpected token") == true)
                    ie.cache.clear(cacheSection)

                throw e as? JsChallengeProviderError ?: JsChallengeProviderError("V8 runtime error: ${e.message}", e)
            } finally {
                lastUsedMs = SystemClock.elapsedRealtime()
            }
        }

        releaseLater()

        return output
    }

    private fun loadPlayer(playerUrl: String) {
        if (v8Runtime != null && loadedPlayerUrl == playerUrl) {
            return
        }

        disposeRuntime()
        initRuntime()

        val cached = ie.cache.load(cacheSection, getCacheKey(playerUrl))?.code

        if (cached != null) {
            if (loadSolvers(cached)) {
                loadedPlayerUrl = playerUrl
                return
            }

            ie.cache.clear(cacheSection)
        }

        val preprocessed = preprocess(getPlayer(playerUrl))

        if (!loadSolvers(preprocessed)) {
            throw JsChallengeProviderError("Cannot load the preprocessed player: $playerUrl")
        }

        ie.cache.store(cacheSection, getCacheKey(playerUrl), CachedData(preprocessed))
        loadedPlayerUrl = playerUrl
    }

    private fun preprocess(source: String): String {
        parseOutput(runV8With(SOURCE_GLOBAL, source, """
            var $PREPROCESSED_GLOBAL;
            (function () {
                var output = jsc({ type: "player", player: $SOURCE_GLOBAL, requests: [], output_preprocessed: true });
                $PREPROCESSED_GLOBAL = output.preprocessed_player;
                delete output.preprocessed_player;
                return JSON.stringify(output);
            })();
        """))

        return takeGlobalString(PREPROCESSED_GLOBAL) ?: throw JsChallengeProviderError("The solver gave no preprocessed player")
    }

    private fun loadSolvers(preprocessed: String): Boolean {
        try {
            runV8With(PREPROCESSED_GLOBAL, preprocessed,
                "var webSolverFactory = new Function('_result', $PREPROCESSED_GLOBAL);\n$SOLVE_FUNCTION_SCRIPT")
        } catch (e: Exception) {
            Log.e(tag, "Cannot load the web player's solvers: ${e.message}")
            return false
        }

        return true
    }

    private fun solveLoaded(requests: List<JsChallengeRequest>): SolverOutput {
        return parseOutput(runV8("JSON.stringify(webSolveLoaded(${Gson().toJson(toJsonRequests(requests))}));"))
    }

    private fun runV8(stdin: String): String {
        val runtime = v8Runtime ?: throw JsChallengeProviderError("V8 runtime not initialized yet")
        return runtime.withLock {
            it.executeStringScript(stdin) ?: throw JsChallengeProviderError("V8 runtime error: empty response")
        }
    }

    private fun runV8With(global: String, value: String, stdin: String): String {
        val runtime = v8Runtime ?: throw JsChallengeProviderError("V8 runtime not initialized yet")
        return runtime.withLock {
            try {
                it.add(global, value)
                it.executeStringScript(stdin) ?: throw JsChallengeProviderError("V8 runtime error: empty response")
            } finally {
                it.addUndefined(global)
            }
        }
    }

    private fun takeGlobalString(global: String): String? {
        val runtime = v8Runtime ?: return null
        return runtime.withLock {
            try {
                if (it.getType(global) == V8Value.STRING) it.getString(global) else null
            } finally {
                it.addUndefined(global)
            }
        }
    }

    private fun initRuntime() {
        if (v8Runtime != null)
            return

        val stdin = constructCommonStdin()
        v8Runtime = V8.createV8Runtime()
        runV8(stdin)
    }

    private fun disposeRuntime() {
        loadedPlayerUrl = null
        val runtime = v8Runtime ?: return
        v8Runtime = null

        runtime.withLock {
            it.release(false)
        }
    }

    private fun releaseLater() {
        if (!isReleaseScheduled.compareAndSet(false, true)) {
            return
        }

        RxHelper.runAsync({ RxHelper.runAsync { releaseIfIdle() } }, RELEASE_IDLE_MS)
    }

    private fun releaseIfIdle() {
        try {
            synchronized(v8Lock) {
                if (SystemClock.elapsedRealtime() - lastUsedMs >= RELEASE_IDLE_MS) {
                    disposeRuntime()
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "Can't let go of the V8 runtime: ${e.message}")
        } finally {
            isReleaseScheduled.set(false)
        }

        if (v8Runtime != null) {
            releaseLater()
        }
    }
}
