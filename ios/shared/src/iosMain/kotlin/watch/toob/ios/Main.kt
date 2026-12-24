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
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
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
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.CoreGraphics.CGRectZero
import platform.QuartzCore.CATransaction
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.CoreGraphics.CGSizeMake
import platform.CoreGraphics.CGSizeZero
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.CoreMedia.CMTimeRangeGetEnd
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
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
import platform.UIKit.UIAccessibilityIsVoiceOverRunning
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
    private val secrets = setOf("refresh", "access")
    private val cache = HashMap<String, String>()

    init {
        if (store.stringForKey("keychain") == null) {
            secrets.forEach { Keychain.delete(it) }
            store.setObject("1", "keychain")
        }
        secrets.forEach { key -> store.stringForKey(key)?.let { put(key, it) } }
        indexPositions()
    }

    override fun get(key: String): String? {
        if (key !in secrets) return store.stringForKey(key)
        return cache[key] ?: (store.stringForKey(key) ?: Keychain.read(key))?.also { cache[key] = it }
    }

    override fun put(key: String, value: String?) {
        if (key in secrets) {
            if (value == null) cache.remove(key) else cache[key] = value
            if (value != null && Keychain.write(key, value)) {
                store.removeObjectForKey(key)
                return
            }
            Keychain.delete(key)
        }
        if (value == null) store.removeObjectForKey(key) else store.setObject(value, key)
    }

    private fun indexPositions() {
        if (store.stringForKey("positions") != null) return
        val old = store.dictionaryRepresentation().keys.mapNotNull { it as? String }.filter { it.startsWith("pos-") }
        old.drop(200).forEach { store.removeObjectForKey(it) }
        store.setObject(old.take(200).joinToString(",") { it.removePrefix("pos-") }, "positions")
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private object Keychain {
    private const val SERVICE = "watch.toob.ios.account"

    private fun <T> query(key: String, extra: Map<CFStringRef?, CFTypeRef?> = emptyMap(), block: (CFDictionaryRef?) -> T): T {
        val service = CFBridgingRetain(SERVICE)
        val account = CFBridgingRetain(key)
        val dictionary = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        CFDictionaryAddValue(dictionary, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(dictionary, kSecAttrService, service)
        CFDictionaryAddValue(dictionary, kSecAttrAccount, account)
        extra.forEach { (name, value) -> CFDictionaryAddValue(dictionary, name, value) }
        try {
            return block(dictionary)
        } finally {
            CFRelease(dictionary)
            CFRelease(service)
            CFRelease(account)
        }
    }

    fun read(key: String): String? = query(key, mapOf(kSecReturnData to kCFBooleanTrue, kSecMatchLimit to kSecMatchLimitOne)) { dictionary ->
        memScoped {
            val result = alloc<CFTypeRefVar>()
            if (SecItemCopyMatching(dictionary, result.ptr) != errSecSuccess) return@memScoped null
            val data = CFBridgingRelease(result.value) as? NSData ?: return@memScoped null
            data.bytes?.reinterpret<ByteVar>()?.readBytes(data.length.toInt())?.decodeToString()
        }
    }

    fun write(key: String, value: String): Boolean {
        delete(key)
        val data = CFBridgingRetain(NSString.create(string = value).dataUsingEncoding(NSUTF8StringEncoding))
        val added = query(key, mapOf(kSecValueData to data, kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)) { SecItemAdd(it, null) == errSecSuccess }
        CFRelease(data)
        return added && read(key) == value
    }

    fun delete(key: String) {
        query(key) { SecItemDelete(it) }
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

private object RemoteKeys {
    var owner: AppleEngine? = null

    init {
        val remote = MPRemoteCommandCenter.sharedCommandCenter()
        remote.playCommand.addTargetWithHandler { owner?.resume(); MPRemoteCommandHandlerStatusSuccess }
        remote.pauseCommand.addTargetWithHandler { owner?.pause(); MPRemoteCommandHandlerStatusSuccess }
        remote.togglePlayPauseCommand.addTargetWithHandler { owner?.let { if (it.playing) it.pause() else it.resume() }; MPRemoteCommandHandlerStatusSuccess }
        remote.skipBackwardCommand.preferredIntervals = listOf(10)
        remote.skipBackwardCommand.addTargetWithHandler { owner?.let { it.seek((it.positionMs - 10_000).coerceAtLeast(0)) }; MPRemoteCommandHandlerStatusSuccess }
        remote.skipForwardCommand.preferredIntervals = listOf(10)
        remote.skipForwardCommand.addTargetWithHandler { owner?.let { it.seek(it.positionMs + 10_000) }; MPRemoteCommandHandlerStatusSuccess }
        remote.changePlaybackPositionCommand.addTargetWithHandler { event ->
            (event as? MPChangePlaybackPositionCommandEvent)?.let { owner?.seek((it.positionTime * 1000).toLong()) }
            MPRemoteCommandHandlerStatusSuccess
        }
    }

    fun claim(engine: AppleEngine) {
        owner = engine
    }

    fun drop(engine: AppleEngine) {
        if (owner !== engine) return
        owner = null
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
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
    private var artworkUrl: String? = null
    private var shownDuration = 0L
    private var shownPlaying = false
    private var observer: Any? = null

    override var onTick: (() -> Unit)? = null

    init {
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, null)
        session.setActive(true, null)
        observer = player.addPeriodicTimeObserverForInterval(CMTimeMakeWithSeconds(1.0, 600), null) { _ ->
            onTick?.invoke()
            if (item != null && (durationMs != shownDuration || playing != shownPlaying)) publish()
        }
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
        RemoteKeys.claim(this)
        limitHeight(height)
        if (startMs > 0) seek(startMs)
        info = mutableMapOf(MPMediaItemPropertyTitle to title, MPMediaItemPropertyArtist to artist)
        shownDuration = 0L
        publish()
        artworkUrl = imageUrl
        loadArtwork(imageUrl) {}
    }

    override fun retitle(title: String, imageUrl: String?, onImageFail: () -> Unit) {
        info[MPMediaItemPropertyTitle] = title
        publish()
        if (imageUrl == artworkUrl) return
        artworkUrl = imageUrl
        loadArtwork(imageUrl, onImageFail)
    }

    private fun loadArtwork(imageUrl: String?, onFail: () -> Unit) {
        val token = ++artwork
        val source = imageUrl?.let { NSURL.URLWithString(it) } ?: return
        NSURLSession.sharedSession.dataTaskWithURL(source) { data, _, _ ->
            val image = data?.let { UIImage.imageWithData(it) }
            dispatch_async(dispatch_get_main_queue()) {
                if (token == artwork && image == null) onFail()
                if (token == artwork && image != null) {
                    info[MPMediaItemPropertyArtwork] = MPMediaItemArtwork(image.size) { image }
                    publish()
                }
            }
        }.resume()
    }

    private fun publish() {
        if (item == null || RemoteKeys.owner !== this) return
        shownDuration = durationMs
        shownPlaying = playing
        if (shownDuration > 0) info[MPMediaItemPropertyPlaybackDuration] = shownDuration / 1000.0
        info[MPNowPlayingInfoPropertyPlaybackRate] = if (shownPlaying) rate.toDouble() else 0.0
        info[MPNowPlayingInfoPropertyElapsedPlaybackTime] = positionMs / 1000.0
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = info
    }

    override fun play() {
        if (item != null) RemoteKeys.claim(this)
        player.playImmediatelyAtRate(rate)
        publish()
    }

    override fun pause() {
        player.pause()
        publish()
    }

    fun resume() {
        if (!ended) {
            play()
            return
        }
        player.seekToTime(CMTimeMakeWithSeconds(0.0, 600)) { _ -> dispatch_async(dispatch_get_main_queue()) { if (item != null) play() } }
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

    override fun unload() {
        artwork++
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        RemoteKeys.drop(this)
    }

    override fun release() {
        onTick = null
        unload()
        observer?.let { player.removeTimeObserver(it) }
        observer = null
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

    override fun screenReader(): Boolean = UIAccessibilityIsVoiceOverRunning()
}

fun MainViewController(): UIViewController {
    val http = HttpClient(Darwin)
    val store = Defaults()
    val tag = (NSLocale.preferredLanguages.firstOrNull() as? String) ?: "en"
    val country = NSLocale.currentLocale.countryCode ?: "US"
    val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "1.1.0"
    val tube = YouTube(http, store, country)
    val remote = Remote(http, store, version, NSBundle.mainBundle.objectForInfoDictionaryKey("TOOBTest") != null)
    val host = PhoneHost()
    val controller = ComposeUIViewController { ToobApp(tube, store, remote, host, version, tag, WindowInsets.safeDrawing.asPaddingValues()) }
    host.controller = controller
    return controller
}
