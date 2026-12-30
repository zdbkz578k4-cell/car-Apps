package app.darb.car.library.player

import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.source.MediaSource
import app.darb.car.DarbPrefs
import app.darb.car.library.LibraryNow
import app.darb.car.library.Places
import app.darb.car.library.Section
import app.darb.car.library.Station
import app.darb.car.library.Web
import app.darb.car.library.sound.CarOrPhoneOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import net.prototux.aare.DiagLog
import net.prototux.aare.R
import net.prototux.aare.player.CarPlayerAudio
import java.io.IOException

/**
 * The library's player: plays to the car while one is connected ([CarOrPhoneOutput]) and on the
 * phone otherwise, goes on from where things were left, and waits out a road without a network.
 * On the main thread.
 */
@OptIn(UnstableApi::class)
internal class LibraryPlayer(
    private val context: Context,
    private val places: Places,
    private val prefs: DarbPrefs,
    private val scope: CoroutineScope,
    private val events: Events,
) {
    interface Events {
        /** Something to say over what's shown, for a moment. */
        fun notice(message: String)

        /** Another section's track plays, or what its buttons say has changed. */
        fun buttonsChanged()

        /** How much of [id] was heard isn't what the lists show any more. */
        fun placeChanged(id: String)
    }

    private val audio = context.getSystemService(AudioManager::class.java)
    private val networks = context.getSystemService(ConnectivityManager::class.java)

    private val exo: ExoPlayer = ExoPlayer.Builder(context, renderers(context), sources(context))
        .setAudioAttributes(VOICE, true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .setLoadControl(DefaultLoadControl.Builder()
            .setBufferDurationsMs(BUFFER_MS, LONGEST_BUFFER_MS, START_MS, AGAIN_MS)
            .setTargetBufferBytes(BUFFER_BYTES)
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(BACK_BUFFER_MS, true)
            .build())
        .setSeekBackIncrementMs(BACK_MS)
        .setSeekForwardIncrementMs(FORWARD_MS)
        // None of these is a fault here: a car that takes no sound yet, a road without a network, a
        // long call, a recording longer than its file says. What is one, [StuckSound] tells.
        .setStuckPlayingDetectionTimeoutMs(Int.MAX_VALUE)
        .setStuckBufferingDetectionTimeoutMs(Int.MAX_VALUE)
        .setStuckSuppressedDetectionTimeoutMs(Int.MAX_VALUE)
        .setStuckPlayingNotEndingTimeoutMs(Int.MAX_VALUE)
        .build()

    // Before the screens' player, which then shows what this one made of an event.
    private val follower = Follower().also { exo.addListener(it); exo.addAnalyticsListener(it) }
    private val spoken = Spoken(exo)

    /** The player the screens see and command. */
    val player: Player get() = spoken

    /** The track that plays or is paused, by its id in the library; null before one was chosen. */
    val id: String? get() = exo.currentMediaItem?.mediaId
    val section: Section? get() = Section.ofMediaId(id)
    private val live: Boolean get() = section == Section.RADIO

    /** The surah that plays is said again and again, to learn it by heart. */
    var repeats = false
        private set

    init {
        exo.setHandleAudioBecomingNoisy(!CarPlayerAudio.toCar.value)
        scope.launch { CarPlayerAudio.toCar.drop(1).collect(::carChanged) }
    }

    fun release() {
        follower.keepPlace()
        CarPlayerAudio.setLibrary(false)
        spoken.release()
    }

    /** The car's sound came or went: what plays moves to it, or stops with it. */
    private fun carChanged(toCar: Boolean) {
        // Headphones let go of by a phone that's in the car change nothing there.
        exo.setHandleAudioBecomingNoisy(!toCar)
        val played = exo.playWhenReady
        if (!toCar) exo.pause()
        if (exo.playbackState != Player.STATE_READY && exo.playbackState != Player.STATE_BUFFERING) return
        if (live) {
            exo.stop()
            if (toCar && played) exo.prepare()
        } else {
            // The player asks for its sound output anew after a jump, but takes one to the very same
            // place for none: a little back, which isn't noticed.
            val at = exo.currentPosition
            exo.seekTo(if (at > MOVED_BACK_MS) at - MOVED_BACK_MS else at + MOVED_BACK_MS)
        }
    }

    fun nextSpeed() {
        val at = SPEEDS.indexOfFirst { it >= prefs.speed - 0.01f }
        prefs.speed = SPEEDS[(at + 1).mod(SPEEDS.size)]
        settle()
    }

    fun repeat(on: Boolean) {
        repeats = on
        settle()
    }

    /** Pace, repeating, giving way to prompts and buttons, as what plays needs them. */
    private fun settle() {
        val section = section
        val speed = if (section == Section.PODCAST || section == Section.ADAB) prefs.speed else 1f
        if (exo.playbackParameters.speed != speed) exo.playbackParameters = PlaybackParameters(speed)
        // A broadcast that breaks off starts again, rather than giving way to the next station.
        val mode = if (live || (section == Section.QURAN && repeats)) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        if (exo.repeatMode != mode) exo.repeatMode = mode
        val sound = if (Station.isGeneral(exo.currentMediaItem?.mediaId)) MUSIC else VOICE
        if (exo.audioAttributes != sound) exo.setAudioAttributes(sound, follower.asksFocus)
        events.buttonsChanged()
    }

    private fun fail(@StringRes message: Int, error: PlaybackException?) {
        spoken.error = PlaybackException(context.getString(message), error, error?.errorCode ?: PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
    }

    private fun online(): Boolean = runCatching {
        networks?.activeNetwork?.let(networks::getNetworkCapabilities)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrNull() ?: false

    /** The player as the screens see it: when it stopped by itself, it says why in the listener's own language. */
    private class Spoken(player: Player) : ForwardingSimpleBasePlayer(player) {
        var error: PlaybackException? = null
            set(value) {
                if (field === value) return
                field = value
                invalidateState()
            }

        override fun getState(): State {
            val state = super.getState()
            val error = error ?: return state
            return if (state.playbackState == STATE_IDLE) state.buildUpon().setPlayerError(error).build() else state
        }
    }

    /** What the player does, followed: places, the car's channel, the network, and what to do when something doesn't play. */
    private inner class Follower : Player.Listener, AnalyticsListener {
        /** The phone's audio focus is asked for; not while a car plays and Android refuses it (see [onPlayWhenReadyChanged]). */
        var asksFocus = true
            private set

        /** How long the current track is, as last known: the player doesn't tell once it moved on. */
        private var durationMs = 0L
        private var heardBeforeMs = 0L
        private var hearingSince = 0L
        private val heardMs: Long get() = heardBeforeMs + if (hearingSince != 0L) SystemClock.elapsedRealtime() - hearingSince else 0
        private var ticking: Job? = null
        private val stuck = StuckSound()
        private var minding: Job? = null
        /** Something was heard that the lists don't show yet. */
        private var toShow = false

        /** Tracks left out in a row because their site didn't have them. */
        private var skipped = 0
        /** How often a broadcast began again without ever going on. */
        private var restarts = 0
        /** When playing was last asked for. */
        private var askedAt = 0L
        private var stateBefore = Player.STATE_IDLE
        private var heldBackSince = 0L
        private var noNetworkSaidAt = 0L

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            LibraryNow.set(section, mediaItem?.mediaMetadata?.artworkUri)
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                // A station that ends as soon as it starts isn't broadcasting.
                if (live && ++restarts > MOST_RESTARTS) {
                    exo.stop()
                    fail(R.string.darb_lib_station_silent, null)
                }
                return
            }
            durationMs = 0
            restarts = 0
            settle()
            val id = mediaItem?.mediaId ?: return
            // A track come to by itself or by "next" goes on from where it was left, like a chosen one.
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED && exo.currentPosition < START_OVER_MS) {
                places.start(id).takeIf { it > 0 }?.let(exo::seekTo)
            }
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            val byItself = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
            val old = oldPosition.mediaItem?.mediaId ?: return
            if (!byItself && old == newPosition.mediaItem?.mediaId) return
            if (Section.ofMediaId(old) != Section.RADIO) {
                if (byItself) places.finish(old, durationMs.takeIf { it > 0 } ?: oldPosition.positionMs)
                else if (heardMs > HEARD_MS) places.save(old, oldPosition.positionMs, durationMs)
                events.placeChanged(old)
            }
            heardBeforeMs = 0
            if (hearingSince != 0L) hearingSince = SystemClock.elapsedRealtime()
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_BUFFERING && stateBefore == Player.STATE_IDLE) askedAt = SystemClock.elapsedRealtime()
            stateBefore = state
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            val now = SystemClock.elapsedRealtime()
            if (playWhenReady) {
                askedAt = now
                return
            }
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS && asksFocus && now - askedAt < REFUSED_MS &&
                CarPlayerAudio.toCar.value && audio?.mode == AudioManager.MODE_NORMAL) {
                // Refused, not lost: newer Androids don't give the phone's audio focus to an app that
                // isn't open on the phone. The sound goes to the car, which grants its own.
                asksFocus = false
                exo.setAudioAttributes(exo.audioAttributes, false)
                exo.play()
                return
            }
            if (!asksFocus) {
                asksFocus = true
                exo.setAudioAttributes(exo.audioAttributes, true)
            }
            // Playing on after a pause is hearing the broadcast as it is then.
            if (live) exo.stop()
        }

        override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
            val now = SystemClock.elapsedRealtime()
            if (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                heldBackSince = now
                return
            }
            // After a call, a broadcast is heard as it is now, not as it was when the phone rang.
            if (live && exo.playWhenReady && heldBackSince != 0L && now - heldBackSince > LIVE_AGAIN_MS) {
                exo.stop()
                exo.prepare()
            }
            heldBackSince = 0
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (exo.duration > 0) durationMs = exo.duration
            val on = exo.playbackState == Player.STATE_READY || exo.playbackState == Player.STATE_BUFFERING
            if (on) spoken.error = null
            // Not during a prompt or a call: the car's media channel is then for what else the phone plays.
            CarPlayerAudio.setLibrary(on && exo.playWhenReady && exo.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE)
            if (exo.isPlaying) {
                if (hearingSince == 0L) hearingSince = SystemClock.elapsedRealtime()
                if (ticking?.isActive != true) ticking = scope.launch { tick() }
                toShow = true
            } else if (hearingSince != 0L) {
                heardBeforeMs = heardMs
                hearingSince = 0
                ticking?.cancel()
                keepPlace()
            }
            // Waiting for more of it to come isn't a stop: on a road where that happens again and
            // again, the lists aren't made anew each time.
            val waits = exo.playbackState == Player.STATE_BUFFERING && exo.playWhenReady
            if (waits && exo.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                if (minding?.isActive != true) minding = scope.launch { mind() }
            } else {
                minding?.cancel()
                stuck.plays()
            }
            if (toShow && !exo.isPlaying && !waits) {
                toShow = false
                exo.currentMediaItem?.let { this@LibraryPlayer.events.placeChanged(it.mediaId) }
            }
        }

        /** Keeps the place while it plays, so little is lost whatever happens to the phone. */
        private suspend fun tick() {
            while (true) {
                delay(TICK_MS)
                if (heardMs > HEARD_MS) skipped = 0
                if (heardMs > SETTLED_MS) { restarts = 0; stuck.settled() }
                keepPlace()
            }
        }

        /** While it waits: a player that's stuck begins again from the same place. */
        private suspend fun mind() {
            while (true) {
                delay(MIND_MS)
                if (!stuck.at(SystemClock.elapsedRealtime(), exo.currentPosition, exo.totalBufferedDuration)) continue
                DiagLog.add("library: no sound with ${exo.totalBufferedDuration / 1000} s loaded; beginning again from there")
                exo.stop()
                exo.prepare()
            }
        }

        fun keepPlace() {
            // A track that was only passed by isn't one that was left.
            val id = exo.currentMediaItem?.mediaId?.takeIf { heardMs > HEARD_MS } ?: return
            places.save(id, exo.currentPosition, if (live) 0 else durationMs)
        }

        // -------------------------------------------------------------- when it doesn't play

        override fun onPlayerError(error: PlaybackException) {
            val code = error.errorCode
            if (code == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                exo.seekToDefaultPosition()
                exo.prepare()
                return
            }
            val answer = Patience.answer(error)
            val unusable = code == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE || code == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
                code in PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED until PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED
            when {
                live && (answer != null || unusable) -> fail(R.string.darb_lib_station_silent, error)
                unusable || answer != null && Patience.gone(answer) ->
                    if (exo.playWhenReady && exo.hasNextMediaItem() && skipped < MOST_SKIPPED) {
                        skipped++
                        events.notice(context.getString(R.string.darb_lib_skipped, exo.mediaMetadata.title ?: ""))
                        exo.seekToNextMediaItem()
                        exo.prepare()
                    } else fail(R.string.darb_lib_gone, error)
                answer != null -> fail(R.string.darb_lib_no_answer, error)
                code in PlaybackException.ERROR_CODE_IO_UNSPECIFIED until PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                    fail(if (online()) R.string.darb_lib_no_answer else R.string.darb_lib_no_network, error)
                else -> fail(R.string.darb_lib_failed, error)
            }
        }

        override fun onLoadError(eventTime: AnalyticsListener.EventTime, loadEventInfo: LoadEventInfo, mediaLoadData: MediaLoadData, error: IOException, wasCanceled: Boolean) {
            // Said once in a while, and only when it's heard: there's nothing more to play from.
            if (wasCanceled || Patience.answer(error) != null || exo.playbackState != Player.STATE_BUFFERING || !exo.playWhenReady) return
            val now = SystemClock.elapsedRealtime()
            if (noNetworkSaidAt != 0L && now - noNetworkSaidAt < SAY_AGAIN_MS) return
            noNetworkSaidAt = now
            events.notice(context.getString(if (online()) R.string.darb_lib_trying_again else R.string.darb_lib_waiting_network))
        }
    }

    companion object {
        /** A voice: the player stops for a navigation prompt rather than speak under it. */
        private val VOICE = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build()
        /** What a general station plays goes on under a prompt, quieter. */
        private val MUSIC = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()

        val SPEEDS = listOf(1f, 1.2f, 1.5f)
        private const val BACK_MS = 15_000L
        private const val FORWARD_MS = 30_000L

        private const val BUFFER_MS = 2 * 60_000
        private const val LONGEST_BUFFER_MS = 10 * 60_000
        private const val START_MS = 1_500
        private const val AGAIN_MS = 4_000
        private const val BACK_BUFFER_MS = 45_000
        private const val BUFFER_BYTES = 24 * 1024 * 1024

        private const val MOVED_BACK_MS = 250L
        private const val TICK_MS = 12_000L
        private const val MIND_MS = 2_000L
        private const val HEARD_MS = 3_000L
        private const val START_OVER_MS = 1_000L
        private const val REFUSED_MS = 1_500L
        private const val SETTLED_MS = 60_000L
        private const val LIVE_AGAIN_MS = 20_000L
        private const val SAY_AGAIN_MS = 5 * 60_000L
        private const val MOST_SKIPPED = 3
        private const val MOST_RESTARTS = 5

        private fun renderers(context: Context) = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context).setAudioOutputProvider(CarOrPhoneOutput(AudioTrackAudioOutputProvider.Builder(context).build())).build()
        }

        private fun sources(context: Context): MediaSource.Factory {
            val http = DefaultHttpDataSource.Factory().setUserAgent(Web.NAME).setAllowCrossProtocolRedirects(true)
            val web = DefaultDataSource.Factory(context, http)
            val kept = CacheDataSource.Factory().setCache(AudioCache.of(context)).setUpstreamDataSourceFactory(web).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            val recordings = DefaultMediaSourceFactory(kept).setLoadErrorHandlingPolicy(Patience)
            val broadcasts = DefaultMediaSourceFactory(web).setLoadErrorHandlingPolicy(Patience)
            return object : MediaSource.Factory by recordings {
                override fun createMediaSource(mediaItem: MediaItem): MediaSource =
                    (if (Section.ofMediaId(mediaItem.mediaId) == Section.RADIO) broadcasts else recordings).createMediaSource(mediaItem)
            }
        }
    }
}
