package watch.toob.tv.redesign.search

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.data.VideoGroup
import watch.toob.common.app.models.search.MediaServiceSearchTagProvider
import watch.toob.common.app.models.search.vineyard.Tag
import watch.toob.common.app.presenters.AddDevicePresenter
import watch.toob.common.app.presenters.SearchPresenter
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter
import watch.toob.common.app.views.SearchView
import watch.toob.common.misc.MotherActivity
import watch.toob.common.prefs.GeneralData
import watch.toob.common.prefs.MainUIData
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.SearchEntry
import watch.toob.tv.redesign.ui.SearchPage
import watch.toob.tv.redesign.ui.screenDensity
import watch.toob.tv.redesign.ui.narrowMargins
import watch.toob.tv.redesign.youtube.BackendInit
import watch.toob.tv.redesign.youtube.VideoPlaybackLauncher
import watch.toob.tv.redesign.youtube.YouTubeFeedRepository
import watch.toob.tv.redesign.youtube.applyTitle
import watch.toob.tv.ui.common.keyhandler.DoubleBackManager2

class ToobSearchActivity : MotherActivity(), SearchView {
    private lateinit var presenter: SearchPresenter
    private lateinit var voice: VoiceInput
    private val doubleBack by lazy { DoubleBackManager2(this) }
    private var entry by mutableStateOf(SearchEntry())
    private var query = ""
    private var created = false
    private var finished = false

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)
        BackendInit.ensure(this)
        window.setBackgroundDrawable(null)
        created = true
        narrowMargins = MainUIData.instance(this).homeLayout == MainUIData.HOME_LAYOUT_LARGE
        voice = VoiceInput(this)
        val repository = YouTubeFeedRepository(this)
        val launcher = VideoPlaybackLauncher(this, repository)
        presenter = SearchPresenter.instance(this)
        presenter.setView(this)
        presenter.onViewInitialized()
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = screenDensity(constraints.maxWidth)
                CompositionLocalProvider(LocalDensity provides density) {
                    AppTheme {
                        SearchPage(
                            search = repository,
                            entry = entry,
                            voice = voice,
                            onQuery = { query = it },
                            onOpen = launcher::play,
                            onMenu = { card -> repository.mediaItem(card.key)?.let { VideoMenuPresenter.instance(this@ToobSearchActivity).showMenu(Video.from(it).also(::applyTitle)) } },
                            onBack = ::finish,
                            onConnect = { AddDevicePresenter.instance(this@ToobSearchActivity).start() },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        voice.refresh()
        if (finished) return
        getViewManager().addTop(this)
        if (!created) presenter.onViewResumed()
        created = false
    }

    override fun onPause() {
        voice.pause()
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        voice.stop()
        val shown = presenter.view
        if (!finished && (shown == null || shown === this)) presenter.onViewDestroyed()
    }

    override fun finish() {
        if (GeneralData.instance(this).searchExitShortcut == GeneralData.EXIT_DOUBLE_BACK) doubleBack.enableDoubleBackExit(::finishReally)
        else finishReally()
    }

    override fun finishReally() {
        if (finished) return
        finished = true
        getViewManager().startParentView(this)
        super.finishReally()
        presenter.onFinish()
    }

    override fun startSearch(searchText: String?) = open(SearchEntry(text = searchText?.trim().orEmpty(), play = presenter.takeStartPlay()))

    override fun startVoiceRecognition() = open(SearchEntry(voice = true))

    override fun getSearchText(): String = query

    override fun updateSearch(group: VideoGroup?) = Unit

    override fun clearSearch() = Unit

    override fun clearSearchTags() = Unit

    override fun removeSearchTag(tag: Tag?) = Unit

    override fun setTagsProvider(provider: MediaServiceSearchTagProvider?) = Unit

    override fun showProgressBar(show: Boolean) = Unit

    private fun open(next: SearchEntry) {
        voice.stop()
        query = next.text
        entry = next
    }
}
