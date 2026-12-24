package watch.toob.tv.redesign.dialog

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.KeyEvent
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import watch.toob.mediaserviceinterfaces.data.CommentGroup
import watch.toob.mediaserviceinterfaces.data.CommentItem
import watch.toob.common.R
import watch.toob.common.app.models.data.Video
import watch.toob.common.app.models.playback.ui.CommentsReceiver
import watch.toob.common.app.models.playback.ui.OptionCategory
import watch.toob.common.app.models.playback.ui.OptionItem
import watch.toob.common.app.presenters.AppDialogPresenter
import watch.toob.common.app.presenters.PlaybackPresenter
import watch.toob.common.app.presenters.dialogs.menu.VideoMenuPresenter
import watch.toob.common.app.views.AppDialogView
import watch.toob.common.misc.DeviceKind
import watch.toob.common.misc.MotherActivity
import watch.toob.tv.redesign.phone.MenuVideo
import watch.toob.tv.redesign.phone.PhoneComments
import watch.toob.tv.redesign.phone.PhoneDialog
import watch.toob.tv.redesign.ui.AppTheme
import watch.toob.tv.redesign.ui.DIALOG_PANEL_DP
import watch.toob.tv.redesign.ui.NoticeOverlay
import watch.toob.tv.redesign.ui.ToobCommentsScreen
import watch.toob.tv.redesign.ui.ToobDialogScreen
import watch.toob.tv.redesign.ui.screenDensity
import watch.toob.tv.ui.playback.PlaybackFragment
import watch.toob.tv.ui.dialogs.AppDialogActivity
import java.util.WeakHashMap

private const val MARK = "●"

class ToobDialogActivity : MotherActivity(), AppDialogView {
    private lateinit var presenter: AppDialogPresenter
    private val state = DialogUiState()

    private sealed interface Source {
        class Page(val categories: List<OptionCategory>, val rowCategories: List<OptionCategory>) : Source
        class Category(val category: OptionCategory) : Source
    }

    private val sources = ArrayList<Source>()
    private var nextId = 1L
    private var transparent = false
    private var overlay = false
    private var viewId = 0
    private var paused = false
    private var handedOff = false
    private var closing = false
    private var videoMoved: PlaybackFragment? = null
    private var pendingParent: CommentCard? = null

    private val radioChoice = WeakHashMap<OptionCategory, OptionItem>()
    private val tvOnly by lazy { TvOnlyRows.titles(this) }

    private fun isTvOnly(title: CharSequence?): Boolean = tvOnly.isNotEmpty() && title != null && title.toString().trim() in tvOnly

    private fun optionsOf(category: OptionCategory): List<OptionItem> =
        if (tvOnly.isEmpty()) category.options else category.options.filterNot { isTvOnly(it.title) }

