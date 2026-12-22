package watch.toob.ios

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.ComposeUIViewController
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.outputVolume
import platform.AVFAudio.setActive
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVMediaCharacteristicLegible
import platform.AVFoundation.AVMediaSelectionGroup
import platform.AVFoundation.AVMediaSelectionOption
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.AVPlayerTimeControlStatusPaused
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.addPeriodicTimeObserverForInterval
import platform.AVFoundation.asset
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.loadedTimeRanges
import platform.AVFoundation.mediaSelectionGroupForMediaCharacteristic
import platform.AVFoundation.pause
import platform.AVFoundation.playImmediatelyAtRate
import platform.AVFoundation.playbackLikelyToKeepUp
import platform.AVFoundation.preferredMaximumResolution
import platform.AVFoundation.presentationSize
import platform.AVFoundation.removeTimeObserver
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.selectMediaOption
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.CMTimeRangeValue
import platform.AVKit.AVPictureInPictureController
import platform.CoreGraphics.CGRectZero
import platform.QuartzCore.CATransaction
import platform.CoreGraphics.CGSizeMake
import platform.CoreGraphics.CGSizeZero
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.CoreMedia.CMTimeRangeGetEnd
import platform.Foundation.NSBundle
import platform.Foundation.NSLocale
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSValue
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.dataTaskWithURL
import platform.Foundation.preferredLanguages
import platform.MediaPlayer.MPChangePlaybackPositionCommandEvent
import platform.MediaPlayer.MPMediaItemArtwork
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyArtwork
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UIInterfaceOrientationMask
import platform.UIKit.UIInterfaceOrientationMaskAllButUpsideDown
import platform.UIKit.UIInterfaceOrientationMaskLandscape
import platform.UIKit.UIInterfaceOrientationMaskPortrait
import platform.UIKit.UIScreen
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneGeometryPreferencesIOS
import platform.UIKit.popoverPresentationController
import platform.UIKit.setNeedsUpdateOfSupportedInterfaceOrientations
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

object Orientation {
    var mask: UIInterfaceOrientationMask = UIInterfaceOrientationMaskAllButUpsideDown
}

private class Defaults : Store {
    private val store = NSUserDefaults.standardUserDefaults
    override fun get(key: String): String? = store.stringForKey(key)
    override fun put(key: String, value: String?) {
        if (value == null) store.removeObjectForKey(key) else store.setObject(value, key)
    }
}

@OptIn(ExperimentalForeignApi::class)
private class PlayerView(private val layerOfPlayer: AVPlayerLayer) : UIView(CGRectZero.readValue()) {
    init {
        backgroundColor = UIColor.blackColor
        layer.addSublayer(layerOfPlayer)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        layerOfPlayer.setFrame(bounds)
        CATransaction.commit()
    }
}

@OptIn(ExperimentalForeignApi::class)
private class AppleEngine : VideoEngine {
    private val player = AVPlayer()
    private val layer = AVPlayerLayer.playerLayerWithPlayer(player).apply { videoGravity = AVLayerVideoGravityResizeAspect }
    private val pictureInPicture = if (AVPictureInPictureController.isPictureInPictureSupported()) AVPictureInPictureController(layer).apply { canStartPictureInPictureAutomaticallyFromInline = true } else null
    private var rate = 1f
    private var height = 0
    private var group: AVMediaSelectionGroup? = null
    private var info = mutableMapOf<Any?, Any?>()
    private var artwork = 0
    private var shownDuration = 0L
    private var shownPlaying = false
    private var observer: Any? = null

