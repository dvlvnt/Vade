package com.dvlvnt.vade.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dvlvnt.vade.data.*
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(vm: Vm) {
    val s = vm.s
    val k = vm.month
    val cur = ym()
    val tick = haptic()
    val still = LocalReduceMotion.current
    Box(Modifier.fillMaxSize().blueBg()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Vade", style = T.brand, color = Color.White, modifier = Modifier.weight(1f))
                RoundIcon(Icons.Rounded.BarChart, "Özet") { tick(false); vm.go(Scr.Stats) }
                Spacer(Modifier.width(8.dp))
                RoundIcon(Icons.Rounded.Settings, "Ayarlar") { tick(false); vm.go(Scr.Settings) }
            }
            Segmented(vm)
            if (vm.view != "list") {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Önceki ay") { tick(false); vm.month = YearMonth.parse(k).minusMonths(1).toString() }
                    Text(ymTxt(k), style = T.dotM, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 200.dp))
                    RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Sonraki ay") { tick(false); vm.month = YearMonth.parse(k).plusMonths(1).toString() }
                }
            } else Gap(12.dp)
            if (vm.view == "list") {
                BillList(vm)
            } else {
                val items = s.monthItems(k)
                val over = if (k == cur) s.overdueBefore(k) else emptyList()
                val late = (items + over).any { !s.isPaid(it.bill.id, it.period) && it.days < 0 }
                Printer("FATURA", if (late) C.stamp else C.led)
                Box(Modifier.fillMaxWidth().offset(y = (-6).dp).clipToBounds()) {
                    AnimatedContent(
                        targetState = k,
                        transitionSpec = {
                            if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else slideInVertically(tween(700)) { -it } togetherWith fadeOut(tween(150))
                        },
                        label = "fis",
                    ) { m -> Receipt(vm, m) }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(120.dp))
        }
        // alt çubuk
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEB0E1178))))
                .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BigBtn("Ödeme yap", true, Modifier.weight(1f)) { tick(false); vm.sheet = Sheet.PickDue }
            BigBtn("Fatura ekle", false, Modifier.weight(1f)) { tick(false); vm.sheet = Sheet.Edit(null) }
        }
    }
}

private val SHORT = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
fun shortDay(d: java.time.LocalDate) = "${d.dayOfMonth} ${SHORT[d.monthValue - 1]}"

@Composable
private fun Receipt(vm: Vm, k: String) {
    val s = vm.s
    val cur = ym()
    val items = s.monthItems(k)
    val over = if (k == cur) s.overdueBefore(k) else emptyList()
    Paper(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        Text("FATURA FİŞİ", style = T.dotL, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(ymTxt(k) + " · basım " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("d.MM HH:mm")), style = T.small, color = C.mute, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        Dash()
        if (items.isEmpty() && over.isEmpty()) {
            Text(if (s.bills.isEmpty()) "Henüz fatura yok" else "Bu ay ödenecek fatura yok", style = T.bodyB, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            Text(if (s.bills.isEmpty()) "Aşağıdaki \"Fatura ekle\" ile elektrik, su, internet gibi faturalarını ekle." else "Yıllık ya da 3 aylık faturalar ödeme aylarında görünür.", style = T.small, color = C.mute, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp))
        }
        if (over.isNotEmpty()) {
            Text("ÖNCEKİ AYLARDAN", style = T.smallM, color = C.stamp)
            over.forEach { d -> DueLine(vm, d) }
            Dash()
        }
        items.forEach { d -> DueLine(vm, d) }
        if (items.isNotEmpty() || over.isNotEmpty()) {
            Dash()
            val all = items + over
            val paid = all.filter { s.isPaid(it.bill.id, it.period) }.sumOf { d -> s.paymentsOf(d.bill.id, d.period).sumOf { it.inTry() } }
            val open = all.filter { !s.isPaid(it.bill.id, it.period) }
            val left = open.sumOf { o -> s.suggest(o.bill)?.let { o.bill.inTry(it) } ?: 0.0 }
            val unknown = open.count { s.suggest(it.bill) == null }
            KV("Ödenen", tl(paid))
            KV("Kalan", (if (open.any { !it.bill.fixed }) "~" else "") + tl(left), sub = if (unknown > 0) "$unknown faturanın tutarı henüz belli değil" else null)
            KV("Toplam", tl(paid + left), big = true)
            if (open.isNotEmpty()) HlRow("${open.size} fatura ödenmedi", tl(left, 0))
            Barcode("VD" + k.replace("-", "") + all.size)
            Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                val late = open.any { it.days < 0 }
                when {
                    late -> Stamp("GECİKTİ", C.stamp, T.dotL)
                    open.isEmpty() -> Stamp("ÖDENDİ", C.ok, T.dotL)
                    else -> Stamp("AÇIK", Color(0xFF8A93A6), T.dotL)
                }
            }
        } else Gap(6.dp)
    }
}

