package watch.toob.youtubeapi.channelgroups.importing.pockettube

import android.net.Uri
import com.jayway.jsonpath.JsonPath
import com.jayway.jsonpath.PathNotFoundException
import watch.toob.mediaserviceinterfaces.data.ItemGroup
import watch.toob.mediaserviceinterfaces.data.ItemGroup.Item
import watch.toob.youtubeapi.channelgroups.importing.GroupImportService
import watch.toob.youtubeapi.channelgroups.models.ItemGroupImpl
import watch.toob.youtubeapi.channelgroups.models.ItemImpl
import watch.toob.youtubeapi.app.nsigsolver.common.YouTubeInfoExtractor
import java.io.File

internal object PocketTubeService: GroupImportService {
    override fun importGroups(url: Uri): List<ItemGroup>? {
        val pocketTubeContent = YouTubeInfoExtractor.downloadWebpageSilent(url.toString()) ?: return null

        return parseGroups(pocketTubeContent)
    }

    override fun importGroups(file: File): List<ItemGroup>? {
        return parseGroups(file.readText())
    }

    private fun parseGroups(pocketTubeContent: String): List<ItemGroup>? {
        val groupNames: List<String> = try {
            JsonPath.read(pocketTubeContent, "$.ysc_collection.*~")
        } catch (e: PathNotFoundException) {
            return null
        }

        val result = mutableListOf<ItemGroup>()

        for (groupName in groupNames) {
            val channelIds: List<String> = JsonPath.read(pocketTubeContent, "$['$groupName']")

            val items: MutableList<Item> = mutableListOf()

            channelIds.forEach { items.add(ItemImpl(channelId = it)) }

            result.add(ItemGroupImpl(title = groupName, items = items))
        }

        return result
    }
}