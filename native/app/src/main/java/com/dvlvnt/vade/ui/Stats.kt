package com.dvlvnt.vade.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dvlvnt.vade.data.*
import java.time.YearMonth

@Composable
fun StatsScreen(vm: Vm) {
    val s = vm.s
    var year by remember { mutableIntStateOf(today().year) }
    val tick = haptic()
    val ofYear = s.payments.filter { it.period.startsWith("$year-") }
    val prev = s.payments.filter { it.period.startsWith("${year - 1}-") }
    val nowM = if (year == today().year) today().monthValue else 12
    val ytd = ofYear.filter { YearMonth.parse(it.period).monthValue <= nowM }.sumOf { it.inTry() }
    val prevYtd = prev.filter { YearMonth.parse(it.period).monthValue <= nowM }.sumOf { it.inTry() }
    Column(Modifier.fillMaxSize().blueBg().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        TopRow("Özet", { vm.back() })
        Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Önceki yıl") { tick(false); year-- }
            Text("$year", style = T.dotM, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 140.dp))
            RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Sonraki yıl", enabled = year < today().year) { tick(false); year++ }
        }
        Printer("YILLIK")
        Paper(Modifier.fillMaxWidth().padding(horizontal = 18.dp).offset(y = (-8).dp)) {
            Text("YILLIK ÖZET", style = T.title, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text("$year", style = T.bodyM, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            Dash()
            KV("Toplam ödenen", tl(ofYear.sumOf { it.inTry() }), big = true)
            val months = ofYear.map { it.period }.distinct().size
            if (months > 0) KV("Aylık ortalama", tl(ofYear.sumOf { it.inTry() } / months))
            if (prevYtd > 0) {
                val df = ytd - prevYtd
                KV("Geçen yıl aynı dönem", tl(prevYtd), sub = "Ocak–${MONTHS[nowM - 1]}")
                HlRow(if (df >= 0) "Geçen yıldan fazla" else "Geçen yıldan az", (if (df >= 0) "+" else "−") + tl(kotlin.math.abs(df), 0) + " (%" + fmt(kotlin.math.abs(df) / prevYtd * 100, 0) + ")")
            }
            Dash()
            val byM = (1..12).map { m -> YearMonth.of(year, m) to ofYear.filter { YearMonth.parse(it.period).monthValue == m }.sumOf { it.inTry() } }
            if (byM.any { it.second > 0 }) Bars(byM, "TRY") else Text("Bu yıl ödeme kaydı yok", style = T.body, color = C.mute)
            if (ofYear.isNotEmpty()) { Dash(); Text("FATURA BAŞINA", style = T.smallM, color = C.mute) }
            ofYear.groupBy { it.billId }.map { (id, l) -> (s.bills.find { it.id == id }?.name ?: "Silinmiş fatura") to l.sumOf { it.inTry() } }
                .sortedByDescending { it.second }.forEach { (n, v) -> Leader(n, null, tl(v)) }
            Barcode("VD$year")
        }
        Spacer(Modifier.navigationBarsPadding().height(24.dp))
    }
}
