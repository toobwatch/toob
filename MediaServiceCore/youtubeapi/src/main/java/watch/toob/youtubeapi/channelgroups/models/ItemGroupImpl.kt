package watch.toob.youtubeapi.channelgroups.models

import watch.toob.mediaserviceinterfaces.data.ItemGroup
import watch.toob.mediaserviceinterfaces.data.ItemGroup.Item
import watch.toob.mediaserviceinterfaces.data.MediaItem
import watch.toob.sharedutils.helpers.Helpers
import watch.toob.youtubeapi.channelgroups.ChannelGroupServiceImpl
import watch.toob.googlecommon.common.helpers.ServiceHelper
import java.util.concurrent.CopyOnWriteArrayList

private const val ITEM_DELIM = "&sgi;"
private const val LIST_DELIM = "&sga;"
private const val GROUP_ID_LENGTH = 12

internal data class ItemGroupImpl(
    private val id: String = ServiceHelper.generateRandomId(GROUP_ID_LENGTH),
    private val title: String,
    private val iconUrl: String? = null,
    private val items: MutableList<Item>,
    private val badge: String? = null,
    var onChange: (ItemGroup) -> Unit = { ChannelGroupServiceImpl.persistData() }
): ItemGroup {
    override fun getId(): String {
        return id
    }

    override fun getTitle(): String {
        return title
    }

    override fun getIconUrl(): String? {
        return iconUrl
    }

    override fun getItems(): List<Item> {
        return items
    }

    override fun getBadge(): String? {
        return badge
    }

    override fun findItem(channelOrVideoId: String): Item? {
        return Helpers.findFirst(items) { mediaItem -> mediaItem.channelId == channelOrVideoId || mediaItem.videoId == channelOrVideoId }
    }

    override fun add(item: Item) {
        synchronized(items) {
            items.remove(item)
            items.add(0, item)
        }
        onChange.invoke(this)
    }

    override fun addAll(newItems: List<Item>) {
        items.removeAll(newItems)
        items.addAll(newItems)
        onChange.invoke(this)
    }

    override fun remove(channelOrVideoId: String) {
        val removed = Helpers.removeIf(items) { mediaItem -> mediaItem.channelId == channelOrVideoId || mediaItem.videoId == channelOrVideoId }
        if (!removed.isNullOrEmpty()) {
            onChange.invoke(this)
        }
    }

    override fun contains(channelOrVideoId: String): Boolean {
        return Helpers.containsIf(items) { mediaItem -> mediaItem.channelId == channelOrVideoId || mediaItem.videoId == channelOrVideoId }
    }

    override fun isEmpty(): Boolean {
        return items.isEmpty()
    }

    override fun toString(): String {
        return Helpers.merge(ITEM_DELIM, id, title, iconUrl, Helpers.mergeList(LIST_DELIM, items), badge)
    }

    override fun equals(other: Any?): Boolean {
        if (other is ItemGroup) {
            return other.id == id
        }

        return super.equals(other)
    }

    override fun hashCode(): Int {
        return super.hashCode()
    }

    companion object {
        @JvmStatic
        fun fromString(spec: String?): ItemGroup? {
            if (spec == null)
                return null

            val split = Helpers.split(spec, ITEM_DELIM)

            val id = Helpers.parseStr(split, 0) ?: return null
            val title = Helpers.parseStr(split, 1) ?: return null
            val groupIconUrl = Helpers.parseStr(split, 2)
            val parsed: List<Item> = Helpers.parseList(split, 3, LIST_DELIM, ItemImpl::fromString)
            val items: MutableList<Item> = CopyOnWriteArrayList(parsed)
            val badge = Helpers.parseStr(split, 4)

            return ItemGroupImpl(id, title, groupIconUrl, items, badge)
        }

        @JvmStatic
        fun fromMediaItem(mediaItem: MediaItem): ItemGroup {
            return ItemGroupImpl(mediaItem.playlistId, mediaItem.title, mediaItem.cardImageUrl, mutableListOf(), mediaItem.badgeText)
        }
    }
}
