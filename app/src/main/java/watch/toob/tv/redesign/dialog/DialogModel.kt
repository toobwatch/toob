package watch.toob.tv.redesign.dialog

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateList

enum class LevelKind {
    LIST,
    RADIO,
    CHECKS,
    TEXT,
    CONFIRM,
}

@Immutable
sealed interface DialogRow {
    val title: String
    val description: String?
    val mark: Int? get() = null

    data class Drill(override val title: String, override val description: String?, val value: String?) : DialogRow

    data class Switch(override val title: String, override val description: String?, val checked: Boolean) : DialogRow

    data class Action(override val title: String, override val description: String?, val destructive: Boolean = false, override val mark: Int? = null) : DialogRow

    data class Choice(override val title: String, override val description: String?, val selected: Boolean) : DialogRow

    data class Check(override val title: String, override val description: String?, val checked: Boolean, override val mark: Int? = null) : DialogRow
}

@Immutable
data class DialogLevel(
    val id: Long,
    val title: String,
    val breadcrumb: String,
    val kind: LevelKind,
    val rows: List<DialogRow>,
    val text: String = "",
    val initialFocus: Int = 0,
    val kicker: String? = null,
)

class DialogUiState {
    val levels: SnapshotStateList<DialogLevel> = mutableStateListOf()

    val overlay = mutableStateOf(false)

    val dimBackground = mutableStateOf(true)

    val comments: SnapshotStateList<CommentsLevel> = mutableStateListOf()

    val videoTitle = mutableStateOf("")
}
