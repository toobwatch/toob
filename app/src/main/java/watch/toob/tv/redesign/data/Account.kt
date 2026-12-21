package watch.toob.tv.redesign.data

import kotlinx.coroutines.flow.Flow

sealed interface SignInState {
    data object Loading : SignInState

    data class Code(val code: String, val url: String, val qrUrl: String? = null) : SignInState

    data object Success : SignInState

    data class Failed(val message: String) : SignInState
}

interface AccountRepository {
    fun isSignedIn(): Boolean

    fun accountKey(): String? = null

    fun signIn(): Flow<SignInState>
}
