package com.adab.arabic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adab.arabic.R

object MsFonts {
    val naskh = FontFamily(
        Font(R.font.naskh_regular, FontWeight.Normal),
        Font(R.font.naskh_semibold, FontWeight.SemiBold),
        Font(R.font.naskh_bold, FontWeight.Bold)
    )
    val ruqaa = FontFamily(
        Font(R.font.aref_ruqaa_regular, FontWeight.Normal),
        Font(R.font.aref_ruqaa_bold, FontWeight.Bold)
    )
    val amiri = FontFamily(Font(R.font.amiri_regular, FontWeight.Normal))
}

/** كل نصوص Material بخط النسخ. */
fun naskhTypography(): Typography {
    val t = Typography()
    fun TextStyle.n() = copy(fontFamily = MsFonts.naskh)
    return Typography(
        displayLarge = t.displayLarge.n(), displayMedium = t.displayMedium.n(), displaySmall = t.displaySmall.n(),
        headlineLarge = t.headlineLarge.n(), headlineMedium = t.headlineMedium.n(), headlineSmall = t.headlineSmall.n(),
        titleLarge = t.titleLarge.n(), titleMedium = t.titleMedium.n(), titleSmall = t.titleSmall.n(),
        bodyLarge = t.bodyLarge.n(), bodyMedium = t.bodyMedium.n(), bodySmall = t.bodySmall.n(),
        labelLarge = t.labelLarge.n(), labelMedium = t.labelMedium.n(), labelSmall = t.labelSmall.n()
    )
}

private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

/** الأرقام بالهندية: 12 → ١٢ */
fun String.arabicDigits(): String = buildString(length) {
    for (c in this@arabicDigits) append(if (c in '0'..'9') ARABIC_DIGITS[c - '0'] else c)
}

/** سرعة التشغيل: 1.25 → ×١٫٢٥ */
fun speedAr(speed: Float): String {
    val raw = if (speed % 1f == 0f) speed.toInt().toString() else "%.2f".format(java.util.Locale.US, speed).trimEnd('0')
    return "×" + raw.replace('.', '٫').arabicDigits()
}

fun Int.ar(): String = toString().arabicDigits()

/** عدد مع معدوده على قواعد العربية: ١ سلسلة، سلسلتان، ٣ سلاسل، ١١ سلسلة. */
fun countAr(n: Int, one: String, two: String, few: String, many: String = one): String = when {
    n == 1 -> one
    n == 2 -> two
    n % 100 in 3..10 -> "${n.ar()} $few"
    else -> "${n.ar()} $many"
}

fun minutesAr(sec: Int): String {
    val m = ((sec + 30) / 60).coerceAtLeast(1)
    return "${m.ar()} د"
}

fun clockAr(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    val raw = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    return raw.arabicDigits()
}

fun hoursAr(totalSec: Long): String {
    if (totalSec < 3600) return countAr(((totalSec + 30) / 60).toInt().coerceAtLeast(1), "دقيقة", "دقيقتان", "دقائق", "دقيقة")
    val h = Math.round(totalSec / 3600.0).toInt()
    return countAr(h, "ساعة", "ساعتان", "ساعات", "ساعة")
}

/** فاصل الزخرفة: خطّان بينهما معيّن بالحُمرة. */
@Composable
fun Ornament(modifier: Modifier = Modifier, lineWidth: Dp = 70.dp) {
    val ms = LocalMs.current
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Box(Modifier.width(lineWidth).height(1.dp).background(ms.rubric.copy(alpha = 0.55f)))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(7.dp).rotate(45f).background(ms.rubric))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.width(lineWidth).height(1.dp).background(ms.rubric.copy(alpha = 0.55f)))
    }
}

/** شريط القراءة الحريري: مستطيل بذيل مشقوق. */
val RibbonShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(size.width / 2f, size.height * 0.74f)
    lineTo(0f, size.height)
    close()
}

@Composable
fun Ribbon(modifier: Modifier = Modifier, width: Dp = 12.dp, height: Dp = 30.dp) {
    Box(modifier.size(width, height).background(LocalMs.current.rubric, RibbonShape))
}

/** إطار مزدوج بالحُمرة كإطارات صفحات المخطوطات. */
fun Modifier.manuscriptFrame(color: Color): Modifier =
    this.border(1.dp, color.copy(alpha = 0.45f)).padding(4.dp).border(1.dp, color.copy(alpha = 0.8f))

@Composable
private fun LeaderDots(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val y = size.height / 2f
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.01f, 4.5.dp.toPx()))
        )
    }
}

/**
 * سطر فهرس: العنوان، ثم نقاط ممتدة، ثم القيمة في الطرف الآخر، على خط القاعدة نفسه.
 * يتبع اتجاه التخطيط تلقائيًا (العنوان يمينًا في العربية).
 */
@Composable
fun LeaderRow(
    modifier: Modifier = Modifier,
    leaderColor: Color = LocalMs.current.leader,
    title: @Composable () -> Unit,
    trailing: @Composable () -> Unit
) {
    Layout(
        modifier = modifier,
        content = {
            Box { title() }
            LeaderDots(leaderColor)
            Box { trailing() }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = 8.dp.roundToPx()
        val minLeader = 20.dp.roundToPx()
        val tr = measurables[2].measure(Constraints(maxWidth = width / 2))
        val titleMax = (width - tr.width - minLeader - gap * 2).coerceAtLeast(0)
        val ti = measurables[0].measure(Constraints(maxWidth = titleMax))
        val leaderW = (width - ti.width - tr.width - gap * 2).coerceAtLeast(0)
        val leaderH = 4.dp.roundToPx()
        val dots = measurables[1].measure(Constraints.fixed(leaderW, leaderH))

        val tiBase = ti[LastBaseline].takeIf { it != androidx.compose.ui.layout.AlignmentLine.Unspecified } ?: ti.height
        val trBase = tr[LastBaseline].takeIf { it != androidx.compose.ui.layout.AlignmentLine.Unspecified } ?: tr.height
        val baseline = maxOf(tiBase, trBase)
        val tiY = baseline - tiBase
        val trY = baseline - trBase
        val height = maxOf(tiY + ti.height, trY + tr.height)
        layout(width, height) {
            ti.placeRelative(0, tiY)
            dots.placeRelative(ti.width + gap, baseline - leaderH / 2 - 3.dp.roundToPx())
            tr.placeRelative(width - tr.width, trY)
        }
    }
}

/** شريط منقّط لا يعتمد على عرض النص (لأسطر القوائم البسيطة). */
@Composable
fun RuleLine(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(LocalMs.current.rule))
}