@Composable
private fun DueLine(vm: Vm, d: Due) {
    val s = vm.s
    val paid = s.isPaid(d.bill.id, d.period)
    val pays = s.paymentsOf(d.bill.id, d.period)
    val sug = s.suggest(d.bill)
    val amount = if (paid) money(pays.sumOf { it.amount }, d.bill.currency) else sug?.let { (if (d.bill.fixed) "" else "~") + money(it, d.bill.currency) } ?: "—"
    val days = d.days
    val (sub, col) = when {
        paid -> "ödendi " + (pays.maxOfOrNull { it.date }?.let { runCatching { shortDay(java.time.LocalDate.parse(it)) }.getOrDefault(it) } ?: "") to C.ok
        days < 0 -> "${-days} gün gecikti" to C.stamp
        days == 0L -> "bugün son gün" to C.stamp
        days == 1L -> "yarın son gün" to C.ink
        else -> "$days gün kaldı" to C.mute
    }
    Leader(
        d.bill.name, null, amount,
        shortDay(d.date) + " · " + sub + (if (d.bill.currency != "TRY") {
            val v = if (paid) pays.sumOf { it.inTry() } else sug?.let { d.bill.inTry(it) }
            v?.let { " · ≈ " + tl(it, 0) } ?: ""
        } else ""), col,
        mark = { if (paid) Icon(Icons.Rounded.Check, null, tint = C.ok, modifier = Modifier.size(16.dp)) else Box(Modifier.size(16.dp).clip(CircleShape).background(Color(catOf(d.bill.cat).color))) },
    ) { if (paid) vm.go(Scr.BillS(d.bill.id)) else vm.sheet = Sheet.Pay(d.bill.id, d.period) }
}

@Composable
private fun BillList(vm: Vm) {
    val s = vm.s
    if (s.bills.isEmpty()) Text("Henüz fatura yok. Alttaki \"Fatura ekle\" ile başla.", style = T.body, color = C.onBlueMute, modifier = Modifier.padding(vertical = 12.dp))
    s.bills.filter { !it.archived }.sortedBy { s.nextOpen(it)?.date ?: java.time.LocalDate.MAX }.forEach { b ->
        val n = s.nextOpen(b)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { vm.go(Scr.BillS(b.id)) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(C.glass), contentAlignment = Alignment.Center) {
                Icon(catIcon(b.cat), null, tint = Color(catOf(b.cat).color), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(b.name, style = T.bodyB, color = Color.White, maxLines = 1)
                Text("${everyTxt(b.every)} · ayın ${b.dueDay}'i" + (if (b.fixed && b.amount != null) " · ${money(b.amount, b.currency, 0)}" else ""), style = T.small, color = C.onBlueMute, maxLines = 1)
            }
            if (n != null) Column(horizontalAlignment = Alignment.End) {
                Text(shortDay(n.date), style = T.bodyB, color = if (n.days < 0) C.hl else Color.White)
                Text(when { n.days < 0 -> "${-n.days} gün gecikti"; n.days == 0L -> "bugün"; else -> "${n.days} gün" }, style = T.small, color = if (n.days < 0) C.hl else C.onBlueMute)
            }
        }
    }
}

/** Üstte iki görünüm: bu ayın fişi ya da bütün faturalar */
@Composable
private fun Segmented(vm: Vm) {
    val tick = haptic()
    val s = vm.s
    val open = s.bills.filter { !it.archived }.mapNotNull { s.nextOpen(it) }
    val late = open.count { it.days < 0 }
    Row(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.glass).padding(4.dp)) {
        listOf("fis" to "Bu ayın fişi", "list" to "Faturalar (${s.bills.count { !it.archived }})").forEach { (id, l) ->
            val sel = vm.view == id
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(if (sel) Color.White else Color.Transparent).clickable { tick(false); vm.view = id },
                contentAlignment = Alignment.Center,
            ) { Text(l, style = T.bodyB, color = if (sel) C.ink else Color.White) }
        }
    }
    if (late > 0) Text("$late fatura gecikti", style = T.bodyB, color = C.hl, modifier = Modifier.padding(top = 8.dp).clickable { vm.sheet = Sheet.PickDue })
    val q = s.bills.filter { !it.archived && it.qPath != null && !it.qNo.isNullOrBlank() }
    if (q.isNotEmpty()) {
        val owed = q.sumOf { it.owed ?: 0.0 }
        val lastAt = q.maxOf { it.owedAt }
        Row(
            Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.glass)
                .clickable { tick(false); vm.querying = q.map { it.id } }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.TravelExplore, null, tint = C.hl, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("İnternetten borç sorgula", style = T.bodyB, color = Color.White)
                Text(
                    if (lastAt == 0L) "${q.size} fatura: " + q.joinToString(", ") { it.name }
                    else "Son sorgu ${agoTxt(lastAt)} · toplam ${tl(owed)}",
                    style = T.small, color = C.onBlueMute, maxLines = 1,
                )
            }
            Text("Sorgula", style = T.bodyB, color = C.hl)
        }
    }
}

/** "2 saat önce" gibi */
fun agoTxt(ms: Long): String {
    val m = (System.currentTimeMillis() - ms) / 60000
    return when { m < 1 -> "az önce"; m < 60 -> "$m dk önce"; m < 1440 -> "${m / 60} sa önce"; else -> "${m / 1440} gün önce" }
}