    init {
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, null)
        session.setActive(true, null)
        val remote = MPRemoteCommandCenter.sharedCommandCenter()
        remote.playCommand.addTargetWithHandler { play(); MPRemoteCommandHandlerStatusSuccess }
        remote.pauseCommand.addTargetWithHandler { pause(); MPRemoteCommandHandlerStatusSuccess }
        remote.togglePlayPauseCommand.addTargetWithHandler { if (playing) pause() else play(); MPRemoteCommandHandlerStatusSuccess }
        remote.skipBackwardCommand.preferredIntervals = listOf(10)
        remote.skipBackwardCommand.addTargetWithHandler { seek((positionMs - 10_000).coerceAtLeast(0)); MPRemoteCommandHandlerStatusSuccess }
        remote.skipForwardCommand.preferredIntervals = listOf(10)
        remote.skipForwardCommand.addTargetWithHandler { seek(positionMs + 10_000); MPRemoteCommandHandlerStatusSuccess }
        remote.changePlaybackPositionCommand.addTargetWithHandler { event ->
            (event as? MPChangePlaybackPositionCommandEvent)?.let { seek((it.positionTime * 1000).toLong()) }
            MPRemoteCommandHandlerStatusSuccess
        }
        observer = player.addPeriodicTimeObserverForInterval(CMTimeMakeWithSeconds(1.0, 600), null) { _ -> if (item != null && (durationMs != shownDuration || playing != shownPlaying)) publish() }
    }

    private val item: AVPlayerItem? get() = player.currentItem

    override val positionMs: Long get() = millis(CMTimeGetSeconds(player.currentTime()))
    override val durationMs: Long get() = item?.let { millis(CMTimeGetSeconds(it.duration)) } ?: 0L
    override val bufferedMs: Long
        get() {
            val range = item?.loadedTimeRanges?.lastOrNull() as? NSValue ?: return 0L
            return millis(CMTimeGetSeconds(CMTimeRangeGetEnd(range.CMTimeRangeValue)))
        }
    override val playing: Boolean get() = player.timeControlStatus != AVPlayerTimeControlStatusPaused
    override val ready: Boolean get() = item?.let { it.status == AVPlayerItemStatusReadyToPlay && (it.playbackLikelyToKeepUp || !playing) } == true
    override val ended: Boolean get() = durationMs > 0 && positionMs >= durationMs - 400
    override val failed: Boolean get() = item?.status == AVPlayerItemStatusFailed
    override val aspect: Float get() = item?.presentationSize?.useContents { if (height > 0 && width > 0) (width / height).toFloat() else 0f } ?: 0f
    override val captions: List<String>
        get() {
            val found = item?.asset?.mediaSelectionGroupForMediaCharacteristic(AVMediaCharacteristicLegible)
            group = found
            return found?.options.orEmpty().mapNotNull { (it as? AVMediaSelectionOption)?.displayName }
        }

    private fun millis(seconds: Double): Long = if (seconds.isNaN() || seconds.isInfinite()) 0L else (seconds * 1000).toLong()

    override fun load(url: String, title: String, artist: String, imageUrl: String?, startMs: Long) {
        val source = NSURL.URLWithString(url) ?: return
        val fresh = AVPlayerItem(AVURLAsset.URLAssetWithURL(source, null))
        player.replaceCurrentItemWithPlayerItem(fresh)
        limitHeight(height)
        if (startMs > 0) seek(startMs)
        info = mutableMapOf(MPMediaItemPropertyTitle to title, MPMediaItemPropertyArtist to artist)
        shownDuration = 0L
        publish()
        loadArtwork(imageUrl)
    }

    private fun loadArtwork(imageUrl: String?) {
        val token = ++artwork
        val source = imageUrl?.let { NSURL.URLWithString(it) } ?: return
        NSURLSession.sharedSession.dataTaskWithURL(source) { data, _, _ ->
            val image = data?.let { UIImage.imageWithData(it) } ?: return@dataTaskWithURL
            dispatch_async(dispatch_get_main_queue()) {
                if (token == artwork) {
                    info[MPMediaItemPropertyArtwork] = MPMediaItemArtwork(image.size) { image }
                    publish()
                }
            }
        }.resume()
    }

    private fun publish() {
        if (item == null) return
        shownDuration = durationMs
        shownPlaying = playing
        if (shownDuration > 0) info[MPMediaItemPropertyPlaybackDuration] = shownDuration / 1000.0
        info[MPNowPlayingInfoPropertyPlaybackRate] = if (shownPlaying) rate.toDouble() else 0.0
        info[MPNowPlayingInfoPropertyElapsedPlaybackTime] = positionMs / 1000.0
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = info
    }

    override fun play() {
        player.playImmediatelyAtRate(rate)
        publish()
    }

    override fun pause() {
        player.pause()
        publish()
    }

    override fun seek(ms: Long) {
        player.seekToTime(CMTimeMakeWithSeconds(ms / 1000.0, 600)) { _ -> dispatch_async(dispatch_get_main_queue()) { if (item != null) publish() } }
    }

    override fun speed(value: Float) {
        rate = value
        if (playing) player.playImmediatelyAtRate(value)
    }

    override fun limitHeight(height: Int) {
        this.height = height
        item?.preferredMaximumResolution = if (height == 0) CGSizeZero.readValue() else CGSizeMake(height * 16.0 / 9.0, height.toDouble())
    }

    override fun caption(index: Int?) {
        val list = group ?: return
        item?.selectMediaOption(index?.let { list.options.getOrNull(it) as? AVMediaSelectionOption }, list)
    }

    override fun release() {
        artwork++
        observer?.let { player.removeTimeObserver(it) }
        observer = null
        with(MPRemoteCommandCenter.sharedCommandCenter()) {
            listOf(playCommand, pauseCommand, togglePlayPauseCommand, skipBackwardCommand, skipForwardCommand, changePlaybackPositionCommand).forEach { it.removeTarget(null) }
        }
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
    }

    @Composable
    override fun Surface(modifier: Modifier) {
        UIKitView(
            factory = { PlayerView(layer) }, modifier = modifier,
            properties = UIKitInteropProperties(interactionMode = null, isNativeAccessibilityEnabled = false),
        )
    }
}

