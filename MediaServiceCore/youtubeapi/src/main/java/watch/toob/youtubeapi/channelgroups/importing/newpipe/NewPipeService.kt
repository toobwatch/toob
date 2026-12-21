package watch.toob.youtubeapi.channelgroups.importing.newpipe

import android.net.Uri
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import watch.toob.mediaserviceinterfaces.data.ItemGroup
import watch.toob.mediaserviceinterfaces.data.ItemGroup.Item
import watch.toob.youtubeapi.channelgroups.importing.GroupImportService
import watch.toob.youtubeapi.channelgroups.importing.newpipe.gen.NewPipeSubscriptionsGroup
import watch.toob.youtubeapi.channelgroups.models.ItemGroupImpl
import watch.toob.youtubeapi.channelgroups.models.ItemImpl
import watch.toob.googlecommon.common.helpers.YouTubeHelper
import watch.toob.youtubeapi.app.nsigsolver.common.YouTubeInfoExtractor
import java.io.File

internal object NewPipeService: GroupImportService {
    override fun importGroups(url: Uri): List<ItemGroup>? {
        val grayJayContent = YouTubeInfoExtractor.downloadWebpageSilent(url.toString()) ?: return null

        return parseGroups(grayJayContent)
    }

    override fun importGroups(file: File): List<ItemGroup>? {
        return parseGroups(file.readText())
    }

    private fun parseGroups(newPipeContent: String): List<ItemGroup>? {
        val gson = Gson()
        val myType = object : TypeToken<NewPipeSubscriptionsGroup>() {}.type

        val response: NewPipeSubscriptionsGroup = try {
            gson.fromJson(newPipeContent, myType)
        } catch (e: JsonSyntaxException) {
            return null
        }

        val result = mutableListOf<ItemGroup>()

        val items: MutableList<Item> = mutableListOf()

        response.subscriptions?.forEach { items.add(ItemImpl(channelId = YouTubeHelper.extractChannelId(Uri.parse(it.url)), title = it.name)) }

        result.add(ItemGroupImpl(title = NewPipeSubscriptionsGroup::subscriptions.name, items = items))

        return result
    }
}