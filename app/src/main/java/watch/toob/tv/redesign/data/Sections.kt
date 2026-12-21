package watch.toob.tv.redesign.data

import kotlinx.coroutines.flow.Flow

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
}

interface SearchRepository {
    fun suggestions(query: String): Flow<List<String>>

    fun search(query: String): Flow<List<FeedRow>>
}

data class SettingsCategory(val id: String, val title: String)

interface SettingsRepository {
    fun categories(): List<SettingsCategory>

    fun open(category: SettingsCategory)
}
