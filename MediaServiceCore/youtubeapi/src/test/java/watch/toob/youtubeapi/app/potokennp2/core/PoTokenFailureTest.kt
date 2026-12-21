package watch.toob.youtubeapi.app.potokennp2.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PoTokenFailureTest {
    @Test
    fun aRefusedRequestIsItsHttpCode() {
        assertEquals("http_429", describePoTokenFailure(PoTokenException("Invalid response code: 429")))
    }

    @Test
    fun nothingInTimeIsATimeout() {
        assertEquals("timeout", describePoTokenFailure(PoTokenException("TvPoTokenWebView4: failed to initialize within the specified time")))
        assertEquals("timeout", describePoTokenFailure(UninitializedPropertyAccessException("lateinit property pot has not been initialized")))
    }

    @Test
    fun aMissingRequestKeyIsSaid() {
        assertEquals("no request key", describePoTokenFailure(PoTokenException("tv_config doesn't contain the BotGuard request key")))
    }

    @Test
    fun anyOtherIsItsClassOnly() {
        assertEquals("PoTokenException",
            describePoTokenFailure(PoTokenException("onObtainPoTokenError: identifier=CgtWaXNpdG9yRGF0YQ error=TypeError")))
        assertEquals("BadWebViewException", describePoTokenFailure(BadWebViewException("\"SyntaxError: Unexpected token\", source: x (1)")))
    }
}
