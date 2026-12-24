package watch.toob.youtubeapi.browse.v2.gen

import watch.toob.sharedutils.helpers.Helpers
import watch.toob.googlecommon.common.helpers.YouTubeHelper
import watch.toob.youtubeapi.common.models.gen.CommandExecutorCommand
import watch.toob.youtubeapi.common.models.gen.ItemWrapper
import watch.toob.youtubeapi.common.models.gen.ShowSheetCommand
import watch.toob.youtubeapi.common.models.gen.ThumbnailItem
import watch.toob.youtubeapi.common.models.gen.getBrowseId
import watch.toob.youtubeapi.common.models.gen.getContinuationToken
import watch.toob.youtubeapi.common.models.gen.getFeedbackToken
import watch.toob.youtubeapi.common.models.gen.getParams
import watch.toob.youtubeapi.common.models.gen.getFeedbackTokens
import watch.toob.youtubeapi.common.models.gen.getItems
import watch.toob.youtubeapi.common.models.gen.getSubtitle
import watch.toob.youtubeapi.common.models.gen.getSuggestToken
import watch.toob.youtubeapi.common.models.gen.getText
import watch.toob.youtubeapi.common.models.gen.getTitle
import watch.toob.youtubeapi.common.models.gen.isLive
import watch.toob.youtubeapi.common.models.gen.isUpcoming
import watch.toob.youtubeapi.next.v2.gen.EngagementPanel
import watch.toob.youtubeapi.next.v2.gen.getChannelName
import watch.toob.youtubeapi.next.v2.gen.getContinuationToken
import watch.toob.youtubeapi.next.v2.gen.getItemWrappers
import watch.toob.youtubeapi.next.v2.gen.getPublishDate
import watch.toob.youtubeapi.next.v2.gen.getTitle
import watch.toob.youtubeapi.next.v2.gen.getViews
import watch.toob.youtubeapi.next.v2.gen.containsShorts

internal fun BrowseResult.getItems(): List<ItemWrapper?>? = getRootTab()?.getItems()
internal fun BrowseResult.getLiveItems(): List<ItemWrapper?>? =
    getItems()?.filter { it?.isLive() == true || it?.isUpcoming() == true }?.sortedByDescending { it?.isLive() }
internal fun BrowseResult.getPastLiveItems(maxItems: Int = -1): List<ItemWrapper?>? =
    getItems()?.filter { it != null && !it.isLive() && !it.isUpcoming() }?.let { if (maxItems > 0) it.take(maxItems) else it }
internal fun BrowseResult.getShortItems(): List<ItemWrapper?>? = getRootTab()?.getShortItems()
internal fun BrowseResult.getNestedShelves(): List<ShelfListWrapper?>? = getRootTab()?.getNestedShelves()
internal fun BrowseResult.getContinuationToken(): String? = getRootTab()?.getContinuationToken()
internal fun BrowseResult.getTabs(): List<TabRenderer?>? = (contents?.twoColumnBrowseResultsRenderer ?: contents?.singleColumnBrowseResultsRenderer)
    ?.tabs?.mapNotNull { it?.tabRenderer ?: it?.expandableTabRenderer }
internal fun BrowseResult.getSections(): List<RichSectionRenderer?>? = getRootTab()?.getSections()
internal fun BrowseResult.getChips(): List<ChipItemWrapper?>? = getRootTab()?.getChips()
internal fun BrowseResult.getTitle(): String? =
    getRootTab()?.title ?: (header?.playlistHeaderRenderer ?: header?.musicHeaderRenderer)?.getTitle() ?: getChips()?.getOrNull(0)?.getTitle()
internal fun BrowseResult.isPlaylist(): Boolean = header?.playlistHeaderRenderer != null
internal fun BrowseResult.isHome(): Boolean = getTabs()?.getOrNull(0)?.getItems() != null
internal fun BrowseResult.getRedirectBrowseId(): String? = onResponseReceivedActions?.firstNotNullOfOrNull { it?.navigateAction?.endpoint?.getBrowseId() }
private fun BrowseResult.getRootTab() = getTabs()?.firstNotNullOfOrNull { if (it?.content != null) it else null }

