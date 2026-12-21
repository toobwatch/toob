package watch.toob.tv.redesign.channel

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import watch.toob.common.misc.MotherActivity
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.ChannelScreen
import watch.toob.tv.redesign.ui.ToobScreenRoot

class ToobChannelActivity : MotherActivity() {
    private lateinit var controller: ChannelController
    private var created = false

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        window.setBackgroundDrawable(null)
        created = true
        controller = ChannelController(this)
        val state = controller.state
        val presenter = controller.presenter
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = Density(density = constraints.maxWidth / 960f, fontScale = 1f)
                CompositionLocalProvider(LocalDensity provides density) {
                    AppTheme {
                        ToobScreenRoot(onMenu = { card -> state.video(card)?.let(presenter::onVideoItemLongClicked) }) { bar ->
                            ChannelScreen(
                                state = state,
                                bar = bar,
                                onOpen = presenter::onVideoItemClicked,
                                onScrollEnd = presenter::onScrollEnd,
                                onSubscribe = controller::toggleSubscribe,
                                onSearch = { state.searchOpen = true },
                                onSubmitSearch = controller::submitSearch,
                                onClearSearch = controller::clearSearch,
                                onSort = { presenter.onSearchSettingsClicked() },
                                onBack = ::finish,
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
