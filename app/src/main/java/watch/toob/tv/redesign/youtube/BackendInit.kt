package watch.toob.tv.redesign.youtube

import android.content.Context
import watch.toob.sharedutils.prefs.GlobalPreferences
import watch.toob.sharedutils.rx.RxHelper
import watch.toob.common.app.models.local.LocalHistory
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.common.app.models.playback.service.VideoStateService
import watch.toob.common.exoplayer.other.ConnectionWarmer
import watch.toob.common.prefs.GeneralData
import watch.toob.common.proxy.ProxyManager
import watch.toob.youtubeapi.service.YouTubeServiceManager

object BackendInit {
    @Volatile
    private var done = false

    fun ensure(context: Context) {
        if (done) return
        synchronized(this) {
            if (done) return
            val app = context.applicationContext
            RxHelper.setupGlobalErrorHandler()
            GlobalPreferences.instance(app)
            if (GeneralData.instance(app).isProxyEnabled) {
                ProxyManager(app).configureSystemProxy()
            }
            VideoStateService.instance(app)
            OriginalTitles.attach(app)
            DeArrowCards.attach(app)
            Thread { YouTubeServiceManager.instance().warmUpCacheIfNeeded() }.start()
            Thread {
                LocalHistory.read()
                LocalSubscriptions.read()
            }.start()
            Thread { ConnectionWarmer.prepare(app) }.start()
            done = true
        }
    }
}