private const val TAB_STYLE_NEW_CONTENT = "NEW_CONTENT"

internal fun TabRenderer.getItems(): List<ItemWrapper?>? = getListRenderer()?.getItems()
    ?: getGridRenderer()?.getItems() ?: getTVGridRenderer()?.getItems() ?: getTVListRenderer()?.getItems()
internal fun TabRenderer.getShortItems(): List<ItemWrapper?>? = getGridRenderer()?.getShortItems() ?: getTVListRenderer()?.getShortItems()
internal fun TabRenderer.getContinuationToken(): String? = getListRenderer()?.getContinuationToken()
    ?: getGridRenderer()?.getContinuationToken()
    ?: getTVGridRenderer()?.getContinuationToken()
    ?: getTVListRenderer()?.getContinuationToken()
internal fun TabRenderer.getTitle(): String? = title
internal fun TabRenderer.getBrowseId(): String? = endpoint?.getBrowseId()
internal fun TabRenderer.getReloadToken(): String? = content?.tvSurfaceContentRenderer?.continuation?.getContinuationToken()
internal fun TabRenderer.getParams(): String? = endpoint?.getParams()
internal fun TabRenderer.getThumbnails(): ThumbnailItem? = thumbnail
internal fun TabRenderer.hasNewContent(): Boolean = presentationStyle?.style == TAB_STYLE_NEW_CONTENT
internal fun TabRenderer.getNestedShelves(): List<ShelfListWrapper?>? = getListRenderer()?.getNestedShelves()
internal fun TabRenderer.getSections(): List<RichSectionRenderer?>? = getGridRenderer()?.getSections()
internal fun TabRenderer.getChips(): List<ChipItemWrapper?>? = getGridRenderer()?.getChips()
private fun TabRenderer.getListRenderer() = content?.sectionListRenderer
private fun TabRenderer.getGridRenderer() = content?.richGridRenderer
private fun TabRenderer.getTVGridRenderer() = content?.tvSurfaceContentRenderer?.content?.gridRenderer
internal fun TabRenderer.getTVListRenderer() = content?.tvSurfaceContentRenderer?.content?.sectionListRenderer

private const val CONTINUATION_HEADER = "RELOAD_CONTINUATION_SLOT_HEADER"

internal fun ContinuationResult.getItems(): List<ItemWrapper?>? = getContinuations()?.flatMap { it?.getItems() ?: listOfNotNull(it?.getItem()) }
internal fun ContinuationResult.getContinuationToken(): String? =
    getContinuations()?.firstNotNullOfOrNull { it?.getContinuationToken() }
    ?: getContinuations()?.lastOrNull()?.getContinuationToken()
internal fun ContinuationResult.getSections(): List<RichSectionRenderer?>? = getContinuations()?.mapNotNull { it?.richSectionRenderer }
private fun ContinuationResult.getContinuations() = onResponseReceivedActions?.firstNotNullOfOrNull {
        it?.appendContinuationItemsAction?.continuationItems
            ?: it?.reloadContinuationItemsCommand?.let { if (it.slot != CONTINUATION_HEADER) it.continuationItems else null }
    }

internal fun RichSectionRenderer.getTitle(): String? = content?.richShelfRenderer?.title?.getText()
internal fun RichSectionRenderer.getItems(): List<ItemWrapper?>? = getContents()?.mapNotNull { it?.richItemRenderer?.content }
internal fun RichSectionRenderer.getContinuationToken(): String? = getContents()?.lastOrNull()?.continuationItemRenderer?.getContinuationToken()
private fun RichSectionRenderer.getContents() = content?.richShelfRenderer?.contents

