package com.adab.arabic.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** وحدة العدّ بالعربية: المفرد، المثنى، الجمع (3–10)، والتمييز المفرد (11 فأكثر). */
enum class Units(val one: String, val two: String, val few: String, val many: String) {
    EPISODE("حلقة واحدة", "حلقتان", "حلقات", "حلقة"),
    VOLUME("مجلد واحد", "مجلدان", "مجلدات", "مجلدًا"),
    VIDEO("حلقة مرئية واحدة", "حلقتان مرئيتان", "حلقات مرئية", "حلقة مرئية");

    fun count(n: Int): String = when {
        n == 1 -> one
        n == 2 -> two
        n % 100 in 3..10 -> "$n $few"
        else -> "$n $many"
    }
}

/**
 * شريط أعلى السلسلة المختارة: «تحميل الكل» أو «تحميل الباقي»، ومتابعة التقدم،
 * وإيقاف التحميل أو حذف المحفوظ. الحفظ قرار المستخدم، لا يرتبط بالاستماع.
 */
@Composable
fun BulkDownloadBar(
    items: List<Pair<String, Long>>,
    downloaded: Set<String>,
    progress: Map<String, Float>,
    units: Units,
    actions: HomeActions
) {
    if (items.isEmpty()) return
    val ids = items.map { it.first }
    val saved = ids.count { it in downloaded }
    val running = ids.count { it in progress }
    val remaining = items.filter { it.first !in downloaded && it.first !in progress }
    val remainingBytes = remaining.sumOf { it.second }
    var confirm by remember { mutableStateOf<String?>(null) }

    Surface(
        color = CardSurface, shape = RoundedCornerShape(14.dp),
        border = if (LocalAdabColors.current.isDark) null else androidx.compose.foundation.BorderStroke(1.dp, LocalAdabColors.current.border),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when { saved == ids.size -> Icons.Default.DownloadDone; running > 0 -> Icons.Default.Downloading; else -> Icons.Default.Download },
                    null, tint = AntiqueGold, modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            saved == ids.size -> "السلسلة كلها محفوظة على الجهاز"
                            running > 0 -> "جارٍ الحفظ… ${saved} من ${ids.size}"
                            saved > 0 -> "محفوظ ${saved} من ${ids.size}"
                            else -> "احفظ السلسلة للاستماع دون إنترنت"
                        },
                        color = TextMain, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (remaining.isEmpty()) units.count(ids.size)
                        else "المتبقي: ${units.count(remaining.size)}" + (if (remainingBytes > 0) " • ${formatBytes(remainingBytes)}" else ""),
                        color = InfoText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                when {
                    running > 0 -> OutlinedButton(onClick = { actions.onRemoveAll(ids.filter { it in progress }) }) {
                        Text("إيقاف", color = DangerText, fontSize = 13.sp)
                    }
                    remaining.isNotEmpty() -> Button(
                        onClick = { confirm = "download" },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) { Text(if (saved > 0) "تحميل الباقي" else "تحميل الكل", fontSize = 13.sp) }
                    else -> TextButton(onClick = { confirm = "delete" }) { Text("حذف الكل", color = DangerText, fontSize = 13.sp) }
                }
            }
            if (saved in 1 until ids.size || running > 0) {
                Spacer(Modifier.height(8.dp))
                val done = (saved + ids.filter { it in progress }.sumOf { (progress[it] ?: 0f).coerceAtLeast(0f).toDouble() }.toFloat()) / ids.size
                LinearProgressIndicator(progress = { done }, color = AntiqueGold, trackColor = TrackColor, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    when (confirm) {
        "download" -> AlertDialog(
            onDismissRequest = { confirm = null }, containerColor = CardSurface,
            title = { Text("تحميل ${units.count(remaining.size)}؟", color = TextMain) },
            text = {
                Text(
                    (if (remainingBytes > 0) "الحجم التقريبي ${formatBytes(remainingBytes)}. " else "") +
                        "يجري التحميل في الخلفية، ويمكنك إيقافه في أي وقت.",
                    color = InfoText
                )
            },
            confirmButton = {
                Button(onClick = { actions.onDownloadAll(remaining.map { it.first }); confirm = null },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = Color.White)) { Text("تحميل") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("إلغاء", color = AntiqueGold) } }
        )
        "delete" -> AlertDialog(
            onDismissRequest = { confirm = null }, containerColor = CardSurface,
            title = { Text("حذف ${units.count(saved)} من الجهاز؟", color = TextMain) },
            text = { Text("تبقى متاحة للاستماع عبر الإنترنت، ويمكنك تحميلها مرة أخرى.", color = InfoText) },
            confirmButton = { TextButton(onClick = { actions.onRemoveAll(ids.filter { it in downloaded }); confirm = null }) { Text("حذف", color = DangerText) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("إلغاء", color = AntiqueGold) } }
        )
    }
}
