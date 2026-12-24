package watch.toob.tv.redesign.phone

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import watch.toob.sharedutils.locale.LocaleContextWrapper
import watch.toob.sharedutils.locale.LocaleUpdater
import watch.toob.tv.R

internal interface BackgroundHost {
    val wanted: Boolean
    val session: MediaSessionCompat?
    val playing: Boolean
    val title: String
    val channel: String
    val videoId: String?
    val artUrls: List<String>
    fun showArt(videoId: String, art: Bitmap)
    fun expire()
    fun dismiss()
}

class PhonePlaybackService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var controller: MediaControllerCompat? = null
    private var token: MediaSessionCompat.Token? = null
    private var art: Bitmap? = null
    private var artFor: String? = null
    private var artTarget: CustomTarget<Bitmap>? = null
    private var shown: List<Any?>? = null
    private var idle = false
    private var closing = false
    private var front = false
    private var leaveIn = 0L
    private lateinit var wake: PowerManager.WakeLock
    private lateinit var wifi: WifiManager.WifiLock

    private val expired = Runnable {
        host?.expire()
        shut()
    }
    private val rest = Runnable { releaseLocks() }
    private val leave = Runnable { leaveFront() }
    private val orphan = Runnable { if (host?.session == null) shut() }
    private val update = Runnable { sync() }

    private val callback = object : MediaControllerCompat.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackStateCompat?) = refresh(if (state?.state == PlaybackStateCompat.STATE_STOPPED) END_MS else SOON_MS)

        override fun onMetadataChanged(metadata: MediaMetadataCompat?) = refresh()
    }

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) controller?.transportControls?.pause()
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleContextWrapper.wrap(base, LocaleUpdater.getSavedLocale(base)))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val power = applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        wake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "toob:background").apply { setReferenceCounted(false) }
        val network = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        wifi = network.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "toob:background").apply { setReferenceCounted(false) }
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, getString(R.string.toob_background_title), NotificationManager.IMPORTANCE_LOW)
            channel.setShowBadge(false)
            channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            notifications().createNotificationChannel(channel)
        }
        ContextCompat.registerReceiver(this, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            host?.dismiss()
            closing = false
            shut()
            return START_NOT_STICKY
        }
        late.removeCallbacks(release)
        bind()
        if (!enter()) {
            stopSelf()
            return START_NOT_STICKY
        }
        closing = false
        idle = false
        instance = this
        val owner = host
        if (owner == null || !owner.wanted) {
            shut()
            return START_NOT_STICKY
        }
        val controls = controller?.transportControls
        when (intent?.action) {
            PREVIOUS -> controls?.skipToPrevious()
            BACK -> controls?.sendCustomAction(PhoneSession.BACK, null)
            TOGGLE -> if (isPlaying(owner)) controls?.pause() else controls?.play()
            FORWARD -> controls?.sendCustomAction(PhoneSession.FORWARD, null)
            NEXT -> controls?.skipToNext()
        }
        refresh()
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        host?.dismiss()
        shut()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        if (!closing) late.postDelayed(release, EXPIRE_MS)
        main.removeCallbacksAndMessages(null)
        controller?.unregisterCallback(callback)
        controller = null
        artTarget?.let { Glide.with(applicationContext).clear(it) }
        artTarget = null
        runCatching { unregisterReceiver(noisy) }
        releaseLocks()
        super.onDestroy()
    }

    private fun refresh(delayMs: Long = SOON_MS) {
        if (closing) return
        main.removeCallbacks(update)
        main.postDelayed(update, delayMs)
    }

    private fun isPlaying(owner: BackgroundHost) = owner.playing && controller?.playbackState?.state != PlaybackStateCompat.STATE_STOPPED

    private fun sync() {
        if (closing) return
        bind()
        val owner = host
        if (owner == null) {
            shut()
            return
        }
        loadArt(owner)
        val playing = isPlaying(owner)
        if (playing) {
            idle = false
            main.removeCallbacks(expired)
            main.removeCallbacks(rest)
            stay()
            hold()
            if (!front) enter()
        } else {
            if (!idle) {
                idle = true
                main.postDelayed(rest, REST_MS)
                main.postDelayed(expired, EXPIRE_MS)
            }
            if (front) leaveSoon()
        }
        val now = listOf(owner.title, owner.channel, playing, picture(owner), token)
        if (now == shown) return
        shown = now
        runCatching { notifications().notify(ID, build()) }
    }

    private fun stay() {
        leaveIn = 0L
        main.removeCallbacks(leave)
    }

    private fun leaveSoon() {
        val wait = if (controller?.playbackState?.state == PlaybackStateCompat.STATE_PAUSED) LEAVE_MS else LEAVE_LATE_MS
        if (leaveIn in 1L..wait) return
        leaveIn = wait
        main.removeCallbacks(leave)
        main.postDelayed(leave, wait)
    }

    private fun leaveFront() {
        leaveIn = 0L
        if (closing || !front) return
        front = false
        @Suppress("DEPRECATION")
        stopForeground(false)
        runCatching { notifications().notify(ID, build()) }
    }

    private fun bind() {
        val session = host?.session
        if (session == null) {
            if (token != null) {
                controller?.unregisterCallback(callback)
                controller = null
                token = null
            }
            main.removeCallbacks(orphan)
            main.postDelayed(orphan, ORPHAN_MS)
            return
        }
        main.removeCallbacks(orphan)
        if (session.sessionToken == token) return
        controller?.unregisterCallback(callback)
        token = session.sessionToken
        if (!session.isActive) session.isActive = true
        controller = MediaControllerCompat(applicationContext, session).also { it.registerCallback(callback, main) }
    }

    private fun picture(owner: BackgroundHost): Bitmap? = art?.takeIf { artFor == owner.videoId }

    private fun loadArt(owner: BackgroundHost) {
        val id = owner.videoId ?: return
        if (id == artFor || owner.artUrls.isEmpty()) return
        artFor = id
        art = null
        artTarget?.let { Glide.with(applicationContext).clear(it) }
        loadArt(id, owner.artUrls, 0)
    }

    private fun loadArt(id: String, urls: List<String>, index: Int) {
        val url = urls.getOrNull(index) ?: return
        val target = object : CustomTarget<Bitmap>(480, 270) {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                if (artFor != id || closing) return
                val own = runCatching { resource.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
                art = own
                host?.showArt(id, own)
                refresh()
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                main.post { if (artFor == id && !closing) loadArt(id, urls, index + 1) }
            }

            override fun onLoadCleared(placeholder: Drawable?) = Unit
        }
        artTarget = target
        Glide.with(applicationContext).asBitmap().load(url).centerCrop().into(target)
    }

    private fun enter(): Boolean {
        val note = build()
        val entered = runCatching {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(ID, note)
        }.isSuccess
        if (entered) {
            front = true
            stay()
        }
        return entered
    }

    private fun build(): Notification {
        val owner = host
        val playing = owner != null && isPlaying(owner)
        val style = MediaStyle().setShowActionsInCompactView(0, 2, 4)
        token?.let { style.setMediaSession(it) }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.toob_note)
            .setContentTitle(owner?.title?.ifBlank { null } ?: getString(R.string.toob_background_title))
            .setContentText(owner?.channel.orEmpty())
            .setLargeIcon(owner?.let(::picture))
            .setContentIntent(PhoneSession.openApp(this))
            .setDeleteIntent(command(STOP))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setColor(0xFFE50914.toInt())
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setOngoing(playing)
            .addAction(R.drawable.toob_media_previous, getString(R.string.toob_btn_previous), command(PREVIOUS))
            .addAction(R.drawable.toob_media_back, getString(R.string.toob_btn_back10), command(BACK))
            .addAction(
                if (playing) R.drawable.toob_media_pause else R.drawable.toob_media_play,
                getString(if (playing) R.string.toob_btn_pause else R.string.toob_btn_play), command(TOGGLE),
            )
            .addAction(R.drawable.toob_media_forward, getString(R.string.toob_btn_forward10), command(FORWARD))
            .addAction(R.drawable.toob_media_next, getString(R.string.toob_btn_next), command(NEXT))
            .setStyle(style)
            .build()
    }

    private fun command(action: String): PendingIntent =
        PendingIntent.getService(this, action.hashCode(), Intent(this, PhonePlaybackService::class.java).setAction(action), PhoneSession.flags())

    private fun notifications() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @SuppressLint("WakelockTimeout")
    private fun hold() {
        if (!wake.isHeld) wake.acquire()
        if (!wifi.isHeld) wifi.acquire()
    }

    private fun releaseLocks() {
        if (wake.isHeld) wake.release()
        if (wifi.isHeld) wifi.release()
    }

    private fun shut() {
        if (closing) return
        closing = true
        if (instance === this) instance = null
        main.removeCallbacksAndMessages(null)
        releaseLocks()
        @Suppress("DEPRECATION")
        stopForeground(true)
        front = false
        notifications().cancel(ID)
        stopSelf()
    }

    internal companion object {
        private const val CHANNEL = "toob_background"
        private const val ID = 7411
        private const val PREVIOUS = "toob.action.PREVIOUS"
        private const val BACK = "toob.action.BACK"
        private const val TOGGLE = "toob.action.TOGGLE"
        private const val FORWARD = "toob.action.FORWARD"
        private const val NEXT = "toob.action.NEXT"
        private const val STOP = "toob.action.STOP"
        private const val SOON_MS = 60L
        private const val END_MS = 2_000L
        private const val REST_MS = 60_000L
        private const val EXPIRE_MS = 600_000L
        private const val LEAVE_MS = 1_500L
        private const val LEAVE_LATE_MS = 30_000L
        private const val ORPHAN_MS = 5_000L

        var host: BackgroundHost? = null

        @SuppressLint("StaticFieldLeak")
        private var instance: PhonePlaybackService? = null

        private val late = Handler(Looper.getMainLooper())
        private val release = Runnable { host?.let { if (instance == null && !it.playing) it.expire() } }

        fun start(context: Context) {
            val current = instance
            if (current != null) current.refresh()
            else runCatching { ContextCompat.startForegroundService(context, Intent(context, PhonePlaybackService::class.java)) }
        }

        fun poke() {
            instance?.refresh()
        }

        fun stop() {
            instance?.shut()
        }

        fun dismiss(): Boolean {
            val current = instance ?: return false
            host?.dismiss()
            current.shut()
            return true
        }
    }
}
