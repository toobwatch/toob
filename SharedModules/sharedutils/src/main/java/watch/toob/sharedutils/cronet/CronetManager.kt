package watch.toob.sharedutils.cronet

import android.content.Context
import watch.toob.sharedutils.mylogger.Log
import java.io.File
import org.chromium.net.CronetEngine
import org.chromium.net.ExperimentalCronetEngine
import org.chromium.net.impl.NativeCronetProvider

object CronetManager {
    private val TAG = CronetManager::class.java.simpleName
    private var engine: CronetEngine? = null

    @JvmStatic
    @Synchronized
    fun getEngine(context: Context): CronetEngine? {
        if (engine == null) {

            try {

                val builder = NativeCronetProvider(context).createBuilder()

                builder
                    .enableQuic(true)
                    .enableHttp2(true)
                    .enableBrotli(true)

                engine = builder.build()
            } catch (e: UnsatisfiedLinkError) {
                e.printStackTrace()
                Log.e(TAG, e.message)
            }
        }

        return engine
    }
}
