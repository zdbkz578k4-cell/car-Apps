package com.adab.arabic.reader

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.adab.arabic.data.CatalogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val MAX_RENDER_WIDTH_PX = 1600

class PdfReaderActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bookId = intent.getStringExtra("id") ?: ""
        val title = intent.getStringExtra("title") ?: "عارض الكتب"
        val url = intent.getStringExtra("url") ?: ""

        setContent {
            var retryTrigger by remember { mutableIntStateOf(0) }
            var loading by remember { mutableStateOf(true) }
            var downloadProgress by remember { mutableFloatStateOf(-1f) }
            var errorMsg by remember { mutableStateOf<String?>(null) }
            var pageCount by remember { mutableIntStateOf(0) }
            var currentPage by remember {
                mutableIntStateOf(CatalogRepository.getPosition(this, "book_$bookId").toInt().coerceAtLeast(0))
            }
            var sliderPage by remember { mutableFloatStateOf(currentPage.toFloat()) }
            var bitmap by remember { mutableStateOf<Bitmap?>(null) }
            var themeMode by remember { mutableIntStateOf(0) }
            var scale by remember { mutableFloatStateOf(1f) }
            var offsetX by remember { mutableFloatStateOf(0f) }
            var offsetY by remember { mutableFloatStateOf(0f) }

            val pdfFile = remember { CatalogRepository.offlineBookFile(this, bookId) }
            val renderMutex = remember { Mutex() }
            var pfdHolder by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
            var rendererHolder by remember { mutableStateOf<PdfRenderer?>(null) }

            fun closeRendererSafely(deleteFile: Boolean = false) {
                val r = rendererHolder
                val p = pfdHolder
                rendererHolder = null
                pfdHolder = null
                CoroutineScope(Dispatchers.IO).launch {
                    renderMutex.withLock {
                        runCatching { r?.close() }
                        runCatching { p?.close() }
                        if (deleteFile) {
                            CatalogRepository.deleteOfflineBook(this@PdfReaderActivity, bookId)
                        }
                    }
                }
            }

            DisposableEffect(Unit) {
                onDispose { closeRendererSafely(deleteFile = false) }
            }

            LaunchedEffect(bookId, retryTrigger) {
                loading = true
                errorMsg = null
                downloadProgress = -1f
                try {
                    if (!pdfFile.exists() || pdfFile.length() == 0L) {
                        CatalogRepository.downloadFileAtomically(
                            urlStr = url,
                            targetFile = pdfFile,
                            expectedKind = CatalogRepository.DownloadKind.PDF
                        ) { dl, total ->
                            if (total > 0L) downloadProgress = (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                    withContext(Dispatchers.IO) {
                        renderMutex.withLock {
                            runCatching { rendererHolder?.close() }
                            runCatching { pfdHolder?.close() }
                            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                            val renderer = PdfRenderer(pfd)
                            pfdHolder = pfd
                            rendererHolder = renderer
                            pageCount = renderer.pageCount
                        }
                    }
                    loading = false
                } catch (e: Exception) {
                    if (pdfFile.exists() && rendererHolder == null) {
                        runCatching { pdfFile.delete() }
                    }
                    errorMsg = "تعذّر فتح الكتاب: ${e.localizedMessage ?: "خطأ غير متوقع"}"
                    loading = false
                }
            }

            LaunchedEffect(loading, currentPage, rendererHolder) {
                val renderer = rendererHolder ?: return@LaunchedEffect
                if (!loading && errorMsg == null && pageCount > 0) {
                    scale = 1f
                    offsetX = 0f
                    offsetY = 0f
                    val safePage = currentPage.coerceIn(0, pageCount - 1)
                    if (safePage != currentPage) currentPage = safePage
                    sliderPage = safePage.toFloat()

                    val rendered = withContext(Dispatchers.IO) {
                        renderMutex.withLock {
                            if (rendererHolder !== renderer) return@withLock null
                            CatalogRepository.savePosition(this@PdfReaderActivity, "book_$bookId", safePage.toLong())
                            renderer.openPage(safePage).use { page ->
                                val rawW = page.width.coerceAtLeast(1)
                                val rawH = page.height.coerceAtLeast(1)
                                val targetW = minOf(rawW * 2, MAX_RENDER_WIDTH_PX)
                                val targetH = ((targetW.toLong() * rawH) / rawW).toInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        }
                    }
                    if (rendered != null) bitmap = rendered
                }
            }

            val bgColor = when (themeMode) { 0 -> Color.Black; 1 -> Color(0xFFF4ECD8); else -> Color.White }
            val colorFilter = when (themeMode) {
                0 -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )))
                1 -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                    0.95f, 0f, 0f, 0f, 0f,
                    0f, 0.90f, 0f, 0f, 0f,
                    0f, 0f, 0.78f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )))
                else -> null
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(modifier = Modifier.fillMaxSize().background(bgColor)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().background(Color(0xFF101010)).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { finish() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color(0xFFD4AF37))
                        }
                        Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (pdfFile.exists() && !loading) {
                            IconButton(onClick = {
                                closeRendererSafely(deleteFile = true)
                                finish()
                            }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف النسخة المحمّلة", tint = Color(0xFFFF8A80))
                            }
                        }
                        TextButton(onClick = { themeMode = (themeMode + 1) % 3 }) {
                            Text(when (themeMode) { 0 -> "ليلي"; 1 -> "سيبيا"; else -> "نهاري" }, color = Color(0xFFD4AF37))
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 3.5f)
                                scale = newScale
                                if (newScale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (downloadProgress >= 0f) {
                                    CircularProgressIndicator(progress = { downloadProgress }, color = Color(0xFFD4AF37))
                                    Spacer(Modifier.height(10.dp))
                                    Text("جاري تحميل الكتاب... ${(downloadProgress * 100).toInt()}%", color = Color(0xFFD4AF37))
                                } else {
                                    CircularProgressIndicator(color = Color(0xFFD4AF37))
                                    Spacer(Modifier.height(10.dp))
                                    Text("جاري تجهيز الكتاب...", color = Color(0xFFD4AF37))
                                }
                            }
                            errorMsg != null -> Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(errorMsg!!, color = Color(0xFFFF6B6B))
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { retryTrigger++ },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37))
                                ) {
                                    Text("إعادة المحاولة", color = Color.Black)
                                }
                            }
                            bitmap != null -> Image(
                                bitmap = bitmap!!.asImageBitmap(),
                                contentDescription = "صفحة ${currentPage + 1}",
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize().graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                )
                            )
                        }
                    }

                    if (pageCount > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(Color(0xFF101010)).padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (currentPage > 0) currentPage-- },
                                enabled = currentPage > 0
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "السابقة", tint = Color(0xFFD4AF37))
                            }
                            Text("${sliderPage.toInt() + 1} / $pageCount", color = Color(0xFFD4AF37))
                            Spacer(Modifier.width(8.dp))
                            Slider(
                                value = sliderPage,
                                onValueChange = { sliderPage = it },
                                onValueChangeFinished = { currentPage = sliderPage.toInt().coerceIn(0, pageCount - 1) },
                                valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = Color(0xFFD4AF37), activeTrackColor = Color(0xFFD4AF37))
                            )
                            IconButton(
                                onClick = { if (currentPage < pageCount - 1) currentPage++ },
                                enabled = currentPage < pageCount - 1
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "التالية", tint = Color(0xFFD4AF37))
                            }
                        }
                    }
                }
            }
        }
    }
}
