package watch.toob.tv.redesign.youtube

import android.util.Log
import watch.toob.mediaserviceinterfaces.SignInService
import watch.toob.tv.redesign.data.AccountRepository
import watch.toob.tv.redesign.data.SignInState
import watch.toob.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class YouTubeAccountRepository(
    private val service: SignInService = YouTubeServiceManager.instance().signInService,
) : AccountRepository {

    override fun isSignedIn(): Boolean = service.isSigned

    override fun accountKey(): String? = service.selectedAccount?.let { "${it.id}|${it.email}|${it.name}" }

    override fun signIn(): Flow<SignInState> = callbackFlow {
        trySend(SignInState.Loading)
        val disposable = service.signInObserve().subscribe(
            { code -> trySend(SignInState.Code(code = code, url = ACTIVATE_URL, qrUrl = QR_ACTIVATE_URL + code.trim().replace(' ', '-'))) },
            { error ->
                Log.e(TAG, "Sign-in failed", error)
                trySend(SignInState.Failed(error.message ?: error.javaClass.simpleName))
                close()
            },
            {
                YouTubeServiceManager.instance().invalidateCache()
                trySend(SignInState.Success)
                close()
            },
        )
        awaitClose { disposable.dispose() }
    }

    private companion object {
        const val TAG = "AccountRepository"
        const val ACTIVATE_URL = "youtube.com/activate"
        const val QR_ACTIVATE_URL = "https://youtube.com/qr/activate/"
    }
}