private class PhoneHost : Host {
    lateinit var controller: UIViewController

    override val levels = ScreenLevels(
        brightness = { UIScreen.mainScreen.brightness.toFloat() },
        setBrightness = { UIScreen.mainScreen.brightness = it.toDouble() },
        volume = { AVAudioSession.sharedInstance().outputVolume },
        setVolume = {},
    )

    override fun openUrl(url: String) {
        NSURL.URLWithString(url)?.let { UIApplication.sharedApplication.openURL(it, emptyMap<Any?, Any>(), null) }
    }

    override fun share(url: String) {
        val link = NSURL.URLWithString(url) ?: return
        val sheet = UIActivityViewController(listOf(link), null)
        sheet.popoverPresentationController?.sourceView = controller.view
        controller.presentViewController(sheet, true, null)
    }

    override fun fullscreen(on: Boolean) {
        Orientation.mask = if (on) UIInterfaceOrientationMaskLandscape else UIInterfaceOrientationMaskPortrait
        controller.setNeedsUpdateOfSupportedInterfaceOrientations()
        val scene = UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
        scene?.requestGeometryUpdateWithPreferences(UIWindowSceneGeometryPreferencesIOS(Orientation.mask)) {}
        if (!on) Orientation.mask = UIInterfaceOrientationMaskAllButUpsideDown
    }

    override fun engine(): VideoEngine = AppleEngine()
}

fun MainViewController(): UIViewController {
    val http = HttpClient(Darwin)
    val store = Defaults()
    val tag = (NSLocale.preferredLanguages.firstOrNull() as? String) ?: "en"
    val code = Words.pick(tag)
    val country = NSLocale.currentLocale.countryCode ?: "US"
    val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "1.0.1"
    val tube = YouTube(http, store, code, country)
    val remote = Remote(http, store, version, code)
    val host = PhoneHost()
    val controller = ComposeUIViewController { ToobApp(tube, store, remote, host, version, tag, WindowInsets.safeDrawing.asPaddingValues()) }
    host.controller = controller
    return controller
}
