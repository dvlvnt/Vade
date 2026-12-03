package com.dvlvnt.vade.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalReduceMotion = compositionLocalOf { false }
val LocalHapticOn = compositionLocalOf { true }

@Composable
fun haptic(): (Boolean) -> Unit {
    val h = LocalHapticFeedback.current; val on = LocalHapticOn.current
    return { strong -> if (on) h.performHapticFeedback(if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove) }
}

/** Mavi zemin: üstten açılan ışıklı degrade */
fun Modifier.blueBg() = this.background(Brush.radialGradient(listOf(C.blueHi, C.blue, C.blueDeep), center = Offset(540f, 0f), radius = 2400f))

/** Yazıcı gövdesi */
@Composable
fun Printer(tag: String, ledColor: Color = C.led, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(22.dp, 22.dp, 12.dp, 12.dp)).background(Brush.verticalGradient(listOf(C.printerTop, C.printerBot)))) {
        Text(tag, style = T.smallM.copy(letterSpacing = 2.sp()), color = Color(0xFF8E95FF), modifier = Modifier.padding(start = 22.dp, top = 6.dp))
        Box(Modifier.align(Alignment.TopEnd).padding(end = 22.dp, top = 10.dp).size(8.dp).clip(CircleShape).background(ledColor))
        Box(Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, bottom = 8.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF03051A)))
    }
}

private fun Int.sp() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)

/** Kağıt fiş: altta testere kenarı */
@Composable
fun Paper(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        Column(Modifier.fillMaxWidth().background(C.paper).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp), content = content)
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val w = 16.dp.toPx(); val n = (size.width / w).toInt().coerceAtLeast(1); val step = size.width / n
            val p = Path().apply {
                moveTo(0f, 0f); lineTo(size.width, 0f)
                for (i in n downTo 1) { lineTo(i * step - step / 2, size.height); lineTo((i - 1) * step, 0f) }
                close()
            }
            drawPath(p, C.paper)
        }
    }
}

@Composable
fun Dash() {
    Canvas(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(2.dp)) {
        drawLine(C.line, Offset(0f, 1f), Offset(size.width, 1f), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    }
}

/** Fiş satırı: ad ........ tarih  tutar */
@Composable
fun Leader(name: String, mid: String?, amount: String, sub: String? = null, subColor: Color = C.mute, strike: Boolean = false, mark: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            if (mark != null) { mark(); Spacer(Modifier.width(6.dp)) }
            Text(name, style = T.bodyM, color = C.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Canvas(Modifier.weight(1f).padding(horizontal = 6.dp).height(14.dp).widthIn(min = 6.dp)) {
                drawLine(C.line, Offset(0f, size.height - 3f), Offset(size.width, size.height - 3f), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())))
            }
            if (mid != null) { Text(mid, style = T.body, color = C.mute, maxLines = 1); Spacer(Modifier.width(8.dp)) }
            Text(amount, style = T.bodyB.copy(textDecoration = if (strike) androidx.compose.ui.text.style.TextDecoration.LineThrough else null), color = C.ink, maxLines = 1, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 76.dp))
        }
        if (sub != null) Text(sub, style = T.small, color = subColor, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun KV(k: String, v: String, big: Boolean = false, vColor: Color = C.ink, sub: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = if (big) Alignment.CenterVertically else Alignment.Top) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(k, style = T.body, color = C.ink)
            if (sub != null) Text(sub, style = T.small, color = C.mute)
        }
        Text(v, style = if (big) T.dotL else T.bodyB, color = vColor, maxLines = if (big) 1 else 6, textAlign = TextAlign.End)
    }
}

/** Sarı vurgulu satır (Maaş Fişi'ndeki fark satırı) */
@Composable
fun HlRow(k: String, v: String) {
    Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(C.hl).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(k, style = T.bodyB, color = C.ink, modifier = Modifier.weight(1f))
        Text(v, style = T.dotM, color = C.ink, maxLines = 1)
    }
}

