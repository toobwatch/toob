package watch.toob.common.app.models.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

object LocalChanges {
    private val subscriptionCount = MutableStateFlow(0)
    private val historyCount = MutableStateFlow(0)
    private val favoriteCount = MutableStateFlow(0)

    val subscriptions: StateFlow<Int> = subscriptionCount
    val history: StateFlow<Int> = historyCount
    val favorites: StateFlow<Int> = favoriteCount

    @JvmStatic
    fun subscriptionsChanged() = subscriptionCount.update { it + 1 }

    @JvmStatic
    fun historyChanged() = historyCount.update { it + 1 }

    @JvmStatic
    fun favoritesChanged() = favoriteCount.update { it + 1 }
}
