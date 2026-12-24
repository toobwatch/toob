package watch.toob.tv.redesign.youtube

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build

internal object Connection {
    fun isOnline(context: Context): Boolean = runCatching { check(context) }.getOrDefault(true)

    @Suppress("DEPRECATION")
    private fun check(context: Context): Boolean {
        val manager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        if (Build.VERSION.SDK_INT < 23) return manager.activeNetworkInfo?.isConnected == true
        val network = manager.activeNetwork ?: return false
        val abilities = manager.getNetworkCapabilities(network) ?: return false
        return abilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && abilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
