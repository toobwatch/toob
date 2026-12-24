package watch.toob.tv.redesign.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

enum class SectionLayout {
    ROWS,

    GRID,
}

data class Section(
    val id: String,
    val title: String,
    val layout: SectionLayout,
    val requiresSignIn: Boolean,
)

object SectionIds {
    const val HOME = "home"
    const val SUBSCRIPTIONS = "subscriptions"
    const val HISTORY = "history"
    const val PLAYLISTS = "playlists"
    const val SHORTS = "shorts"
    const val MUSIC = "music"
    const val GAMING = "gaming"
    const val NEWS = "news"
    const val LIVE = "live"
    const val SPORTS = "sports"
}

interface SectionsRepository {
    fun sections(): List<Section>

    fun feed(section: Section): Flow<List<FeedRow>>

    fun fresh(section: Section): Flow<List<FeedRow>> = feed(section)

    fun keep(rows: List<FeedRow>) = Unit

    fun isHidden(card: VideoCard): Boolean = false
}

interface OwnRepository {
    fun channels(): List<VideoCard>

    fun favorites(): List<VideoCard>

    suspend fun complete(withChannels: Boolean = false)
}

interface SearchRepository {
    fun suggestions(query: String): Flow<List<String>>

    fun search(query: String): Flow<List<FeedRow>>

    fun playlists(query: String): Flow<List<VideoCard>> = flowOf(emptyList())

    fun isHidden(card: VideoCard): Boolean = false
}

data class SettingsCategory(val id: String, val title: String)

interface SettingsRepository {
    fun categories(): List<SettingsCategory>

    fun open(category: SettingsCategory)
}