/** Damga: ÖDENDİ / GECİKTİ / AÇIK */
@Composable
fun Stamp(text: String, color: Color, size: TextStyle = T.title, modifier: Modifier = Modifier) {
    Box(modifier.rotate(-12f).border(5.dp, color.copy(alpha = 0.9f), RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 2.dp)) {
        Text(text, style = size, color = color.copy(alpha = 0.9f))
    }
}

/** Fiş altındaki barkod */
@Composable
fun Barcode(seed: String) {
    Canvas(Modifier.fillMaxWidth().padding(top = 12.dp).height(28.dp)) {
        var x = 0f; var h = seed.hashCode()
        while (x < size.width) {
            h = h * 1103515245 + 12345
            val w = (((h ushr 16) and 3) + 1) * 2.2f
            drawRect(C.ink, Offset(x, 0f), androidx.compose.ui.geometry.Size(w, size.height))
            x += w + (((h ushr 20) and 3) + 1) * 2.4f
        }
    }
    Text(seed.uppercase().chunked(1).joinToString(" "), style = T.small.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(3f, androidx.compose.ui.unit.TextUnitType.Sp)), color = C.mute, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp), maxLines = 1)
}

@Composable
fun RoundIcon(icon: ImageVector, desc: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.minimumInteractiveComponentSize().size(48.dp).clip(CircleShape).background(if (enabled) C.glass else C.glass.copy(alpha = 0.06f)).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = Color.White.copy(alpha = if (enabled) 1f else 0.3f), modifier = Modifier.size(22.dp))
    }
}

/** Alt çubuktaki büyük düğme */
@Composable
fun BigBtn(text: String, primary: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp)).background(if (primary) (if (enabled) C.hl else C.hl.copy(alpha = 0.4f)) else Color(0x2BFFFFFF))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.btn, color = if (primary) C.ink else Color.White, maxLines = 1) }
}

/** Kağıt üstünde düğme (koyu mürekkep) */
@Composable
fun InkBtn(text: String, modifier: Modifier = Modifier, outline: Boolean = false, color: Color = C.ink, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).then(if (outline) Modifier.border(2.dp, color, RoundedCornerShape(14.dp)) else Modifier.background(color))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.btn, color = if (outline) color else Color.White, maxLines = 1) }
}

@Composable
fun Chip(text: String, sel: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(12.dp)).background(if (sel) C.ink else Color.White)
            .border(2.dp, if (sel) C.ink else Color(0xFFD9DED7), RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (sel) Color.White else C.ink, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = T.smallM, color = if (sel) Color.White else C.ink, maxLines = 1)
    }
}

@Composable
fun Lab(text: String) { Text(text, style = T.small, color = C.mute, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)) }

@Composable
fun Field(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "", number: Boolean = false, big: Boolean = false, suffix: String = "", password: Boolean = false, single: Boolean = true) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).border(2.dp, Color(0xFFD9DED7), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = if (big) 10.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
        val st = if (big) T.title.copy(textAlign = TextAlign.Center) else T.body.copy(fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, style = st, color = Color(0xFFA5ACBA), modifier = Modifier.fillMaxWidth())
            BasicTextField(value, onChange, singleLine = single, textStyle = st.copy(color = C.ink), cursorBrush = SolidColor(C.blue), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else if (password) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
                visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None)
        }
        if (suffix.isNotEmpty()) Text(suffix, style = if (big) T.dotM else T.bodyB, color = C.mute)
    }
}

@Composable
fun Toggle(title: String, sub: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onChange(!on) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = T.bodyM, color = C.ink)
            if (sub != null) Text(sub, style = T.small, color = C.mute)
        }
        Box(Modifier.size(52.dp, 30.dp).clip(RoundedCornerShape(15.dp)).background(if (on) C.ok else Color(0xFFC9CFD8)).padding(3.dp), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White))
        }
    }
}

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))
