package com.adab.arabic.reader

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import com.adab.arabic.ui.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.adab.arabic.data.CatalogRepository
import com.adab.arabic.data.OfflineStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File


/** يبقي ملف PDF مفتوحًا طوال القراءة بدل فتحه مع كل صفحة. */
private class PdfDocument(file: File) : AutoCloseable {
    private val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = try {
        PdfRenderer(pfd)
    } catch (e: Exception) {
        pfd.close(); throw e
    }
    private val lock = Mutex()
    val pageCount: Int get() = renderer.pageCount

    suspend fun render(index: Int, maxWidth: Int): Bitmap = lock.withLock {
        renderer.openPage(index).use { page ->
            // حد أعلى للعرض حتى لا تنفد الذاكرة مع الصفحات الكبيرة
            val scale = (maxWidth.toFloat() / page.width).coerceIn(0.5f, 2f)
            val w = (page.width * scale).toInt().coerceAtLeast(1)
            val h = (page.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }

    override fun close() {
        // يُغلق بعد انتهاء أي رسم جارٍ، لا في منتصفه
        CoroutineScope(Dispatchers.IO).launch {
            lock.withLock {
                runCatching { renderer.close() }
                runCatching { pfd.close() }
            }
        }
    }
}

class PdfReaderActivity : ComponentActivity() {
    private var document: PdfDocument? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bookId = intent.getStringExtra("id") ?: ""
        val title = intent.getStringExtra("title") ?: "عارض الكتب"
        val url = intent.getStringExtra("url") ?: ""
        val maxWidth = resources.displayMetrics.widthPixels.coerceIn(720, 1600)

        enableEdgeToEdge()
        setContent { AdabTheme {
            var loading by remember { mutableStateOf(true) }
            var progress by remember { mutableFloatStateOf(0f) }
            var errorMsg by remember { mutableStateOf<String?>(null) }
            var retryKey by remember { mutableIntStateOf(0) }
            var pageCount by remember { mutableIntStateOf(0) }
            var currentPage by remember {
                mutableIntStateOf(CatalogRepository.getPosition(this, "book_$bookId").toInt())
            }
            var sliderPage by remember { mutableFloatStateOf(currentPage.toFloat()) }
            var bitmap by remember { mutableStateOf<Bitmap?>(null) }
            val systemDark = isSystemInDarkTheme()
            var themeMode by remember { mutableIntStateOf(if (systemDark) 0 else 2) }
            var scale by remember { mutableFloatStateOf(1f) }
            var pan by remember { mutableStateOf(Offset.Zero) }
            // الكتاب يُحفظ في قسمه (الكتب أو التاريخ - كتب) ثم سلسلته
            val pdfFile = remember {
                OfflineStore.fileFor(this, bookId) ?: java.io.File(filesDir, "book_$bookId.pdf")
            }

            LaunchedEffect(bookId, retryKey) {
                loading = true
                errorMsg = null
                try {
                    val doc = withContext(Dispatchers.IO) {
                        OfflineStore.init(applicationContext)
                        if (!OfflineStore.isDownloaded(applicationContext, bookId)) {
                            // إن كان قيد الحفظ في الخلفية يُلغى ويُحمَّل هنا مباشرة للقراءة
                            OfflineStore.delete(applicationContext, bookId)
                            pdfFile.parentFile?.mkdirs()
                            CatalogRepository.download(url, pdfFile) { p -> progress = p }
                            OfflineStore.markDownloaded(bookId)
                        }
                        try {
                            PdfDocument(pdfFile)
                        } catch (e: Exception) {
                            // ملف تالف من نسخة سابقة: يُحذف ليُعاد تحميله
                            OfflineStore.delete(applicationContext, bookId)
                            throw e
                        }
                    }
                    document?.close()
                    document = doc
                    pageCount = doc.pageCount
                    currentPage = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                    sliderPage = currentPage.toFloat()
                } catch (e: Exception) {
                    errorMsg = "تعذّر فتح الكتاب. تحقق من الاتصال ثم أعد المحاولة.\n(${e.localizedMessage ?: e.javaClass.simpleName})"
                } finally {
                    loading = false
                }
            }

            LaunchedEffect(pageCount, currentPage) {
                val doc = document ?: return@LaunchedEffect
                if (pageCount == 0) return@LaunchedEffect
                try {
                    val bmp = withContext(Dispatchers.Default) { doc.render(currentPage, maxWidth) }
                    bitmap = bmp
                    scale = 1f
                    pan = Offset.Zero
                    CatalogRepository.savePosition(this@PdfReaderActivity, "book_$bookId", currentPage.toLong())
                } catch (e: Exception) {
                    errorMsg = "تعذّر عرض الصفحة ${currentPage + 1}"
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

            fun goTo(p: Int) {
                val target = p.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                currentPage = target
                sliderPage = target.toFloat()
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(modifier = Modifier.fillMaxSize().background(bgColor).systemBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().background(NavSurface).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { finish() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = AntiqueGold)
                        }
                        Text(title, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        TextButton(onClick = { themeMode = (themeMode + 1) % 3 }) {
                            Text(when (themeMode) { 0 -> "ليلي"; 1 -> "سيبيا"; else -> "نهاري" }, color = AntiqueGold)
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                            detectTransformGestures { _, panChange, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 4f)
                                pan = if (scale > 1f) pan + panChange else Offset.Zero
                            }
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = AntiqueGold)
                                if (progress > 0f) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("جارٍ تحميل الكتاب ${(progress * 100).toInt()}٪", color = AntiqueGold)
                                }
                            }
                            errorMsg != null -> Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(errorMsg!!, color = DangerText, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = { progress = 0f; retryKey++ },
                                    colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = MaterialTheme.colorScheme.onPrimary)
                                ) { Text("إعادة المحاولة") }
                            }
                            bitmap != null -> Image(
                                bitmap = bitmap!!.asImageBitmap(),
                                contentDescription = "صفحة ${currentPage + 1}",
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize().graphicsLayer(
                                    scaleX = scale, scaleY = scale,
                                    translationX = pan.x, translationY = pan.y
                                )
                            )
                        }
                    }

                    if (pageCount > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(NavSurface).padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // الكتاب العربي: الصفحة التالية إلى اليسار
                            IconButton(onClick = { goTo(currentPage - 1) }, enabled = currentPage > 0) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "الصفحة السابقة", tint = AntiqueGold)
                            }
                            Text("${sliderPage.toInt() + 1} / $pageCount", color = AntiqueGold)
                            Spacer(Modifier.width(8.dp))
                            Slider(
                                value = sliderPage,
                                onValueChange = { sliderPage = it },
                                // تُرسم الصفحة عند رفع الإصبع فقط، لا مع كل حركة
                                onValueChangeFinished = { goTo(sliderPage.toInt()) },
                                valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = AntiqueGold, activeTrackColor = AntiqueGold)
                            )
                            IconButton(onClick = { goTo(currentPage + 1) }, enabled = currentPage < pageCount - 1) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "الصفحة التالية", tint = AntiqueGold)
                            }
                        }
                    }
                }
            }
        } }
    }

    override fun onDestroy() {
        document?.close()
        document = null
        super.onDestroy()
    }
}