    override fun initTheme() {
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        presenter = AppDialogPresenter.instance(this)
        presenter.setView(this)
        if (DeviceKind.isTouch(this)) showTouchContent() else setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = screenDensity(constraints.maxWidth)
                CompositionLocalProvider(LocalDensity provides density) {
                    Box(Modifier.fillMaxSize()) {
                        if (state.comments.isNotEmpty()) {
                            ToobCommentsScreen(
                                state = state,
                                onReplies = ::openReplies,
                                onLike = { level, card -> level.receiver.onCommentLongClicked(card.source) },
                                onNearEnd = ::loadMoreComments,
                                onBack = ::back,
                            )
                        } else {
                            ToobDialogScreen(
                                state = state,
                                onActivate = ::activate,
                                onBack = ::back,
                                onClose = ::close,
                            )
                        }
                        AppTheme { NoticeOverlay() }
                    }
                }
            }
        }
        presenter.onViewInitialized()
        if (DeviceKind.isTouch(this)) return

        val decor = window.decorView
        decor.viewTreeObserver.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
            private var done = false
            override fun onDraw() {
                if (done) return
                done = true
                val listener = this
                decor.post {
                    decor.viewTreeObserver.removeOnDrawListener(listener)
                    moveVideoAside(decor.width)
                }
            }
        })
    }

    override fun applyFullscreenModeIfNeeded() {
        if (!DeviceKind.isTouch(this)) super.applyFullscreenModeIfNeeded()
    }

    private fun showTouchContent() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent {
            AppTheme {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val foot = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
                    val wide = maxWidth >= 700.dp || maxWidth > maxHeight
                    if (state.comments.isNotEmpty()) PhoneComments(
                        state, wide, foot, if (wide) null else commentsTop(maxWidth, maxHeight), playerVideo()?.let(::pictureOf), ::openReplies, { level, card -> level.receiver.onCommentLongClicked(card.source) }, ::loadMoreComments, ::back, ::close,
                    ) else PhoneDialog(state, wide, foot, ::menuVideo, ::activate, ::back, ::close)
                }
            }
        }
    }

    private fun playerVideo(): Video? = (PlaybackPresenter.instance(this).view as? PlaybackFragment)?.video

    private fun pictureOf(video: Video): String? =
        video.cardImageUrl?.takeIf { it.isNotBlank() } ?: video.videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    private fun menuVideo(title: String): MenuVideo? {
        val video = listOfNotNull(VideoMenuPresenter.sVideoHolder.get(), playerVideo()).firstOrNull { it.getTitle() == title } ?: return null
        val sub = video.getSecondTitle()?.toString()?.takeIf { it.isNotBlank() } ?: video.getAuthor().orEmpty()
        return MenuVideo(title, sub, pictureOf(video))
    }

    @Composable
    private fun commentsTop(width: Dp, height: Dp): Dp {
        val top = maxOf(WindowInsets.systemBars.asPaddingValues().calculateTopPadding(), WindowInsets.displayCutout.asPaddingValues().calculateTopPadding())
        val aspect = (PlaybackPresenter.instance(this).view as? PlaybackFragment)?.toobUi?.state?.aspect ?: (16f / 9f)
        return if (aspect < 1f) height * .4f else top + width * 9f / 16f
    }

    private fun moveVideoAside(screenWidth: Int) {
        if (closing || isFinishing || handedOff || overlay || screenWidth <= 0) return
        val player = PlaybackPresenter.instance(this).view as? PlaybackFragment ?: return
        if (!player.isAdded || player.activity == null || !player.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        player.fitVideoBeside((screenWidth * (960f - DIALOG_PANEL_DP) / 960f).toInt())
        videoMoved = player
    }

    private fun moveVideoBack() {
        videoMoved?.unfitVideo()
        videoMoved = null
    }

    override fun finishReally() {
        moveVideoBack()
        super.finishReally()
    }

    override fun onResume() {
        super.onResume()
        paused = false
    }

    override fun onPause() {
        super.onPause()
        paused = true
    }

    override fun onDestroy() {
        moveVideoBack()
        super.onDestroy()
        val shown = presenter.view
        if (shown === this || shown == null && isFinishing && !closing && !handedOff) {
            presenter.onViewDestroyed()
        }
    }

    override fun show(categories: List<OptionCategory>?, title: CharSequence?, isExpandable: Boolean, isTransparent: Boolean, isOverlay: Boolean, id: Int) {
        if (isFinishing || handedOff) return
        val cats = categories.orEmpty().filter { it.options != null }

        val commentsCategory = cats.firstOrNull { it.type == OptionCategory.TYPE_COMMENTS }
        val commentsReceiver = commentsCategory?.options?.firstOrNull()?.commentsReceiver
        if (commentsReceiver != null && state.levels.isEmpty()) {
            openComments(commentsReceiver, commentsCategory.title?.takeIf { it.isNotBlank() } ?: title)
            return
        }

        if (cats.any { it.type == OptionCategory.TYPE_CHAT || it.type == OptionCategory.TYPE_COMMENTS }) {
            handedOff = true
            startActivity(Intent(this, AppDialogActivity::class.java))
            finishReally()
            return
        }

        if (state.levels.isEmpty()) {
            transparent = isTransparent
            overlay = isOverlay
            state.overlay.value = isOverlay
            state.dimBackground.value = !isTransparent
        }
        viewId = id
        val dialogTitle = title?.toString().orEmpty()

        if (cats.size == 1 && (isExpandable || cats[0].type != OptionCategory.TYPE_SINGLE_SWITCH)) {
            val category = cats[0]
            if (category.type == OptionCategory.TYPE_SINGLE_BUTTON) {
                category.options.firstOrNull()?.onSelect(true)
                if (state.levels.isEmpty() && !isFinishing) close()
                return
            }
            val other = dialogTitle.isNotBlank() && category.title?.toString() == getString(R.string.player_other)
            push(categoryLevel(category, category.title?.toString()?.takeUnless { it.isBlank() || other } ?: dialogTitle), Source.Category(category))
        } else {
            val (level, rowCats) = pageLevel(cats, dialogTitle)
            push(level, Source.Page(cats, rowCats))
        }
    }

    override fun finish() {
        if (handedOff) {
            finishReally()
            return
        }
        if (isBackPressed && canGoBack()) {
            back()
            resetBackState()
            return
        }
        close()
    }

    override fun goBack() {
        back()
    }

    override fun clearBackstack() {
        while (state.levels.size > 1) {
            state.levels.removeAt(0)
            sources.removeAt(0)
        }
    }

    override fun refresh() {
        if (!closing && !isFinishing) state.levels.map { it.id }.forEach { refresh(it) }
    }

    override fun canGoBack(): Boolean = state.levels.size > 1 || state.comments.size > 1

    override fun isShown(): Boolean = !paused && !isFinishing

    override fun isTransparent(): Boolean = transparent

    override fun isOverlay(): Boolean = overlay

    override fun isPaused(): Boolean = paused

    override fun getViewId(): Int = viewId

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val navigation = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN ||
                code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT ||
                code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
        val menu = code == KeyEvent.KEYCODE_MENU
        if (overlay && (navigation || menu)) {
            if (event.action == KeyEvent.ACTION_DOWN) close()
            val view = PlaybackPresenter.instance(this).view
            val activity: Activity? = (view as? Fragment)?.activity
            activity?.dispatchKeyEvent(event)
            return true
        }
        if (menu) {
            if (event.action == KeyEvent.ACTION_DOWN) close()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun activate(index: Int) {
        val levelIndex = state.levels.lastIndex
        if (levelIndex < 0 || closing) return
        val level = state.levels[levelIndex]
        when (val source = sources[levelIndex]) {
            is Source.Page -> {
                val category = source.rowCategories.getOrNull(index) ?: return
                when (category.type) {
                    OptionCategory.TYPE_SINGLE_SWITCH -> {
                        val item = category.options.firstOrNull() ?: return
                        item.onSelect(!item.isSelected)
                        refresh(level.id)
                    }
                    OptionCategory.TYPE_SINGLE_BUTTON -> {
                        category.options.firstOrNull()?.onSelect(true)
                        refresh(level.id)
                    }
                    else -> push(categoryLevel(category, category.title?.toString().orEmpty()), Source.Category(category))
                }
            }
            is Source.Category -> {
                val category = source.category
                val item = optionsOf(category).getOrNull(index) ?: return
                when (category.type) {
                    OptionCategory.TYPE_RADIO_LIST -> {
                        radioChoice[category] = item
                        item.onSelect(true)
                        if (!closing && state.levels.lastOrNull()?.id == level.id) {
                            if (canGoBack()) pop() else refresh(level.id)
                        }
                    }
                    OptionCategory.TYPE_CHECKBOX_LIST -> {
                        toggleChecked(item, !item.isSelected)
                        refresh(level.id)
                    }
                    OptionCategory.TYPE_LONG_TEXT -> Unit
                    else -> {
                        if (category.type == OptionCategory.TYPE_SINGLE_SWITCH) item.onSelect(!item.isSelected) else item.onSelect(true)
                        refresh(level.id)
                    }
                }
            }
        }
    }

    private fun back() {
        if (state.comments.size > 1) {
            val top = state.comments.removeAt(state.comments.lastIndex)
            top.receiver.onFinish(top.backup())
            return
        }
        if (state.levels.size > 1) pop() else close()
    }

    private fun close() {
        if (closing) return
        closing = true
        for (i in state.comments.indices.reversed()) state.comments[i].let { it.receiver.onFinish(it.backup()) }
        presenter.onFinish()
        finishReally()
    }

    private fun openComments(receiver: CommentsReceiver, title: CharSequence?) {
        if (state.comments.isEmpty()) {
            transparent = true
            overlay = false
            state.overlay.value = false
            state.dimBackground.value = false
            state.videoTitle.value = title?.toString().orEmpty()
        }
        val level = CommentsLevel(nextId++, receiver, pendingParent)
        pendingParent = null
        receiver.setCallback(object : CommentsReceiver.Callback {
            override fun onCommentGroup(commentGroup: CommentGroup?) {
                runOnUiThread { level.addGroup(commentGroup) }
            }

            override fun onBackup(backup: CommentsReceiver.Backup?) {
                runOnUiThread {
                    val b = backup as? CommentsLevel.Backup
                    if (b != null) level.restore(b) else level.addGroup(null)
                }
            }

            override fun onSync(commentItem: CommentItem?) {
                runOnUiThread { level.sync(commentItem) }
            }
        })
        state.comments.add(level)
        receiver.onStart()
    }

    private fun openReplies(level: CommentsLevel, card: CommentCard) {
        if (closing || card.replies == null) return
        pendingParent = card
        level.receiver.onCommentClicked(card.source)
    }

    private fun loadMoreComments(level: CommentsLevel) {
        if (closing || !level.canLoadMore()) return
        level.loadingMore = true
        level.receiver.onLoadMore(level.lastGroup)
    }

    private fun toggleChecked(item: OptionItem, checked: Boolean) {
        if (checked) {
            item.required?.forEach { required ->
                if (!required.isSelected) {
                    watch.toob.sharedutils.helpers.MessageHelpers.showMessage(this, getString(R.string.require_checked, required.title))
                }
            }
            item.radio?.forEach { it.onSelect(false) }
        }
        item.onSelect(checked)
    }

    private fun push(level: DialogLevel, source: Source) {
        val parent = state.levels.lastOrNull()
        val crumb = when {
            parent == null -> if (viewId == AppDialogPresenter.UPDATE_DIALOG_ID) getString(watch.toob.tv.R.string.toob_update_kicker) else ""
            parent.breadcrumb.isEmpty() -> parent.title
            else -> parent.breadcrumb + " › " + parent.title
        }
        state.levels.add(level.copy(breadcrumb = crumb, kicker = if (parent == null || level.kind == LevelKind.CONFIRM) presenter.kicker?.toString() else null))
        sources.add(source)
    }

    private fun pop() {
        if (state.levels.size <= 1) return
        state.levels.removeAt(state.levels.lastIndex)
        sources.removeAt(sources.lastIndex)
        state.levels.lastOrNull()?.let { refresh(it.id) }
    }

    private fun refresh(id: Long) {
        val index = state.levels.indexOfFirst { it.id == id }
        if (index < 0) return
        val old = state.levels[index]
        val rebuilt = when (val source = sources[index]) {
            is Source.Page -> pageLevel(source.categories, old.title).first
            is Source.Category -> categoryLevel(source.category, old.title)
        }
        state.levels[index] = rebuilt.copy(id = old.id, breadcrumb = old.breadcrumb, initialFocus = old.initialFocus, kicker = old.kicker)
    }

    private fun pageLevel(categories: List<OptionCategory>, title: String): Pair<DialogLevel, List<OptionCategory>> {
        val rows = ArrayList<DialogRow>()
        val rowCats = ArrayList<OptionCategory>()
        for (category in categories) {
            if (isTvOnly(category.title) || category.options.isNotEmpty() && optionsOf(category).isEmpty()) continue
            val row = rowFor(category) ?: continue
            rows.add(row)
            rowCats.add(category)
        }
        return DialogLevel(id = nextId++, title = title, breadcrumb = "", kind = LevelKind.LIST, rows = rows) to rowCats
    }

    private fun rowFor(category: OptionCategory): DialogRow? {
        val title = category.title?.toString().orEmpty()
        val options = optionsOf(category)
        return when (category.type) {
            OptionCategory.TYPE_RADIO_LIST -> DialogRow.Drill(title, null, selectedRadio(category)?.title?.toString())
            OptionCategory.TYPE_CHECKBOX_LIST -> DialogRow.Drill(title, null, getString(watch.toob.tv.R.string.toob_n_of_m_active, options.count { it.isSelected }, options.size))
            OptionCategory.TYPE_SINGLE_SWITCH -> options.firstOrNull()?.let { DialogRow.Switch(it.title?.toString().orEmpty(), it.description?.toString(), it.isSelected) }
            OptionCategory.TYPE_SINGLE_BUTTON -> options.firstOrNull()?.let { DialogRow.Action(it.title?.toString().orEmpty(), it.description?.toString()) }
            else -> DialogRow.Drill(title, null, null)
        }
    }

    private fun markOf(item: OptionItem): Int? {
        val title = item.title as? Spanned ?: return null
        return if (title.startsWith(MARK)) title.getSpans(0, MARK.length, ForegroundColorSpan::class.java).firstOrNull()?.foregroundColor else null
    }

    private fun selectedRadio(category: OptionCategory): OptionItem? =
        radioChoice[category]?.takeIf { it in category.options } ?: category.options.firstOrNull { it.isSelected }

    private fun categoryLevel(category: OptionCategory, title: String): DialogLevel {
        val options = optionsOf(category)
        fun text(item: OptionItem) = item.title?.toString().orEmpty().let { if (markOf(item) != null) it.removePrefix(MARK).trim() else it }
        fun desc(item: OptionItem) = item.description?.toString()
        return when (category.type) {
            OptionCategory.TYPE_RADIO_LIST -> {
                val selected = selectedRadio(category)
                DialogLevel(nextId++, title, "", LevelKind.RADIO,
                    options.map { DialogRow.Choice(text(it), desc(it), it === selected) },
                    initialFocus = options.indexOf(selected).coerceAtLeast(0))
            }
            OptionCategory.TYPE_CHECKBOX_LIST ->
                DialogLevel(nextId++, title, "", LevelKind.CHECKS, options.map { DialogRow.Check(text(it), desc(it), it.isSelected, markOf(it)) })
            OptionCategory.TYPE_LONG_TEXT ->
                DialogLevel(nextId++, title, "", LevelKind.TEXT, emptyList(), text = options.firstOrNull()?.let(::text).orEmpty())
            OptionCategory.TYPE_SINGLE_SWITCH ->
                DialogLevel(nextId++, title, "", LevelKind.LIST, options.map { DialogRow.Switch(text(it), desc(it), it.isSelected) })
            else -> {
                val confirm = options.size == 2 && text(options[0]) == getString(R.string.cancel)
                DialogLevel(nextId++, title, "", if (confirm) LevelKind.CONFIRM else LevelKind.LIST,
                    options.map { DialogRow.Action(text(it), if (confirm) null else desc(it), mark = markOf(it)) },
                    text = if (confirm) desc(options[0]).orEmpty() else "")
            }
        }
    }
}