internal fun ShelfListWrapper.getTitle(): String? = getFirstShelfRenderer()?.title?.getText()
internal fun ShelfListWrapper.getItems(): List<ItemWrapper?>? = getContents()?.getItems()
internal fun ShelfListWrapper.getShortItems(): List<ItemWrapper?>? =
    getContents()?.firstNotNullOfOrNull { if (it?.containsShorts() == true) it.getItems() else null }
internal fun ShelfListWrapper.getContinuationToken() = getContents()?.lastOrNull()?.getContinuationToken() ?: continuations?.getContinuationToken()
internal fun ShelfListWrapper.getBrowseId() = getFirstShelfRenderer()?.endpoint?.getBrowseId()
internal fun ShelfListWrapper.getParams() = getFirstShelfRenderer()?.endpoint?.getParams()
private fun ShelfListWrapper.getContents() = contents
private fun ShelfListWrapper.getFirstShelfRenderer() = contents?.firstNotNullOfOrNull { it?.shelfRenderer }
private fun ShelfListWrapper.getFirstGridRenderer() = contents?.firstNotNullOfOrNull { it?.gridRenderer }

internal fun SectionListRenderer.getItems(): List<ItemWrapper?>? =
    getContents()?.flatMap { it?.getItems() ?: emptyList() }
internal fun SectionListRenderer.getNestedShelves(): List<ShelfListWrapper?>? = getContents()?.mapNotNull { it?.itemSectionRenderer }
internal fun SectionListRenderer.getContinuationToken(): String? = getContents()?.firstNotNullOfOrNull { it?.getContinuationToken() }
private fun SectionListRenderer.getContents() = contents

internal fun GridRenderer.getTitle(): String? = showMoreText?.getText() ?: showFewerText?.getText()
internal fun GridRenderer.getItems(): List<ItemWrapper?>? = items
internal fun GridRenderer.getContinuationToken() = continuations?.getContinuationToken() ?: items?.lastOrNull()?.getContinuationToken()

internal fun RichGridRenderer.getItems(): List<ItemWrapper?>? = getContents()?.mapNotNull { it?.getItem() }
internal fun RichGridRenderer.getContinuationToken(): String? = getContents()?.lastOrNull()?.getContinuationToken()
internal fun RichGridRenderer.getShortItems(): List<ItemWrapper?>? = getContents()?.flatMap { it?.getItems() ?: emptyList() }
internal fun RichGridRenderer.getSections(): List<RichSectionRenderer?>? = getContents()?.mapNotNull { it?.richSectionRenderer }
internal fun RichGridRenderer.getChips() = header?.feedFilterChipBarRenderer?.getChips() ?: header?.chipBarViewModel?.getChips()
private fun RichGridRenderer.getContents() = contents

internal fun FeedFilterChipBarRenderer.getChips(): List<ChipItemWrapper?>? = contents

internal fun ChipCloudChipRenderer.getTitle(): String? = text?.getText()
internal fun ChipCloudChipRenderer.getContinuationToken() = navigationEndpoint?.continuationCommand?.token

private const val CHIP_TYPE_DROP_DOWN = "CHIP_VIEW_MODEL_DISPLAY_TYPE_DROP_DOWN"
private const val CHIP_TYPE_UNSPECIFIED = "CHIP_VIEW_MODEL_DISPLAY_TYPE_UNSPECIFIED"

internal fun ChipBarViewModel.getChips(): List<ChipItemWrapper?>? = chips?.let {
    it.firstOrNull()?.chipViewModel?.tapCommand?.innertubeCommand?.getItems()
} ?: chips

internal fun ChipViewModel.getTitle() = text
internal fun ChipViewModel.getContinuationToken() = tapCommand?.innertubeCommand?.getContinuationToken()

internal fun ListItemViewModel.getTitle() = title?.getText()
internal fun ListItemViewModel.getContinuationToken() = rendererContext?.getContinuationToken()
internal fun ListItemViewModel.getFeedbackToken() = rendererContext?.getFeedbackToken()

