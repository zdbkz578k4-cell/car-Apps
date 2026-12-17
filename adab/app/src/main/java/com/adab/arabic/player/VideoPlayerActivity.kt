package com.adab.arabic.player

import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.adab.arabic.ui.AdabTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.adab.arabic.data.CatalogRepository
import com.adab.arabic.data.DownloadSettings
import com.adab.arabic.data.OfflineStore
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class VideoPlayerActivity : ComponentActivity() {
    private var exoPlayer: ExoPlayer? = null
    private var itemId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        itemId = intent.getStringExtra("id") ?: ""
        val title = intent.getStringExtra("title") ?: "مشغّل المرئيات"
        val url = intent.getStringExtra("url") ?: ""

        // يأخذ تركيز الصوت فيوقف حلقة الصوتيات الجارية بدل أن يعمل الاثنان معًا
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build().also { p ->
            // المحفوظ يُشغَّل من الجهاز، وغيره يُبث ويُحفظ تلقائيًا عند توفر Wi-Fi
            val local = OfflineStore.localUri(this, itemId)
            p.setMediaItem(MediaItem.fromUri(local ?: Uri.parse(url)))
            if (local == null && DownloadSettings.autoDownload.value) {
                lifecycleScope.launch(Dispatchers.IO) {
                    OfflineStore.init(applicationContext)
                    DownloadSettings.load(applicationContext)
                    if (DownloadSettings.autoDownload.value) OfflineStore.enqueue(applicationContext, itemId)
                }
            }
            val savedPos = CatalogRepository.getPosition(this, "vid_$itemId")
            if (savedPos > 0L) p.seekTo(savedPos)
            p.prepare()
            p.playWhenReady = true
            exoPlayer = p
        }

        setContent { AdabTheme(dark = true) {
            var speed by remember { mutableFloatStateOf(1.0f) }
            var errorMsg by remember { mutableStateOf<String?>(null) }
            DisposableEffect(player) {
                val listener = object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        errorMsg = "تعذّر تشغيل الحلقة. تحقق من الاتصال ثم أعد المحاولة."
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isPlaying) errorMsg = null
                    }
                }
                player.addListener(listener)
                onDispose { player.removeListener(listener) }
            }
            val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(modifier = Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { finish() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color(0xFFD4AF37))
                        }
                        Text(
                            text = title,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            val nextIdx = (speeds.indexOf(speed) + 1) % speeds.size
                            speed = speeds[nextIdx]
                            player.playbackParameters = PlaybackParameters(speed)
                        }) {
                            Text("${speed}x", color = Color(0xFFD4AF37))
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    this.player = player
                                    useController = true
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        errorMsg?.let { msg ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.background(Color(0xCC000000)).padding(24.dp)
                            ) {
                                Text(msg, color = Color.White)
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { errorMsg = null; player.prepare(); player.play() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
                                ) { Text("إعادة المحاولة") }
                            }
                        }
                    }
                }
            }
        } }
    }

    override fun onPause() {
        super.onPause()
        exoPlayer?.let {
            CatalogRepository.savePosition(this, "vid_$itemId", it.currentPosition)
            it.pause()
        }
    }

    override fun onDestroy() {
        exoPlayer?.release()
        exoPlayer = null
        super.onDestroy()
    }
}
