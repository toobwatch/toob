package watch.toob.youtubeapi.innertube.models

import watch.toob.youtubeapi.common.models.gen.ResponseContext

internal data class InnertubeConfigResult(
    val responseContext: ResponseContext?,
    val configData: String?
)