internal fun ChipItemWrapper.getShelfItems() = chipCloudChipRenderer?.content?.sectionListRenderer?.contents?.map { it?.shelfRenderer }
internal fun ChipItemWrapper.getTitle() = chipCloudChipRenderer?.getTitle() ?: chipViewModel?.getTitle() ?: listItemViewModel?.getTitle()
internal fun ChipItemWrapper.getContinuationToken() = chipCloudChipRenderer?.getContinuationToken()
    ?: chipViewModel?.getContinuationToken()
    ?: listItemViewModel?.getContinuationToken()
internal fun ChipItemWrapper.getFeedbackToken() = listItemViewModel?.getFeedbackToken()

internal fun SectionWrapper.getItem() = richItemRenderer?.content ?: playlistVideoRenderer?.let { ItemWrapper(playlistVideoRenderer = it) }
    ?: gridPlaylistRenderer?.let { ItemWrapper(gridPlaylistRenderer = it) } ?: gridVideoRenderer?.let { ItemWrapper(gridVideoRenderer = it) }

internal fun SectionWrapper.getItems() = itemSectionRenderer?.getItems() ?: richSectionRenderer?.getItems() ?: gridRenderer?.items
internal fun SectionWrapper.getTitle() = itemSectionRenderer?.getTitle() ?: richSectionRenderer?.getTitle()
internal fun SectionWrapper.getContinuationToken() = continuationItemRenderer?.getContinuationToken() ?: itemSectionRenderer?.getContinuationToken()

internal fun ContinuationItemRenderer.getContinuationToken() = continuationEndpoint?.continuationCommand?.token

private const val GUIDE_STYLE_NEW_CONTENT = "GUIDE_ENTRY_PRESENTATION_STYLE_NEW_CONTENT"
private const val GUIDE_STYLE_NONE = "GUIDE_ENTRY_PRESENTATION_STYLE_NONE"

internal fun GuideResult.getFirstSubs(): List<GuideItem?>? = getSubsRoot()?.items?.mapNotNull { it?.guideEntryRenderer }
internal fun GuideResult.getCollapsibleSubs(): List<GuideItem?>? =
    getSubsRoot()?.items?.firstNotNullOfOrNull { it?.guideCollapsibleEntryRenderer }?.expandableItems?.mapNotNull { it?.guideEntryRenderer }
internal fun GuideResult.getRecommended(): List<GuideItem?>? = items?.mapNotNull { it?.guideSectionRenderer }?.getOrNull(1)?.items?.mapNotNull { it?.guideEntryRenderer }
internal fun GuideResult.getSuggestToken(): String? = responseContext?.getSuggestToken()
private fun GuideResult.getSubsRoot() = items?.firstNotNullOfOrNull { it?.guideSubscriptionsSectionRenderer }

internal fun GuideItem.getBrowseId() = navigationEndpoint?.getBrowseId()
internal fun GuideItem.getParams() = navigationEndpoint?.getParams()
internal fun GuideItem.getThumbnails() = thumbnail
internal fun GuideItem.getTitle() = formattedTitle?.getText()
internal fun GuideItem.hasNewContent() = presentationStyle == GUIDE_STYLE_NEW_CONTENT
internal fun GuideItem.isLive() = badges?.liveBroadcasting

internal fun BrowseResultKids.getSections(): List<AnchoredSectionRenderer?>? = contents?.kidsHomeScreenRenderer?.anchors?.mapNotNull { it?.anchoredSectionRenderer }
internal fun BrowseResultKids.getRootSection(): AnchoredSectionRenderer? = getSections()?.getOrNull(0)
internal fun AnchoredSectionRenderer.getItems(): List<ItemWrapper?>? = content?.sectionListRenderer?.contents?.getOrNull(0)?.itemSectionRenderer?.contents
internal fun AnchoredSectionRenderer.getTitle(): String? = title
internal fun AnchoredSectionRenderer.getBrowseId(): String? = navigationEndpoint?.getBrowseId()
internal fun AnchoredSectionRenderer.getParams(): String? = navigationEndpoint?.getParams()

