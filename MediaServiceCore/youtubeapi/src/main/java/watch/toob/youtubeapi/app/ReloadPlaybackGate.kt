package watch.toob.youtubeapi.app

internal object ReloadPlaybackGate {
    private class Entry(val videoId: String, val token: String)

    @Volatile
    private var mEntry: Entry? = null

    @JvmStatic
    fun setToken(videoId: String?, token: String?) {
        mEntry = if (videoId != null && token != null) Entry(videoId, token) else null
    }

    @JvmStatic
    fun getToken(videoId: String?): String? {
        val entry = mEntry
        return if (entry != null && entry.videoId == videoId) entry.token else null
    }

    @JvmStatic
    fun reset(videoId: String?) {
        if (mEntry?.videoId == videoId) {
            mEntry = null
        }
    }
}