package watch.toob.youtubeapi.utils

import watch.toob.googlecommon.common.converters.regexp.RegExp

internal class ChannelId {
    @RegExp("<link rel=\"canonical\" href=\"https://www.youtube.com/channel/([\\w-]+)\">")
    var channelId: String? = null
        private set
}
