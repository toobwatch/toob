package watch.toob.youtubeapi.search.v2.gen

import watch.toob.youtubeapi.common.models.gen.ItemWrapper
import watch.toob.youtubeapi.next.v2.gen.getContinuationToken
import watch.toob.youtubeapi.next.v2.gen.getItemWrappers
import watch.toob.youtubeapi.next.v2.gen.getTitle

internal fun SearchResult.getNextPageKey() = getContents()?.firstOrNull()?.shelfRenderer?.getContinuationToken()
internal fun SearchResult.getItemWrappers(): List<ItemWrapper?>? = getContents()?.firstOrNull()?.shelfRenderer?.getItemWrappers()
internal fun SearchResult.getSections(): List<SearchSection?>? = getContents()?.mapNotNull {
    SearchSection(
        it?.shelfRenderer?.getTitle(),
        it?.shelfRenderer?.getContinuationToken(),
        it?.shelfRenderer?.getItemWrappers()
    )
}
private fun SearchResult.getContents() = contents?.sectionListRenderer?.contents