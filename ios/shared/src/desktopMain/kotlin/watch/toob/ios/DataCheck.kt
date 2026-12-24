package watch.toob.ios

import io.ktor.client.HttpClient
import io.ktor.client.engine.java.Java
import kotlinx.coroutines.runBlocking

class MemoryStore : Store {
    private val map = HashMap<String, String>()
    override fun get(key: String) = map[key]
    override fun put(key: String, value: String?) { if (value == null) map.remove(key) else map[key] = value }
}

object DataCheck {
    @JvmStatic
    fun main(args: Array<String>) = runBlocking {
        val tube = YouTube(HttpClient(Java), MemoryStore(), "DE").apply { language = "de" }
        val home = tube.section(Section(SectionIds.HOME, "", "default", false, false))
        println("home ${home.size} rows")
        home.take(6).forEach { println("  ${it.title} (${it.items.size}) ${it.items.first()}") }
        println("more ${home.map { row -> row.title to tube.more(row).size }.take(5)}")
        val found = tube.search("alpen doku")
        println("search ${found.map { it.title to it.items.size }} ${found.first().items.first()}")
        println("search more ${tube.more(found.first()).size}")
        println("suggest ${tube.suggestions("alpen")}")
        val d = tube.details("dQw4w9WgXcQ")
        println("details ${d.copy(related = emptyList(), description = d.description.take(80))} related ${d.related.size} ${d.related.firstOrNull()}")
        val c = tube.comments("dQw4w9WgXcQ", null)
        println("comments ${c.items.size} next ${c.next != null} ${c.items.firstOrNull()}")
        c.items.firstOrNull { it.repliesToken != null }?.let { println("replies ${tube.comments("dQw4w9WgXcQ", it.repliesToken).items.size}") }
        c.next?.let { println("comments more ${tube.comments("dQw4w9WgXcQ", it).items.size}") }
        println("stream ${tube.stream("dQw4w9WgXcQ").copy(url = "ok")} ${tube.stream("aaaaaaaaaaa")}")
        for (id in listOf("fcnDmrtj6Sk", "kJQP7kiw5Fk", "L9N_m0QeoT4", "jNQXAC9IVRw", "uTVQBtfHVwI")) println("play $id ${tube.stream(id).let { Pair(it.url != null, it.reason) }}")
        println("dislikes ${tube.dislikes("dQw4w9WgXcQ")} segments ${tube.segments("fcnDmrtj6Sk", 241000)}")
        val ch = tube.channel(d.channelId!!)
        println("channel ${ch.copy(rows = emptyList())} ${ch.rows.map { it.title to it.items.size }}")
        val code = tube.requestCode()
        println("code ${code.code.length} ${code.url} ${code.intervalSeconds}")
    }
}
