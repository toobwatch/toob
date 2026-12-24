package watch.toob.ios

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
internal fun now(): Long = Clock.System.now().toEpochMilliseconds()

class SignedOut : Exception()

class YouTube(private val http: HttpClient, private val store: Store, private val country: String) {
    var language = "en"
    private class Client(val agent: String, val name: String, val version: String, val fields: Map<String, String>)

    private val json = Json { ignoreUnknownKeys = true }
    private val tokens = HashMap<String, String>()
    private val searches = HashSet<String>()
    private val authLock = Mutex()
    private var counter = 0

    val isSignedIn: Boolean get() = store.get(REFRESH) != null

    private suspend fun call(path: String, client: Client = TV, signed: Boolean = client === TV, body: JsonObjectBuilder.() -> Unit): JsonElement {
        val token = if (signed) accessToken() else null
        val visitor = store.get(VISITOR + client.name)
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", client.name)
                    put("clientVersion", client.version)
                    put("hl", language)
                    put("gl", country)
                    client.fields.forEach { (key, value) -> put(key, value) }
                    visitor?.let { put("visitorData", it) }
                }
            }
            body()
        }
        val answer = http.post("https://www.youtube.com/youtubei/v1/$path?prettyPrint=false") {
            contentType(ContentType.Application.Json)
            header("User-Agent", client.agent)
            visitor?.let { header("X-Goog-Visitor-Id", it) }
            token?.let { header("Authorization", "Bearer $it") }
            setBody(payload.toString())
        }
        val result = json.parseToJsonElement(answer.bodyAsText())
        if (visitor == null) result.at("responseContext", "visitorData").str()?.let { store.put(VISITOR + client.name, it) }
        return result
    }

    suspend fun section(section: Section): List<FeedRow> {
        if (section.id != SectionIds.HOME) return browse(section.browseId)
        var failure: Throwable? = null
        val own = runCatching { browse(section.browseId) }.onFailure { failure = it }.getOrDefault(emptyList())
        if (own.isNotEmpty()) return own
        val mixed = ArrayList<FeedRow>()
        for (id in listOf("FEtopics_music", "FEtopics_news", "FEtopics_gaming", "FEtopics_live", "FEtopics_sports")) {
            runCatching { browse(id) }.onSuccess { mixed += it }
        }
        if (mixed.isEmpty()) throw failure ?: IllegalStateException("empty")
        return mixed
    }

    suspend fun browse(browseId: String, params: String? = null): List<FeedRow> = rows(call("browse") {
        put("browseId", browseId)
        params?.let { put("params", it) }
    })

    suspend fun search(query: String): List<FeedRow> = rows(call("search") { put("query", query) }).also { found -> found.forEach { searches += it.key } }

    suspend fun more(row: FeedRow): List<VideoCard> {
        val token = tokens.remove(row.key) ?: return emptyList()
        val page = try {
            call(if (row.key in searches) "search" else "browse") { put("continuation", token) }.also { if (it.obj("error") != null) error("more") }
        } catch (e: Throwable) {
            tokens[row.key] = token
            throw e
        }
        next(page)?.let { tokens[row.key] = it }
        val known = row.items.mapTo(HashSet()) { it.videoId }
        return cards(page).filter { known.add(it.videoId) }
    }

    suspend fun shorts(next: String? = null): ShortsPage {
        val seed = if (next == null) call("reel/reel_item_watch", WEB, signed = false) {
            put("disablePlayerResponse", true)
            put("inputType", "REEL_WATCH_INPUT_TYPE_SEEDLESS")
            put("params", "CA8%3D")
        } else null
        val first = seed.at("replacementEndpoint", "reelWatchEndpoint").takeUnless(::isAd).obj("videoId").str()
        val sequence = next ?: seed.obj("sequenceContinuation").str() ?: seed.find("continuationCommand").obj("token").str()
        val page = sequence?.let { token -> runCatching { call("reel/reel_watch_sequence", WEB, signed = false) { put("sequenceParams", token) } }.getOrNull() }
        val ids = listOfNotNull(first) + page.obj("entries").list().mapNotNull { it.find("reelWatchEndpoint").takeUnless(::isAd).obj("videoId").str() }
        val more = page.obj("continuation").str() ?: page.obj("continuationEndpoint").find("token").str()
        return ShortsPage(ids.distinct().map { id ->
            VideoCard("$id-${counter++}", id, "", "", null, "https://i.ytimg.com/vi/$id/oardefault.jpg", listOf("https://i.ytimg.com/vi/$id/frame0.jpg", "https://i.ytimg.com/vi/$id/hq2.jpg"), null, 0f, false, short = true)
        }, more)
    }

    suspend fun notifications(): List<Notification> {
        requireSignIn()
        val answer = call("notification/get_notification_menu") { put("notificationsMenuRequestType", "NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX") }
        return answer.findAll("notificationRenderer").mapNotNull { (_, node) ->
            val text = node.obj("shortMessage").text() ?: return@mapNotNull null
            Notification(
                id = node.obj("notificationId").str() ?: "n-${counter++}", text = text, time = node.obj("sentTimeText").text().orEmpty(),
                avatarUrl = image(node.obj("thumbnail")), imageUrl = image(node.obj("videoThumbnail")),
                videoId = node.find("watchEndpoint").obj("videoId").str(), unread = node.obj("read").str() == "false",
            )
        }
    }

    suspend fun channels(): List<ChannelChip> {
        requireSignIn()
        val answer = call("browse") { put("browseId", "FEsubscriptions") }
        return answer.findAll("tabRenderer", "expandableTabRenderer").mapNotNull { (_, tab) ->
            val id = tab.find("browseEndpoint").obj("browseId").str()?.takeIf { it.startsWith("UC") } ?: return@mapNotNull null
            ChannelChip(id, tab.obj("title").text() ?: return@mapNotNull null, image(tab.obj("thumbnail")), tab.find("presentationStyle").obj("style").str()?.contains("NEW") == true)
        }.distinctBy { it.id }
    }

    suspend fun account(): Account? {
        if (!isSignedIn) return null
        val answer = call("account/accounts_list") { put("accountReadMask", buildJsonObject { put("returnOwner", true) }) }
        val items = answer.findAll("accountItem").map { it.second }
        val own = items.firstOrNull { it.obj("isSelected").str() == "true" } ?: items.firstOrNull() ?: return null
        return Account(own.obj("accountName").text().orEmpty(), own.obj("channelHandle").text() ?: own.obj("accountByline").text(), image(own.obj("accountPhoto")))
    }

    suspend fun watchLater(videoId: String) {
        requireSignIn()
        call("browse/edit_playlist") {
            put("playlistId", "WL")
            putJsonArray("actions") { add(buildJsonObject { put("addedVideoId", videoId); put("action", "ACTION_ADD_VIDEO") }) }
        }
    }

    suspend fun suggestions(query: String): List<String> {
        val text = http.get("https://suggestqueries.google.com/complete/search") {
            parameter("client", "firefox")
            parameter("ds", "yt")
            parameter("hl", language)
            parameter("gl", country)
            parameter("q", query)
        }.bodyAsText()
        return json.parseToJsonElement(text).at(1).list().mapNotNull { it.str() }.take(8)
    }

    suspend fun stream(videoId: String): Stream {
        var reason: String? = null
        for (client in listOf(VISION, VISION, IOS)) {
            if (store.get(VISITOR + client.name) == null) attempt { call("visitor_id", client, signed = false) {} }
            val answer = attempt({ if (it is IOException) reason = tr("toob_no_internet") }) {
                call("player", client, signed = false) {
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }
            } ?: continue
            val hls = answer.at("streamingData", "hlsManifestUrl").str()
            val details = answer.obj("videoDetails")
            if (hls != null) return Stream(hls, null, details.obj("isLive").str() == "true", (details.obj("lengthSeconds").str()?.toLongOrNull() ?: 0L) * 1000)
            reason = answer.at("playabilityStatus", "reason").str() ?: reason
            val status = answer.at("playabilityStatus", "status").str()
            if (status == "LOGIN_REQUIRED" && details == null || reason?.contains("bot", ignoreCase = true) == true) {
                reason = tr("toob_feed_failed")
                store.put(VISITOR + client.name, null)
                delay(1_500)
            } else if (status in FINAL) break
        }
        return Stream(null, reason, false, 0L)
    }

    suspend fun details(videoId: String): VideoDetails {
        val answer = call("next") { put("videoId", videoId) }
        val meta = answer.find("videoMetadataRenderer")
        val owner = meta.at("owner", "videoOwnerRenderer")
        val views = meta.find("videoViewCountRenderer").obj("viewCount").text()
        val related = answer.at("contents", "singleColumnWatchNextResults", "pivot").let { cards(it) }.filter { it.videoId != videoId }.distinctBy { it.videoId }
        val description = answer.find("expandableVideoDescriptionBodyRenderer").let { it.obj("descriptionBodyText") ?: it.obj("attributedDescriptionBodyText") }.text()
            ?: meta.obj("description").text()
        val chapters = answer.findAll("chapterRenderer", "macroMarkersListItemRenderer").mapNotNull { (_, node) ->
            val start = node.obj("timeRangeStartMillis").str()?.toLongOrNull() ?: (node.find("startTimeSeconds").str()?.toLongOrNull()?.times(1000)) ?: return@mapNotNull null
            Chapter(start, node.obj("title").text().orEmpty(), image(node.obj("thumbnail")))
        }.distinctBy { it.startMs }.sortedBy { it.startMs }
        val comments = answer.findAll("engagementPanelSectionListRenderer").firstOrNull { (_, panel) -> panel.obj("panelIdentifier").str()?.contains("comment") == true }?.second
            .find("continuationCommand").obj("token").str() ?: answer.find("commentsEntryPointRenderer").find("continuation").str()
        val channelId = owner.at("navigationEndpoint", "browseEndpoint", "browseId").str() ?: owner.find("subscribeButtonRenderer").obj("channelId").str()
        val shared = if (owner.obj("thumbnail") == null && channelId != null) runCatching { channel(channelId) }.getOrNull() else null
        return VideoDetails(
            videoId = videoId,
            title = meta.obj("title").text().orEmpty(),
            channel = owner.at("title", "runs").list().firstOrNull { it.obj("bold").str() == "true" }.obj("text").str() ?: owner.obj("title").text().orEmpty(),
            channelId = channelId,
            avatarUrl = image(owner.obj("thumbnail")) ?: shared?.avatarUrl,
            subscribers = owner.obj("subscriberCountText").text() ?: shared?.info?.split("  ·  ")?.getOrNull(1).orEmpty(),
            subscribed = owner.find("subscribeButtonRenderer").obj("subscribed").str() == "true",
            meta = listOfNotNull(views, meta.obj("dateText").text() ?: meta.obj("publishedTimeText").text()).joinToString("  •  "),
            likes = answer.find("likeButtonRenderer").obj("likeCountText").text() ?: answer.findAll("factoidRenderer").firstOrNull()?.second.obj("value").text().orEmpty(),
            description = description.orEmpty().trim(),
            chapters = chapters,
            related = related,
            commentsToken = comments,
        )
    }

    suspend fun comments(videoId: String, token: String?): CommentPage {
        val start = token ?: call("next", WEB, signed = false) { put("videoId", videoId) }
            .findAll("itemSectionRenderer").firstOrNull { (_, node) -> node.obj("sectionIdentifier").str() == "comment-item-section" }?.second
            .find("continuationCommand").obj("token").str() ?: return CommentPage(emptyList(), null)
        val answer = call("next", WEB, signed = false) { put("continuation", start) }
        val texts = answer.findAll("commentEntityPayload").associate { (_, node) -> node.at("properties", "commentId").str().orEmpty() to node }
        val replies = HashMap<String, String>()
        answer.findAll("commentThreadRenderer").forEach { (_, thread) ->
            val id = thread.find("commentViewModel").let { it.obj("commentId") ?: it.at("commentViewModel", "commentId") }.str() ?: return@forEach
            thread.at("replies", "commentRepliesRenderer").find("continuationCommand").obj("token").str()?.let { replies[id] = it }
        }
        val order = answer.findAll("commentId").mapNotNull { it.second.str() }.distinct().filter { it in texts }
        val items = order.mapNotNull { id ->
            val node = texts[id] ?: return@mapNotNull null
            Comment(
                id = id,
                author = node.at("author", "displayName").str().orEmpty(),
                photoUrl = node.at("author", "avatarThumbnailUrl").str(),
                date = node.at("properties", "publishedTime").str().orEmpty(),
                text = node.at("properties", "content", "content").str().orEmpty(),
                likes = node.at("toolbar", "likeCountNotliked").str()?.trim()?.takeIf { it.isNotEmpty() && it != "0" },
                replies = node.at("toolbar", "replyCount").str()?.takeIf { it.isNotEmpty() && it != "0" },
                repliesToken = replies[id],
            )
        }
        val next = answer.findAll("continuationItemRenderer").lastOrNull()?.second.find("continuationCommand").obj("token").str()
        return CommentPage(items, next?.takeIf { it != start && it !in replies.values })
    }

    suspend fun channel(id: String): Channel {
        val answer = call("browse") { put("browseId", id) }
        val web = runCatching { call("browse", WEB, signed = false) { put("browseId", id) } }.getOrNull()
        val header = web.obj("header")
        val title = header.find("pageTitle").str() ?: web.find("channelMetadataRenderer").obj("title").str() ?: answer.find("header").find("title").text().orEmpty()
        val info = header.find("contentMetadataViewModel").findAll("content").mapNotNull { it.second.str() }.filter { it.length in 2..60 }.distinct().take(3)
        return Channel(
            id = id,
            title = title,
            avatarUrl = web.find("channelMetadataRenderer").obj("avatar").let(::image) ?: header.find("avatarViewModel").obj("image").let(::image),
            bannerUrl = header.find("imageBannerViewModel").obj("image").let(::image),
            info = info.joinToString("  ·  "),
            subscribed = answer.find("subscribeButtonRenderer").obj("subscribed").str() == "true",
            rows = rows(answer),
        )
    }

    suspend fun subscribe(channelId: String, on: Boolean) {
        requireSignIn()
        call(if (on) "subscription/subscribe" else "subscription/unsubscribe") { putJsonArray("channelIds") { add(JsonPrimitive(channelId)) } }
    }

    suspend fun rate(videoId: String, like: Boolean, on: Boolean) {
        requireSignIn()
        call(if (!on) "like/removelike" else if (like) "like/like" else "like/dislike") { putJsonObject("target") { put("videoId", videoId) } }
    }

    suspend fun dislikes(videoId: String): Pair<String, String>? = runCatching {
        val data = json.parseToJsonElement(http.get("https://returnyoutubedislikeapi.com/votes") { parameter("videoId", videoId) }.bodyAsText())
        val likes = data.obj("likes").str()?.toLongOrNull() ?: return null
        short(likes) to short(data.obj("dislikes").str()?.toLongOrNull() ?: 0L)
    }.getOrNull()

    internal suspend fun branding(videoId: String): Branding {
        val answer = http.get("https://sponsor.ajay.app/api/branding") { parameter("videoID", videoId) }
        val status = answer.status.value
        if (status == 429 || status >= 500) throw ServiceBusy()
        if (status != 200 && status != 404) error("branding $status")
        val data = runCatching { json.parseToJsonElement(answer.bodyAsText()) }.getOrNull() as? JsonObject
        if (data == null) {
            if (status == 200) error("branding")
            return Branding(null, null)
        }
        fun wanted(entry: JsonElement?) = entry?.takeIf {
            it.obj("original").str() != "true" && (it.obj("locked").str() == "true" || (it.obj("votes").str()?.toIntOrNull() ?: 0) >= 0)
        }
        val title = wanted(data.obj("titles").list().firstOrNull()).obj("title").str()?.replace(">", "")?.trim()?.ifEmpty { null }
        val time = wanted(data.obj("thumbnails").list().firstOrNull()).obj("timestamp").str()?.toFloatOrNull()
        return Branding(title, time?.let { "https://dearrow-thumb.ajay.app/api/v1/getThumbnail?videoID=$videoId&time=$it" })
    }

    suspend fun segments(videoId: String, durationMs: Long): List<Segment> = runCatching {
        val text = http.get("https://sponsor.ajay.app/api/skipSegments") {
            parameter("videoID", videoId)
            parameter("categories", """["sponsor","selfpromo","interaction","intro","outro","music_offtopic"]""")
        }.bodyAsText()
        json.parseToJsonElement(text).list().mapNotNull { node ->
            val from = node.at("segment", 0).str()?.toDoubleOrNull() ?: return@mapNotNull null
            val to = node.at("segment", 1).str()?.toDoubleOrNull() ?: return@mapNotNull null
            val total = if (durationMs > 0) durationMs / 1000.0 else node.obj("videoDuration").str()?.toDoubleOrNull() ?: return@mapNotNull null
            if (to - from < 1.0 || total <= 0) return@mapNotNull null
            Segment((from / total).toFloat(), (to / total).toFloat(), node.obj("category").str().orEmpty(), (from * 1000).toLong(), (to * 1000).toLong())
        }.sortedBy { it.startMs }
    }.getOrDefault(emptyList())

    private fun requireSignIn() {
        if (!isSignedIn) throw SignedOut()
    }

    suspend fun requestCode(): DeviceCode {
        val (id, _) = client()
        val answer = json.parseToJsonElement(http.post("$OAUTH/device/code") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("client_id", id)
                put("device_id", deviceId())
                put("model_name", "ytlr::")
                put("scope", SCOPE)
            }.toString())
        }.bodyAsText())
        return DeviceCode(
            answer.obj("user_code").str() ?: error("no code"), answer.obj("verification_url").str() ?: "https://www.google.com/device",
            answer.obj("device_code").str() ?: error("no code"), answer.obj("interval").str()?.toIntOrNull() ?: 5,
            answer.obj("expires_in").str()?.toIntOrNull() ?: 1800,
        )
    }

    suspend fun awaitSignIn(code: DeviceCode) {
        val (id, secret) = client()
        val until = now() + code.validSeconds * 1000L
        while (now() < until) {
            delay(code.intervalSeconds * 1000L)
            val answer = attempt {
                json.parseToJsonElement(http.post("$OAUTH/token") {
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject {
                        put("client_id", id)
                        put("client_secret", secret)
                        put("code", code.deviceCode)
                        put("grant_type", "http://oauth.net/grant_type/device/1.0")
                    }.toString())
                }.bodyAsText())
            } ?: continue
            when (answer.obj("error").str()) {
                null -> {
                    store.put(REFRESH, answer.obj("refresh_token").str() ?: continue)
                    remember(answer)
                    return
                }
                "authorization_pending", "slow_down" -> Unit
                else -> error("denied")
            }
        }
        error("expired")
    }

    private suspend fun <T> attempt(onError: (Exception) -> Unit = {}, block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onError(e)
        null
    }

    fun signOut() {
        store.put(REFRESH, null)
        store.put(ACCESS, null)
        store.put(ACCESS_UNTIL, null)
    }

    private suspend fun accessToken(): String? {
        val refresh = store.get(REFRESH) ?: return null
        return authLock.withLock {
            val until = store.get(ACCESS_UNTIL)?.toLongOrNull() ?: 0L
            val current = store.get(ACCESS)
            if (current != null && until > now() + 60_000) return@withLock current
            val (id, secret) = client()
            val answer = json.parseToJsonElement(http.post("$OAUTH/token") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("client_id", id)
                    put("client_secret", secret)
                    put("refresh_token", refresh)
                    put("grant_type", "refresh_token")
                }.toString())
            }.bodyAsText())
            if (answer.obj("error").str() == "invalid_grant") {
                signOut()
                return@withLock null
            }
            remember(answer)
        }
    }

    private fun remember(answer: JsonElement): String? {
        val token = answer.obj("access_token").str() ?: return null
        store.put(ACCESS, token)
        store.put(ACCESS_UNTIL, (now() + (answer.obj("expires_in").str()?.toLongOrNull() ?: 3600L) * 1000).toString())
        return token
    }

    private fun deviceId(): String = store.get(DEVICE) ?: buildString {
        repeat(32) { i ->
            if (i in listOf(8, 12, 16, 20)) append('-')
            append("0123456789abcdef".random())
        }
    }.also { store.put(DEVICE, it) }

    private suspend fun client(): Pair<String, String> {
        val id = store.get(CLIENT_ID)
        val secret = store.get(CLIENT_SECRET)
        if (id != null && secret != null) return id to secret
        val page = http.get("https://www.youtube.com/tv") { header("User-Agent", TV.agent) }.bodyAsText()
        val scripts = BASE.mapNotNull { it.find(page)?.groupValues?.get(1) }.distinct()
        for (path in scripts) {
            val code = http.get(if (path.startsWith("http")) path else "https://www.youtube.com$path") { header("User-Agent", TV.agent) }.bodyAsText()
            val match = CLIENT.find(code) ?: continue
            store.put(CLIENT_ID, match.groupValues[1])
            store.put(CLIENT_SECRET, match.groupValues[2])
            return match.groupValues[1] to match.groupValues[2]
        }
        error("no client")
    }

    private fun rows(root: JsonElement): List<FeedRow> {
        val shelves = root.findAll("shelfRenderer").map { it.second }
        val out = shelves.mapNotNull { shelf ->
            val items = cards(shelf.obj("content"))
            if (items.isEmpty()) return@mapNotNull null
            val title = shelf.at("headerRenderer", "shelfHeaderRenderer").let { it.obj("title").text() ?: it.find("avatarLockupRenderer").obj("title").text() } ?: shelf.obj("title").text()
            row(title.orEmpty(), items, next(shelf.obj("content")))
        }
        if (out.isNotEmpty()) return out
        val all = cards(root)
        return if (all.isEmpty()) emptyList() else listOf(row("", all, next(root)))
    }

    private fun row(title: String, items: List<VideoCard>, token: String?): FeedRow {
        val key = "row-${counter++}"
        token?.let { tokens[key] = it }
        return FeedRow(key, title, items)
    }

    private fun next(root: JsonElement?): String? = root.find("nextContinuationData").obj("continuation").str()

    private fun cards(root: JsonElement?): List<VideoCard> =
        root.findAll("tileRenderer", "lockupViewModel", "shortsLockupViewModel").filterNot { (_, node) -> isAd(node.find("reelWatchEndpoint")) }.mapNotNull { (kind, node) ->
            when (kind) {
                "tileRenderer" -> tile(node)
                "lockupViewModel" -> lockup(node)
                else -> shortTile(node)
            }
        }

    private fun isAd(reel: JsonElement?): Boolean = reel.obj("adClientParams")?.let { it.obj("isAd").str() != "false" } ?: false

    private fun shortTile(node: JsonElement): VideoCard? {
        val id = node.find("reelWatchEndpoint").obj("videoId").str() ?: return null
        val title = node.at("overlayMetadata", "primaryText").obj("content").str() ?: return null
        val views = node.at("overlayMetadata", "secondaryText").obj("content").str()
        return VideoCard("$id-${counter++}", id, title, "", views, image(node.obj("thumbnail")), listOf("https://i.ytimg.com/vi/$id/oardefault.jpg"), null, 0f, false, short = true)
    }

    private fun tile(node: JsonElement): VideoCard? {
        val select = node.obj("onSelectCommand")
        val type = node.obj("contentType").str().orEmpty()
        val reel = select.find("reelWatchEndpoint").obj("videoId").str()
        val video = select.find("watchEndpoint").obj("videoId").str() ?: select.find("reelWatchEndpoint").obj("videoId").str()
        val browse = select.obj("browseEndpoint").obj("browseId").str()
        val id = video ?: node.obj("contentId").str()?.takeIf { type.endsWith("VIDEO") } ?: browse ?: return null
        val spotlight = node.find("entityMetadataRenderer")
        val meta = node.at("metadata", "tileMetadataRenderer")
        val title = meta.obj("title").text() ?: spotlight.obj("title").text() ?: return null
        val lines = (meta.obj("lines") ?: spotlight.obj("bylines")).list().map { line ->
            line.at("lineRenderer", "items").list().mapNotNull { it.at("lineItemRenderer", "text").text() }.filter { it.isNotBlank() && it.trim() !in DOTS }
        }.filter { it.isNotEmpty() }
        val header = node.at("header", "tileHeaderRenderer")
        val status = header.find("thumbnailOverlayTimeStatusRenderer")
        val live = status.obj("style").str() == "LIVE"
        return card(
            id, title, lines, image(header.obj("thumbnail")), status.obj("text").text()?.takeIf { !live && it.any(Char::isDigit) },
            header.find("thumbnailOverlayResumePlaybackRenderer").obj("percentDurationWatched").str()?.toFloatOrNull() ?: 0f, live, if (video == null) browse else null,
        ).let { if (reel != null || type.contains("SHORT")) it.copy(short = true) else it }
            .let { if (mixed(type, select.find("watchEndpoint").obj("playlistId").str())) it.copy(mix = true) else it }
    }

    private fun mixed(type: String, playlistId: String?): Boolean =
        !type.endsWith("VIDEO") && (type.contains("PLAYLIST") || type.contains("MIX") || playlistId?.startsWith("RD") == true)

    private fun lockup(node: JsonElement): VideoCard? {
        val id = node.obj("contentId").str() ?: return null
        val type = node.obj("contentType").str().orEmpty()
        val meta = node.at("metadata", "lockupMetadataViewModel")
        val title = meta.obj("title").text() ?: return null
        val lines = meta.at("metadata", "contentMetadataViewModel", "metadataRows").list().map { row ->
            row.obj("metadataParts").list().mapNotNull { it.obj("text").text() }.filter { it.isNotBlank() }
        }.filter { it.isNotEmpty() }
        val badge = node.find("thumbnailBadgeViewModel")
        val live = badge.obj("badgeStyle").str()?.contains("LIVE") == true
        val video = type.endsWith("VIDEO") || type.endsWith("SHORT") || type.endsWith("SHORTS")
        return card(id, title, lines, image(node.obj("contentImage").find("image")), badge.obj("text").str()?.takeIf { !live && it.any(Char::isDigit) }, 0f, live, if (video) null else node.find("browseEndpoint").obj("browseId").str() ?: id)
            .let { if (type.contains("SHORT")) it.copy(short = true) else it }
    }

    private fun card(id: String, title: String, lines: List<List<String>>, image: String?, time: String?, watched: Float, live: Boolean, browse: String?): VideoCard {
        val parts = lines.flatten()
        val channel = lines.firstOrNull()?.firstOrNull()?.takeIf { lines.size > 1 || parts.size == 1 || it.none(Char::isDigit) } ?: ""
        val rest = if (channel.isEmpty()) parts else parts.drop(1)
        val fallback = if (browse == null) listOf("https://i.ytimg.com/vi/$id/maxresdefault.jpg", "https://i.ytimg.com/vi/$id/hq720.jpg") else emptyList()
        return VideoCard("$id-${counter++}", id, title, channel, rest.joinToString(" · ").ifBlank { null }, image, fallback, time, watched / 100f, live, browse)
    }

    private fun image(node: JsonElement?): String? {
        val list = (node.obj("thumbnails") ?: node.obj("sources") ?: node.find("sources") ?: node.find("thumbnails")).list()
        val url = list.maxByOrNull { it.obj("width").str()?.toIntOrNull() ?: 0 }.obj("url").str() ?: return null
        return if (url.startsWith("//")) "https:$url" else url
    }

    private fun short(n: Long): String = when {
        n >= 1_000_000_000 -> tenth(n / 100_000_000) + tr("toob_unit_billion")
        n >= 1_000_000 -> tenth(n / 100_000) + tr("toob_unit_million")
        n >= 1_000 -> tenth(n / 100) + tr("toob_unit_thousand")
        else -> n.toString()
    }

    private fun tenth(n: Long): String = if (n % 10 == 0L || n >= 1000) "${n / 10}" else "${n / 10}${Words.decimal}${n % 10}"

    private companion object {
        const val OAUTH = "https://www.youtube.com/o/oauth2"
        const val SCOPE = "http://gdata.youtube.com https://www.googleapis.com/auth/youtube-paid-content"
        const val REFRESH = "refresh"
        const val ACCESS = "access"
        const val ACCESS_UNTIL = "access_until"
        const val DEVICE = "device"
        const val VISITOR = "visitor-"
        const val CLIENT_ID = "client_id"
        const val CLIENT_SECRET = "client_secret"
        val FINAL = setOf("ERROR", "UNPLAYABLE", "LIVE_STREAM_OFFLINE")
        val DOTS = setOf("•", "·", "|")
        val BASE = listOf(Regex("id=\"base-js\" src=\"(.*?)\""), Regex("\\.src = '(.*?m=base)'"), Regex("\\.src = '(.*?)'; .\\.id = 'base-js'"))
        val CLIENT = Regex("clientId:\"([-\\w]+\\.apps\\.googleusercontent\\.com)\",\\n?[$\\w]+:\"(\\w+)\"")

        val TV = Client(
            "Mozilla/5.0 (Linux armeabi-v7a; Android 7.1.2; Fire OS 6.0) Cobalt/22.lts.3.306369-gold (unlike Gecko) v8/8.8.278.8-jit gles Starboard/13, Amazon_ATV_mediatek8695_2019/NS6294 (Amazon, AFTMM, Wireless) com.amazon.firetv.youtube/22.3.r2.v66.0", "TVHTML5", "7.20250923.13.00", mapOf("platform" to "TV"),
        )
        val WEB = Client(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36", "WEB", "2.20250925.01.00", mapOf("platform" to "DESKTOP"),
        )
        val VISION = Client(
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15", "VISIONOS", "0.1",
            mapOf("deviceMake" to "Apple", "deviceModel" to "RealityDevice14,1", "osName" to "visionOS", "osVersion" to "1.3.21O771"),
        )
        val IOS = Client(
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)", "IOS", "20.10.4",
            mapOf("deviceMake" to "Apple", "deviceModel" to "iPhone16,2", "osName" to "iPhone", "osVersion" to "18.3.2.22D82"),
        )
    }
}
