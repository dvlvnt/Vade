package com.dvlvnt.vade.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dvlvnt.vade.data.*
import java.time.YearMonth

@Composable
fun TopRow(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 10.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", onClick = onBack)
        Text(title, style = T.h.copy(fontSize = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp)), color = Color.White, maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        action?.invoke()
    }
}

@Composable
fun BillScreen(vm: Vm, id: String) {
    val s = vm.s
    val b = s.bills.find { it.id == id }
    if (b == null) { LaunchedEffect(Unit) { vm.back() }; return }
    val tick = haptic()
    val next = s.nextOpen(b)
    val pays = s.payments.filter { it.billId == id }.sortedByDescending { it.period }
    Box(Modifier.fillMaxSize().blueBg()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            TopRow(b.name, { vm.back() }) { RoundIcon(Icons.Rounded.Edit, "Düzenle") { tick(false); vm.sheet = Sheet.Edit(id) } }
            Printer(catOf(b.cat).name.uppercase(), if (next != null && next.days < 0) C.stamp else C.led)
            Paper(Modifier.fillMaxWidth().padding(horizontal = 18.dp).offset(y = (-8).dp)) {
                Text(b.name.uppercase(), style = T.title, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text(everyTxt(b.every) + " · " + catOf(b.cat).name, style = T.bodyM, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                Dash()
                KV("Son ödeme günü", if (b.every == 1) "Her ayın ${b.dueDay}'i" else "${b.dueDay} ${MONTHS[YearMonth.parse(b.startYm()).monthValue - 1]} ve ${b.every} ayda bir")
                KV(
                    "Tutar", if (b.fixed && b.amount != null) "Sabit " + money(b.amount, b.currency) else "Değişken" + (s.suggest(b)?.let { ", son " + money(it, b.currency) } ?: ""),
                    sub = if (b.currency != "TRY") (b.amount ?: s.suggest(b))?.let { v -> Fx.toTry(v, b.currency)?.let { "≈ ${tl(it, 0)} · bugünkü kur (1 ${curSym(b.currency)} = ${fmt(Fx.rate(b.currency)!!, 2)} TL)" } ?: "kur alınamadı" } else null,
                )
                if (next != null) KV("Sıradaki", dayTxt(next.date), vColor = if (next.days < 0) C.stamp else C.ink,
                    sub = when { next.days < 0 -> "${-next.days} gün gecikti"; next.days == 0L -> "bugün son gün"; else -> "${next.days} gün kaldı" })
                KV("Hatırlatma", if (b.remind.off) "Kapalı" else b.remind.rules.sortedBy { it.d }.joinToString("\n") { ruleTxt(it) } + (if (b.remind.daily) "\nGecikince her gün" else ""))
                if (!b.note.isNullOrBlank()) KV("Not", b.note)
                if (b.qPath != null) {
                    Dash()
                    KV(
                        "İnternetten borç",
                        when { b.owedAt == 0L -> "Sorgulanmadı"; (b.owed ?: 0.0) <= 0.0 -> "Borç yok"; else -> money(b.owed!!, b.currency) },
                        vColor = if ((b.owed ?: 0.0) > 0 && b.owedDue?.let { java.time.LocalDate.parse(it).isBefore(today()) } == true) C.stamp else C.ink,
                        sub = listOfNotNull(
                            b.owedDue?.let { "son ödeme " + dayTxtY(java.time.LocalDate.parse(it)) },
                            if (b.owedAt > 0) "sorgu " + agoTxt(b.owedAt) else null,
                            (b.qName ?: "") + " · " + (b.qNo ?: ""),
                        ).joinToString("\n"),
                    )
                    Gap(8.dp)
                    InkBtn("İnternetten sorgula", Modifier.fillMaxWidth(), outline = true, color = C.blue) { tick(false); vm.querying = listOf(b.id) }
                }
                if (pays.size >= 2) { Dash(); Bars(pays.take(12).reversed().map { YearMonth.parse(it.period) to it.amount }, b.currency) }
                Dash()
                Text("ÖDEMELER", style = T.smallM, color = C.mute)
                if (pays.isEmpty()) Text("Henüz ödeme yok", style = T.body, color = C.mute, modifier = Modifier.padding(vertical = 8.dp))
                pays.forEach { p ->
                    Leader(
                        ymTxt(p.period), runCatching { shortDay(java.time.LocalDate.parse(p.date)) }.getOrDefault(p.date), money(p.amount, p.currency),
                        sub = listOfNotNull(
                            if (p.currency != "TRY") "≈ " + tl(p.inTry(), 0) + (if (p.tryAmt != null) " (o günün kuru)" else "") else null,
                            p.note?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ").ifBlank { null },
                        mark = { if (p.photo != null) Icon(Icons.Rounded.Image, "Dekont var", tint = C.mute, modifier = Modifier.size(16.dp)) },
                    ) { vm.sheet = Sheet.Pay(id, p.period, p.id) }
                }
                if (pays.isNotEmpty()) {
                    Dash()
                    if (b.currency == "TRY") {
                        KV("Toplam ödenen", tl(pays.sumOf { it.amount }))
                        KV("Ortalama", tl(pays.sumOf { it.amount } / pays.size))
                    } else {
                        KV("Toplam ödenen", money(pays.sumOf { it.amount }, b.currency), sub = "≈ " + tl(pays.sumOf { it.inTry() }, 0))
                        KV("Ortalama", money(pays.sumOf { it.amount } / pays.size, b.currency))
                    }
                }
                Barcode("VD" + b.id.take(6))
            }
            Spacer(Modifier.navigationBarsPadding().height(110.dp))
        }
        if (next != null) Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEB0E1178))))
                .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 14.dp),
        ) {
            BigBtn("${ymTxt(next.period)} ödemesini gir", true, Modifier.fillMaxWidth()) { tick(false); vm.sheet = Sheet.Pay(id, next.period) }
        }
    }
}

/** Mürekkeple çubuk grafik: dönem tutarları */
@Composable
fun Bars(data: List<Pair<YearMonth, Double>>, cur: String) {
    val tm = rememberTextMeasurer()
    val max = data.maxOfOrNull { it.second }?.takeIf { it > 0 } ?: 1.0
    Text("SON ${data.size} ÖDEME", style = T.smallM, color = C.mute)
    Canvas(Modifier.fillMaxWidth().height(150.dp).padding(top = 8.dp)) {
        val lab = 18.dp.toPx(); val top = 16.dp.toPx(); val h = size.height - lab - top
        val w = size.width / data.size
        data.forEachIndexed { i, (m, v) ->
            val bh = (v / max * h).toFloat().coerceAtLeast(2f)
            val x = i * w + w * 0.18f
            drawRect(C.ink, Offset(x, top + h - bh), Size(w * 0.64f, bh))
            val l = tm.measure(SHORT_M[m.monthValue - 1], T.small.copy(color = C.mute))
            drawText(l, topLeft = Offset(i * w + (w - l.size.width) / 2, size.height - l.size.height))
        }
        val last = data.last().second
        val tl = tm.measure(fmt(last, 0), T.smallM.copy(color = C.ink))
        val lx = (data.size - 1) * w + (w - tl.size.width) / 2
        drawText(tl, topLeft = Offset(lx.coerceAtMost(size.width - tl.size.width), (top + h - (last / max * h).toFloat() - tl.size.height - 2f).coerceAtLeast(0f)))
    }
}

val SHORT_M = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
