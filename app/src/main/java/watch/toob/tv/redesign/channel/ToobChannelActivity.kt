package watch.toob.tv.redesign.channel

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import watch.toob.common.misc.MotherActivity
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.ChannelScreen
import watch.toob.tv.redesign.ui.ToobScreenRoot
import watch.toob.tv.redesign.ui.screenDensity
import watch.toob.tv.redesign.youtube.BackendInit

class ToobChannelActivity : MotherActivity() {
    private lateinit var controller: ChannelController
    private var created = false

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        BackendInit.ensure(this)
        window.setBackgroundDrawable(null)
        created = true
        controller = ChannelController(this)
        val state = controller.state
        val presenter = controller.presenter
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = screenDensity(constraints.maxWidth)
                CompositionLocalProvider(LocalDensity provides density) {
                    AppTheme {
                        ToobScreenRoot(onMenu = controller::openMenu) { bar ->
                            ChannelScreen(
                                state = state,
                                bar = bar,
                                onOpen = presenter::onVideoItemClicked,
                                onScrollEnd = presenter::onScrollEnd,
                                onSubscribe = { if (state.blocked) controller.unblock() else controller.toggleSubscribe() },
                                onSearch = { state.searchOpen = true },
                                onSubmitSearch = controller::submitSearch,
                                onClearSearch = controller::clearSearch,
                                onSort = { presenter.onSearchSettingsClicked() },
                                onBack = ::finish,
                                onRetry = controller::retry,
                            )
                        }
                    }
                }
            }
        }
        controller.start()
    }

    override fun onResume() {
        super.onResume()
        getViewManager().addTop(this)
        if (!created) controller.resume()
        created = false
    }

    override fun onDestroy() {
        super.onDestroy()
        controller.release()
    }

    override fun finish() {
        finishReally()
    }

    override fun finishReally() {
        getViewManager().startParentView(this)
        super.finishReally()
        controller.finish()
    }
}
