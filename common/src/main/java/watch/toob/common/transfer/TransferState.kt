package watch.toob.common.transfer

sealed interface TransferState {
    object Preparing : TransferState

    data class Waiting(val code: String, val link: String?, val endsAt: Long) : TransferState

    object Searching : TransferState

    data class Running(val other: TransferDevice?, val progress: Float, val finished: Set<TransferSection>) : TransferState

    data class Done(val counts: TransferCounts, val other: TransferDevice?) : TransferState

    data class Failed(val error: TransferError) : TransferState
}
