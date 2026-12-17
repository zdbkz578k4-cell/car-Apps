package com.adab.arabic.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adab.arabic.update.UpdateState

/** نافذة التحديث الهوائي: إصدار جديد، تقدّم التنزيل، أو خطأ. */
@Composable
fun UpdateDialog(state: UpdateState, onUpdate: () -> Unit, onLater: () -> Unit) {
    if (state is UpdateState.Idle) return
    val info = when (state) {
        is UpdateState.Available -> state.info
        is UpdateState.Downloading -> state.info
        is UpdateState.Installing -> state.info
        is UpdateState.Failed -> state.info
        else -> null
    }
    val busy = state is UpdateState.Downloading || state is UpdateState.Installing
    AlertDialog(
        onDismissRequest = { if (!busy) onLater() },
        containerColor = CardSurface,
        title = {
            Text(if (info != null) "تحديث جديد: أدب ${info.versionName}" else "التحديثات", color = TextMain, fontSize = 19.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (info != null && info.notes.isNotBlank()) Text(info.notes, color = InfoText, fontSize = 14.sp)
                when (state) {
                    is UpdateState.Downloading -> {
                        Text("جارٍ التنزيل ${(state.progress * 100).toInt()}٪", color = InfoText, fontSize = 13.sp)
                        LinearProgressIndicator(
                            progress = { state.progress }, color = AntiqueGold, trackColor = TrackColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    is UpdateState.Installing -> Text("جارٍ التثبيت… وافق على نافذة النظام إن ظهرت", color = InfoText, fontSize = 13.sp)
                    is UpdateState.Failed -> Text(state.message, color = DangerText, fontSize = 13.sp)
                    else -> Text("التحديث موقّع بمفتاح «أدب» نفسه، وتبقى محفوظاتك كما هي.", color = MutedText, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            if (!busy && info != null) Button(
                onClick = onUpdate,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = androidx.compose.ui.graphics.Color.White)
            ) { Text(if (state is UpdateState.Failed) "إعادة المحاولة" else "تحديث الآن") }
        },
        dismissButton = {
            if (!busy) TextButton(onClick = onLater) { Text(if (info != null) "لاحقًا" else "إغلاق", color = AntiqueGold) }
        }
    )
}
