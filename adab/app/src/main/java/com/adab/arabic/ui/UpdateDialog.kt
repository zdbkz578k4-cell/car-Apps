package com.adab.arabic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adab.arabic.update.UpdateState

/** نافذة التحديث الهوائي: إصدار جديد، تقدّم التنزيل، أو خطأ. */
@Composable
fun UpdateDialog(state: UpdateState, onUpdate: () -> Unit, onLater: () -> Unit) {
    if (state is UpdateState.Idle) return
    val theme = LocalAdabTheme.current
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
        containerColor = theme.cardSurface,
        title = {
            Text(
                if (info != null) "تحديث جديد: أدب ${info.versionName}" else "التحديثات",
                color = theme.textPrimary,
                fontSize = 19.sp
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())
            ) {
                if (info != null && info.notes.isNotBlank()) {
                    Text(info.notes, color = theme.textPrimary, fontSize = 14.sp, lineHeight = 22.sp)
                }
                when (state) {
                    is UpdateState.Downloading -> {
                        Text("جارٍ التنزيل ${(state.progress * 100).toInt()}٪", color = theme.textMuted, fontSize = 13.sp)
                        LinearProgressIndicator(
                            progress = { state.progress },
                            color = theme.primary,
                            trackColor = theme.border,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    is UpdateState.Installing -> Text("جارٍ التثبيت… وافق على نافذة النظام إن ظهرت", color = theme.textMuted, fontSize = 13.sp)
                    is UpdateState.Failed -> Text(state.message, color = Color(0xFFE57373), fontSize = 13.sp)
                    else -> Text("تبقى محفوظاتك وإعداداتك كما هي بعد التحديث.", color = theme.textMuted, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            if (!busy && info != null) Button(
                onClick = onUpdate,
                colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary)
            ) { Text(if (state is UpdateState.Failed) "إعادة المحاولة" else "تحديث الآن") }
        },
        dismissButton = {
            if (!busy) TextButton(onClick = onLater) { Text(if (info != null) "لاحقًا" else "إغلاق", color = theme.primary) }
        }
    )
}
