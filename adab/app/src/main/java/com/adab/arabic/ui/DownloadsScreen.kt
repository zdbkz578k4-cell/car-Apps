package com.adab.arabic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adab.arabic.data.MediaKind
import com.adab.arabic.data.OfflineStore

data class DownloadRow(
    val id: String,
    val title: String,
    val seriesTitle: String,
    val section: String,
    val kind: MediaKind,
    val sizeBytes: Long,
    val progress: Float? = null
)

class DownloadSettingsUi(
    val autoDownload: Boolean,
    val prefetchNext: Boolean,
    val wifiOnly: Boolean,
    val usedBytes: Long,
    val freeBytes: Long
)

@Composable
fun DownloadsScreen(
    saved: List<DownloadRow>,
    inProgress: List<DownloadRow>,
    settings: DownloadSettingsUi,
    onAutoDownload: (Boolean) -> Unit,
    onPrefetch: (Boolean) -> Unit,
    onWifiOnly: (Boolean) -> Unit,
    onOpen: (DownloadRow) -> Unit,
    onDelete: (DownloadRow) -> Unit,
    onDeleteAll: () -> Unit
) {
    var filter by rememberSaveable { mutableStateOf("all") }
    var confirmAll by remember { mutableStateOf(false) }
    val sections = OfflineStore.SECTIONS.filter { s -> saved.any { it.section == s } }
    val chips = listOf("all" to "الكل (${saved.size})") + sections.map { s -> s to "$s (${saved.count { it.section == s }})" }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Surface(color = CardSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    SettingRow(Icons.Default.Download, "احفظ تلقائيًا ما أستمع إليه أو أشاهده أو أقرؤه", settings.autoDownload, onAutoDownload)
                    SettingRow(Icons.Default.QueueMusic, "تجهيز الحلقتين التاليتين مسبقًا", settings.prefetchNext, onPrefetch)
                    SettingRow(Icons.Default.Wifi, "عبر Wi-Fi فقط (المرئيات دائمًا)", settings.wifiOnly, onWifiOnly)
                    Spacer(Modifier.height(10.dp))
                    val total = (settings.usedBytes + settings.freeBytes).coerceAtLeast(1L)
                    LinearProgressIndicator(
                        progress = { (settings.usedBytes.toFloat() / total).coerceIn(0.01f, 1f) },
                        color = AntiqueGold, trackColor = TrackColor,
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("المحفوظ ${formatBytes(settings.usedBytes)} • المتاح ${formatBytes(settings.freeBytes)}", color = InfoText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        if (saved.isNotEmpty()) TextButton(onClick = { confirmAll = true }) { Text("حذف الكل", color = DangerText, fontSize = 12.sp) }
                    }
                }
            }
        }

        if (inProgress.isNotEmpty()) {
            item { SectionHeader("جارٍ الحفظ", "${inProgress.size}") }
            items(inProgress, key = { "p_" + it.id }) { row ->
                MediaCard(
                    title = row.title,
                    subtitle = "${row.section} • " + when {
                        (row.progress ?: -1f) < 0f -> "بانتظار الشبكة"
                        else -> "${((row.progress ?: 0f) * 100).toInt()}٪"
                    },
                    icon = kindIcon(row.kind),
                    trailing = { DownloadButton(false, row.progress) { onDelete(row) } }
                ) {}
            }
        }

        if (saved.isEmpty() && inProgress.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.DownloadForOffline, null, tint = AntiqueGold, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("لا مواد محفوظة بعد", color = TextMain, fontSize = 16.sp)
                    Text("كل ما تسمعه أو تشاهده أو تقرؤه يُحفظ هنا تلقائيًا", color = InfoText, fontSize = 13.sp)
                }
            }
        } else if (saved.isNotEmpty()) {
            item { SeriesFilterRow(chips, filter) { filter = it } }
            val shown = saved.filter { filter == "all" || it.section == filter }
            OfflineStore.SECTIONS.forEach { section ->
                val inSection = shown.filter { it.section == section }
                if (inSection.isEmpty()) return@forEach
                item(key = "h_$section") { SectionHeader(section, formatBytes(inSection.sumOf { it.sizeBytes })) }
                inSection.groupBy { it.seriesTitle }.forEach { (series, rows) ->
                    item(key = "s_$section$series") {
                        Text("$series • ${rows.size}", color = InfoText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
                    }
                    items(rows, key = { it.id }) { row ->
                        MediaCard(
                            title = row.title,
                            subtitle = formatBytes(row.sizeBytes),
                            icon = kindIcon(row.kind),
                            trailing = {
                                IconButton(onClick = { onDelete(row) }) {
                                    Icon(Icons.Default.DeleteOutline, "حذف", tint = MutedText)
                                }
                            }
                        ) { onOpen(row) }
                    }
                }
            }
        }
    }

    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("حذف كل المحفوظات؟") },
            text = { Text("ستُحذف ${saved.size} مادة (${formatBytes(settings.usedBytes)}) من الجهاز، ويمكن تحميلها مرة أخرى.") },
            confirmButton = { TextButton(onClick = { confirmAll = false; onDeleteAll() }) { Text("حذف", color = DangerText) } },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("إلغاء") } },
            containerColor = CardSurface
        )
    }
}

private fun kindIcon(k: MediaKind) = when (k) {
    MediaKind.AUDIO -> Icons.Default.Headphones
    MediaKind.BOOK -> Icons.Default.MenuBook
    MediaKind.VIDEO -> Icons.Default.PlayArrow
}

@Composable
private fun SectionHeader(title: String, trailing: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).background(RoyalBlue.copy(alpha = if (LocalAdabColors.current.isDark) 0.35f else 0.12f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Folder, null, tint = AntiqueGold, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, color = TextMain, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(trailing, color = InfoText, fontSize = 12.sp)
    }
}

@Composable
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Icon(icon, null, tint = AntiqueGold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = TextMain, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = RoyalBlue, checkedBorderColor = RoyalBlue,
                uncheckedThumbColor = MutedText, uncheckedTrackColor = TrackColor, uncheckedBorderColor = MutedText
            )
        )
    }
}
