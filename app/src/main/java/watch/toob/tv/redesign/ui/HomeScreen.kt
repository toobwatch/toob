@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.tv.material3.ExperimentalTvMaterial3Api

@Composable
fun HomeScreen(services: AppServices) {
    val account = services.account
    val memory = LocalContext.current.getSharedPreferences("toob_ui", android.content.Context.MODE_PRIVATE)
    var showSignIn by remember { mutableStateOf(!account.isSignedIn() && !services.childMode() && !memory.getBoolean("signin_skipped", false)) }
    var reload by remember { mutableIntStateOf(0) }
    val nav = remember { NavState() }
    val signedIn = remember(reload, showSignIn) { account.isSignedIn() }
    var childMode by remember { mutableStateOf(services.childMode()) }
    var largeHome by remember { mutableStateOf(services.largeHome()) }
    var hideShorts by remember { mutableStateOf(services.hideShorts()) }
    var knownAccount by remember { mutableStateOf(account.isSignedIn() to account.accountKey()) }
    val focused = LocalWindowInfo.current.isWindowFocused
    val intro = LocalIntro.current

    if (!intro.done) LaunchedEffect(intro, showSignIn) {
        intro.landsInBar = !showSignIn
        if (showSignIn) intro.contentReady = true
    }

    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        childMode = services.childMode()
        if (childMode) showSignIn = false
        largeHome = services.largeHome()
        narrowMargins = largeHome
        hideShorts = services.hideShorts()
        val now = account.isSignedIn() to account.accountKey()
        if (now == knownAccount) return@LaunchedEffect
        knownAccount = now
        if (now.first) showSignIn = false
        reload++
    }

    Box(Modifier.fillMaxSize().background(AppColors.Background)) {
        AnimatedContent(
            targetState = showSignIn,
            transitionSpec = {
                (fadeIn(tween(600, delayMillis = 150)) +
                    scaleIn(tween(700, easing = FastOutSlowInEasing), initialScale = 0.94f)) togetherWith
                    fadeOut(tween(350))
            },
            label = "screen",
        ) { signIn ->
            if (signIn) {
                SignInScreen(
                    account = account,
                    onSuccess = {
                        knownAccount = account.isSignedIn() to account.accountKey()
                        reload++
                        showSignIn = false
                    },
                    onSkip = { memory.edit().putBoolean("signin_skipped", true).apply(); showSignIn = false },
                )
            } else {
                CinemaApp(services, nav, reload, signedIn, childMode, largeHome, hideShorts, onSignIn = if (childMode) null else ({ showSignIn = true }))
            }
        }
    }
}