private fun ReelResult.getWatchEndpoint(): ReelWatchEndpoint? = replacementEndpoint?.reelWatchEndpoint
private fun ReelResult.getPlayerHeader(): ReelPlayerHeaderRenderer? = overlay?.reelPlayerOverlayRenderer?.reelPlayerHeaderSupportedRenderers?.reelPlayerHeaderRenderer
internal fun ReelResult.getVideoId(): String? = getWatchEndpoint()?.videoId
internal fun ReelResult.getTitle(): String? = getPlayerHeader()?.reelTitleOnClickCommand?.getTitle() ?: getVideoInfo()?.getTitle()
internal fun ReelResult.getSubtitle(): CharSequence? = getPlayerHeader()?.reelTitleOnClickCommand?.getSubtitle() ?:
    YouTubeHelper.createInfo(getVideoInfo()?.getChannelName(), getVideoInfo()?.getViews(), getVideoInfo()?.getPublishDate())
private fun ReelResult.getVideoInfo(): EngagementPanel? = engagementPanels?.firstNotNullOfOrNull { if (it?.getTitle() != null) it else null }
internal fun ReelResult.getChannelName(): String? = getPlayerHeader()?.channelTitleText?.getText()
private fun ReelResult.getUploadDate(): String? = getPlayerHeader()?.timestampText?.getText()
internal fun ReelResult.getThumbnails(): ThumbnailItem? = getWatchEndpoint()?.thumbnail
internal fun ReelResult.getBrowseId(): String? = getPlayerHeader()?.channelNavigationEndpoint?.getBrowseId()
internal fun ReelResult.getFeedbackTokens(): List<String?>? = overlay?.reelPlayerOverlayRenderer?.menu?.getFeedbackTokens()
internal fun ReelResult.getContinuationToken(): String? = sequenceContinuation ?: continuationEndpoint?.continuationCommand?.token

internal fun ReelContinuationResult.getItems(): List<ReelWatchEndpoint?>? = entries?.mapNotNull { it?.command?.reelWatchEndpoint }
internal fun ReelContinuationResult.getContinuationToken(): String? = continuation ?: continuationEndpoint?.continuationCommand?.token

private const val AD_CHANNEL_NAME = "Video ad upload channel"

internal fun isAdChannelName(name: CharSequence?): Boolean = name?.contains(AD_CHANNEL_NAME, ignoreCase = true) == true
internal fun ReelResult.isAd(): Boolean = getWatchEndpoint()?.isAd() == true || isAdChannelName(getChannelName()) || isAdChannelName(getSubtitle())

internal fun ReelWatchEndpoint.isAd(): Boolean = adClientParams != null && adClientParams.isAd != false
internal fun ReelWatchEndpoint.getVideoId(): String? = videoId
internal fun ReelWatchEndpoint.getThumbnails(): ThumbnailItem? = thumbnail
internal fun ReelWatchEndpoint.getStyle(): String? = overlay?.reelPlayerOverlayRenderer?.style

private const val SUBSCRIPTIONS_BROWSE_ID = "FEsubscriptions"

internal fun BrowseResultTV.getShelves(): List<Shelf?>? = getContent()?.sectionListRenderer?.contents
    ?.filter { it?.shelfRenderer != null }
    ?.let {
        val (first, rest) = it.partition {
            val params = it?.shelfRenderer?.endpoint?.getParams()
            params != null && Helpers.startsWithAny(
                params,
                "EgZ2aWRlb3MYAyACOAJwA",
                "EgZ2aWRlb3MYAyAAcA",
                "EgZ2aWRlb3MYAyACOARwA"
            )
        }

        if (first.isEmpty()) return@let it

        val (shorts, other) = rest.partition {
            it?.shelfRenderer?.containsShorts() == true
        }

        first + shorts + other
    }
internal fun BrowseResultTV.getItems(): List<ItemWrapper?>? = getContent()?.gridRenderer?.items
    ?: getContent()?.twoColumnRenderer?.rightColumn?.playlistVideoListRenderer?.contents
    ?: getSubscriptionsTab()?.getItems()
    ?: getShelves()?.getOrNull(0)?.getItems()
internal fun BrowseResultTV.getShortItems(): List<ItemWrapper?>? = getSubscriptionsTab()?.getShortItems()
internal fun BrowseResultTV.getContinuationToken(): String? = getSubscriptionsTab()?.getContinuationToken()
    ?: getContent()?.twoColumnRenderer?.rightColumn?.playlistVideoListRenderer?.continuations?.getContinuationToken()
    ?: getContent()?.sectionListRenderer?.continuations?.getContinuationToken()
    ?: getShelves()?.getOrNull(0)?.getContinuationToken()
    ?: getContent()?.gridRenderer?.getContinuationToken()
internal fun BrowseResultTV.getTabs() = getSections()?.getOrNull(0)?.tvSecondaryNavSectionRenderer?.tabs?.mapNotNull { it.tabRenderer ?: it.expandableTabRenderer }
private fun BrowseResultTV.getContent() = contents?.tvBrowseRenderer?.content?.tvSurfaceContentRenderer?.content
private fun BrowseResultTV.getSections() = contents?.tvBrowseRenderer?.content?.tvSecondaryNavRenderer?.sections
private fun BrowseResultTV.getSubscriptionsTab() = getTabs()?.firstOrNull { it.getBrowseId() == SUBSCRIPTIONS_BROWSE_ID } ?: getTabs()?.getOrNull(0)

internal fun Shelf.getTitle(): String? = shelfRenderer?.getTitle() ?: gridRenderer?.getTitle()
internal fun Shelf.getItems(): List<ItemWrapper?>? = shelfRenderer?.getItemWrappers()
    ?: channelFeaturedContentRenderer?.items
    ?: gridRenderer?.items
    ?: playlistVideoListRenderer?.contents
    ?: videoRenderer?.let { listOf(ItemWrapper(videoRenderer = it)) }
    ?: playlistRenderer?.let { listOf(ItemWrapper(playlistRenderer = it)) }
internal fun Shelf.getContinuationToken(): String? = shelfRenderer?.getContinuationToken()
    ?: (gridRenderer ?: shelfRenderer?.content?.gridRenderer)?.getContinuationToken()
    ?: playlistVideoListRenderer?.getContinuationToken()
internal fun Shelf.containsShorts(): Boolean = shelfRenderer?.containsShorts() == true

private const val TV_SHELVE_ROW_SIZE = 3

internal fun List<Shelf?>.getItems(): List<ItemWrapper?> {
    val hasParts = any { it?.getItems()?.size == TV_SHELVE_ROW_SIZE }
    return flatMap { it?.getItems()?.takeIf { !hasParts || it.size == TV_SHELVE_ROW_SIZE } ?: emptyList() }
}

internal fun ShowSheetCommand.getItems() = panelLoadingStrategy?.inlineContent?.sheetViewModel?.content?.listViewModel?.listItems
internal fun ShowSheetCommand.getFeedbackTokens() = panelLoadingStrategy
    ?.inlineContent?.sheetViewModel?.content?.listViewModel?.listItems?.mapNotNull {
        it?.listItemViewModel?.rendererContext?.commandContext?.onTap?.innertubeCommand?.getFeedbackToken()
    }

internal fun CommandExecutorCommand.getContinuationToken() = commands?.firstNotNullOfOrNull { it?.continuationCommand?.token }
internal fun CommandExecutorCommand.getFeedbackToken() = commands?.firstNotNullOfOrNull { it?.feedbackEndpoint?.feedbackToken }