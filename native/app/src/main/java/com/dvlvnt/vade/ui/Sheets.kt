package com.dvlvnt.vade.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dvlvnt.vade.data.*
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetHost(vm: Vm) {
    val sh = vm.sheet ?: return
    ModalBottomSheet(
        onDismissRequest = { vm.sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = C.paper, contentColor = C.ink, scrimColor = Color(0x99050833),
        dragHandle = { Box(Modifier.statusBarsPadding().padding(top = 10.dp, bottom = 6.dp).size(40.dp, 5.dp).clip(CircleShape).background(Color(0xFFC9CFD8))) },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            when (sh) {
                is Sheet.Edit -> EditSheet(vm, sh.id)
                is Sheet.Pay -> PaySheet(vm, sh.billId, sh.period, sh.payId)
                Sheet.PickDue -> PickDueSheet(vm)
                is Sheet.Photo -> PhotoSheet(vm, sh.file)
            }
        }
    }
}

@Composable
private fun H(t: String, sub: String? = null) {
    Text(t, style = T.dotL, color = C.ink, modifier = Modifier.padding(top = 4.dp))
    if (sub != null) Text(sub, style = T.small, color = C.mute, modifier = Modifier.padding(top = 4.dp))
}

/* ================= fatura ekle / düzenle ================= */
@Composable
private fun ColumnScope.EditSheet(vm: Vm, id: String?) {
    val ex = vm.s.bills.find { it.id == id }
    var cat by remember { mutableStateOf(ex?.cat ?: "elektrik") }
    var name by remember { mutableStateOf(ex?.name ?: "Elektrik") }
    var touched by remember { mutableStateOf(ex != null) }
    var every by remember { mutableIntStateOf(ex?.every ?: 1) }
    var custom by remember { mutableStateOf(ex?.every?.takeIf { it !in listOf(1, 3, 6, 12) }?.toString() ?: "") }
    var start by remember { mutableStateOf(ex?.startYm() ?: ym()) }
    var day by remember { mutableIntStateOf(ex?.dueDay ?: 15) }
    var fixed by remember { mutableStateOf(ex?.fixed ?: false) }
    var cur by remember { mutableStateOf(ex?.currency ?: "TRY") }
    var amt by remember { mutableStateOf(ex?.amount?.let { fmt(it) } ?: "") }
    var remOn by remember { mutableStateOf(!(ex?.remind?.off ?: false)) }
    val rules = remember { mutableStateListOf<Rule>().apply { addAll(ex?.remind?.rules ?: listOf(Rule(-3, "18:00"), Rule(0, "18:00"))) } }
    var daily by remember { mutableStateOf(ex?.remind?.daily ?: true) }
    var note by remember { mutableStateOf(ex?.note ?: "") }
    var qPath by remember { mutableStateOf(ex?.qPath) }
    var qName by remember { mutableStateOf(ex?.qName) }
    var qNo by remember { mutableStateOf(ex?.qNo ?: "") }
    var picking by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val tick = haptic()

    H(if (ex == null) "Fatura ekle" else "Faturayı düzenle")
    Lab("Tür")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CATS.forEach { c -> Chip(c.name, cat == c.id, catIcon(c.id)) { tick(false); cat = c.id; if (!touched) name = c.name } }
    }
    Lab("Ad")
    Field(name, { name = it.take(40); touched = true }, Modifier.fillMaxWidth(), hint = "Örneğin: Elektrik")

    Lab("İnternetten borç sorgulama (isteğe bağlı)")
    val known = KNOWN.filter { it.cat == cat }
    if (qPath == null) {
        if (known.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            known.forEach { k -> Chip(k.name, false) { tick(false); qPath = k.path; qName = k.name } }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).border(2.dp, Color(0xFFD9DED7), RoundedCornerShape(14.dp)).clickable { picking = true }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Kurumunu seç", style = T.bodyB, color = C.ink)
                Text("Elektrik, su, doğalgaz, telefon, internet… abone numarasıyla borç sorgulanır", style = T.small, color = C.mute)
            }
            Text("Seç", style = T.bodyB, color = C.blue)
        }
    } else {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).border(2.dp, C.blue, RoundedCornerShape(14.dp)).padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(qName ?: qPath!!, style = T.bodyB, color = C.ink, maxLines = 1)
                Text("odeme.com.tr/" + qPath, style = T.small, color = C.mute, maxLines = 1)
            }
            Text("Değiştir", style = T.bodyB, color = C.blue, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { picking = true }.padding(10.dp))
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { qPath = null; qName = null }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, "Kaldır", tint = C.mute) }
        }
        Gap(8.dp)
        Field(qNo, { qNo = it.filter { c -> !c.isWhitespace() }.take(30) }, Modifier.fillMaxWidth(), hint = "Abone / sözleşme / tesisat no")
        Text("Faturanın üstünde yazar. Doğalgazda \"Sözleşme Hesabı\", elektrikte \"Sözleşme No\".", style = T.small, color = C.mute, modifier = Modifier.padding(top = 4.dp))
    }
    if (picking) PickInstDialog(cat, onPick = { path, nm -> qPath = path; qName = nm; picking = false }) { picking = false }

    Lab("Son ödeme günü")
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepBtn(Icons.Rounded.Remove) { day = if (day <= 1) 31 else day - 1 }
        Text("$day", style = T.title, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        StepBtn(Icons.Rounded.Add) { day = if (day >= 31) 1 else day + 1 }
    }
    Text(if (day > 28) "Kısa aylarda ayın son günü sayılır." else "Her ödeme ayının $day'i", style = T.small, color = C.mute, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    Lab("Tutar")
    Toggle("Sabit tutar", if (fixed) "Her dönem aynı, ödeyince hazır gelir" else "Değişken, ödeyince tutarı girersin", fixed) { fixed = it }
    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Fx.CURS.forEach { c -> Chip(curSym(c), cur == c) { tick(false); cur = c } }
    }
    Field(amt, { amt = it }, Modifier.fillMaxWidth(), hint = if (fixed) "450" else "Tahmini tutar (isteğe bağlı)", number = true, suffix = curSym(cur))
    if (cur != "TRY") {
        val v = parseNum(amt)
        val r = Fx.rate(cur)
        Text(
            when {
                r == null -> "Kur alınamadı, internet bağlantısını kontrol et"
                v != null && v > 0 -> "≈ ${tl(v * r, 0)} · bugünkü kur 1 ${curSym(cur)} = ${fmt(r, 2)} TL"
                else -> "Bugünkü kur 1 ${curSym(cur)} = ${fmt(r, 2)} TL"
            },
            style = T.small, color = C.mute, modifier = Modifier.padding(top = 4.dp),
        )
    }

    var more by remember { mutableStateOf(ex != null) }
    if (!more) {
        Row(
            Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).border(2.dp, Color(0xFFD9DED7), RoundedCornerShape(14.dp)).clickable { more = true }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Sıklık, hatırlatma ve not", style = T.bodyB, color = C.ink)
                Text(everyTxt(every) + " · " + (if (!remOn) "hatırlatma kapalı" else rules.sortedBy { it.d }.joinToString(", ") { ruleTxt(it) }) + (if (daily && remOn) " · gecikince her gün" else ""), style = T.small, color = C.mute)
            }
            Text("Değiştir", style = T.bodyB, color = C.blue)
        }
    } else {
        Lab("Ne sıklıkla")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "Aylık", 3 to "3 ayda bir", 6 to "6 ayda bir", 12 to "Yıllık").forEach { (n, l) -> Chip(l, every == n && custom.isEmpty()) { tick(false); every = n; custom = "" } }
            Chip("Özel", custom.isNotEmpty()) { tick(false); custom = custom.ifEmpty { "2" }; every = custom.toIntOrNull() ?: 2 }
        }
        if (custom.isNotEmpty()) {
            Gap(8.dp)
            Field(custom, { v -> custom = v.filter { it.isDigit() }.take(2); custom.toIntOrNull()?.takeIf { it in 1..60 }?.let { every = it } }, Modifier.fillMaxWidth(), number = true, suffix = "ayda bir")
        }
        if (every > 1) {
            Lab("İlk ödeme ayı")
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepBtn(Icons.Rounded.Remove) { start = YearMonth.parse(start).minusMonths(1).toString() }
                Text(ymTxt(start), style = T.dotS, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                StepBtn(Icons.Rounded.Add) { start = YearMonth.parse(start).plusMonths(1).toString() }
            }
            val next = (0..every).map { YearMonth.parse(start).plusMonths((it * every).toLong()) }.take(4).joinToString(", ") { "${SHORT_M[it.monthValue - 1]} ${it.year}" }
            Text("Ödeme ayları: $next …", style = T.small, color = C.mute, modifier = Modifier.padding(top = 4.dp))
        }
        Lab("Hatırlatma")
        Toggle("Hatırlat", null, remOn) { remOn = it; if (it) vm.askNotif = true }
        if (remOn) {
            rules.forEachIndexed { i, r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).border(2.dp, Color(0xFFD9DED7), RoundedCornerShape(14.dp)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StepBtn(Icons.Rounded.Remove, small = true) { rules[i] = r.copy(d = (r.d - 1).coerceAtLeast(-30)) }
                    Text(when { r.d < 0 -> "${-r.d} gün önce"; r.d == 0 -> "Son gün"; else -> "${r.d} gün sonra" }, style = T.bodyB, color = C.ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    StepBtn(Icons.Rounded.Add, small = true) { rules[i] = r.copy(d = (r.d + 1).coerceAtMost(30)) }
                    Text(r.t, style = T.dotS, color = C.blue, modifier = Modifier.padding(horizontal = 8.dp).clip(RoundedCornerShape(10.dp)).clickable {
                        val t = hm(r.t); TimePickerDialog(ctx, { _, h, m -> rules[i] = r.copy(t = "%02d:%02d".format(h, m)) }, t.hour, t.minute, true).show()
                    }.padding(horizontal = 8.dp, vertical = 10.dp))
                    if (rules.size > 1) Box(Modifier.size(44.dp).clip(CircleShape).clickable { rules.removeAt(i) }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, "Kaldır", tint = C.mute) }
                }
            }
            if (rules.size < 6) Text("+ Hatırlatma ekle", style = T.bodyB, color = C.blue, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).clickable {
                rules.add(Rule(-1, rules.lastOrNull()?.t ?: "18:00"))
            }.padding(10.dp))
            Text("Saate dokunarak değiştir.", style = T.small, color = C.mute)
            Toggle("Gecikince her gün sor", "Ödeyene kadar her gün \"Ödedin mi?\" bildirimi", daily) { daily = it }
        }
        Lab("Not")
        Field(note, { note = it.take(120) }, Modifier.fillMaxWidth(), hint = "Abone numarası, hesap vb. (isteğe bağlı)")
    }
    Gap(18.dp)
    InkBtn(if (ex == null) "Faturayı ekle" else "Kaydet", Modifier.fillMaxWidth()) {
        if (name.isBlank()) { vm.say("Faturaya bir ad ver"); return@InkBtn }
        val a = parseNum(amt)
        if (fixed && (a == null || a <= 0)) { vm.say("Sabit tutarı yaz"); return@InkBtn }
        val b = (ex ?: Bill(newId(), created = System.currentTimeMillis())).copy(
            cat = cat, name = name.trim(), every = every.coerceIn(1, 60), start = if (every == 1) (ex?.start ?: ym()) else start,
            dueDay = day, fixed = fixed, amount = a?.takeIf { it > 0 }, currency = cur,
            remind = Remind(rules.sortedBy { it.d }.distinct(), daily, !remOn), note = note.trim().ifEmpty { null },
            qPath = qPath, qName = qName, qNo = qNo.trim().ifEmpty { null },
        )
        vm.update { st -> st.copy(bills = if (ex != null) st.bills.map { if (it.id == b.id) b else it } else st.bills + b) }
        tick(true); vm.sheet = null; vm.say(if (ex == null) "${b.name} eklendi" else "Kaydedildi")
        if (remOn) vm.askNotif = true
        // numara girildiyse hemen ilk sorguyu öner
        if (qPath != null && qNo.isNotBlank() && ex?.qNo != qNo.trim()) vm.querying = listOf(b.id)
    }
    if (ex != null) {
        Gap(10.dp)
        InkBtn("Faturayı sil", Modifier.fillMaxWidth(), outline = true, color = C.stamp) {
            vm.sheet = null; vm.back()
            vm.remove("${ex.name} silindi") { st -> st.copy(bills = st.bills.filter { it.id != ex.id }, payments = st.payments.filter { it.billId != ex.id }) }
        }
    }
}

@Composable
private fun StepBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, small: Boolean = false, onClick: () -> Unit) {
    val tick = haptic()
    Box(Modifier.size(if (small) 44.dp else 52.dp).clip(CircleShape).background(if (small) C.paper else Color.White).border(2.dp, Color(0xFFD9DED7), CircleShape).clickable { tick(false); onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = C.ink)
    }
}

/* ================= ödeme ================= */
@Composable
private fun ColumnScope.PaySheet(vm: Vm, billId: String, period: String, payId: String?) {
    val b = vm.s.bills.find { it.id == billId } ?: return
    val ex = vm.s.payments.find { it.id == payId }
    val due = b.dueDate(period)
    var amt by remember { mutableStateOf((ex?.amount ?: vm.s.suggest(b))?.let { fmt(it) } ?: "") }
    var date by remember { mutableStateOf(ex?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today()) }
    var note by remember { mutableStateOf(ex?.note ?: "") }
    var photo by remember { mutableStateOf(ex?.photo) }
    val ctx = LocalContext.current
    val tick = haptic()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.savePhoto(uri)?.let { photo = it } ?: vm.say("Fotoğraf eklenemedi")
    }
    H(b.name, "${ymTxt(period)} · son gün ${dayTxtY(due)}")
    Lab(if (b.fixed) "Tutar (sabit)" else "Ne kadar ödedin")
    Field(amt, { amt = it }, Modifier.fillMaxWidth(), hint = "0,00", number = true, big = true, suffix = curSym(b.currency))
    if (b.currency != "TRY") parseNum(amt)?.takeIf { it > 0 }?.let { v ->
        Text(Fx.toTry(v, b.currency)?.let { "≈ ${tl(it, 0)} · bugünkü kur" } ?: "Kur alınamadı", style = T.small, color = C.mute, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
    if (!b.fixed) vm.s.payments.filter { it.billId == b.id && it.id != ex?.id }.maxByOrNull { it.period }?.let {
        Text("Geçen sefer ${money(it.amount, it.currency)} (${ymTxt(it.period)})", style = T.small, color = C.mute, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
    Lab("Ödeme günü")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Bugün", date == today()) { date = today() }
        Chip("Dün", date == today().minusDays(1)) { date = today().minusDays(1) }
        Chip("Son gün", date == due) { date = due }
        Chip(if (date != today() && date != today().minusDays(1) && date != due) dayTxtY(date) else "Tarih seç", date != today() && date != today().minusDays(1) && date != due) {
            DatePickerDialog(ctx, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) }, date.year, date.monthValue - 1, date.dayOfMonth).show()
        }
    }
    Lab("Not")
    Field(note, { note = it.take(120) }, Modifier.fillMaxWidth(), hint = "İsteğe bağlı")
    Lab("Dekont")
    val p = photo
    if (p == null) Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(2.dp, Color(0xFFD9DED7), RoundedCornerShape(14.dp)).clickable { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Icon(Icons.Rounded.AddAPhoto, null, tint = C.ink); Spacer(Modifier.width(10.dp)); Text("Dekont ya da fiş fotoğrafı ekle", style = T.bodyM, color = C.ink) }
    else Row(verticalAlignment = Alignment.CenterVertically) {
        val bmp = remember(p) { runCatching { BitmapFactory.decodeFile(vm.photoFile(p).path, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap() }.getOrNull() }
        if (bmp != null) Image(bmp, "Dekont", contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).clickable { vm.sheet = Sheet.Photo(p) })
        Spacer(Modifier.width(12.dp))
        Text("Değiştir", style = T.bodyB, color = C.blue, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.padding(10.dp))
        Text("Kaldır", style = T.bodyB, color = C.stamp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { photo = null }.padding(10.dp))
    }
    Gap(18.dp)
    InkBtn(if (ex == null) "Ödendi olarak işle" else "Kaydet", Modifier.fillMaxWidth(), color = C.ok) {
        val a = parseNum(amt)
        if (a == null || a <= 0) { vm.say("Tutarı yaz"); return@InkBtn }
        // dövizse o günün kuruyla TL karşılığı saklanır; sonradan kur değişse de değişmez
        val keepTry = if (b.currency == "TRY") null else if (ex != null && ex.amount == a && ex.tryAmt != null) ex.tryAmt else Fx.toTry(a, b.currency)
        val pay = Payment(ex?.id ?: newId(), billId, period, date.toString(), a, b.currency, note.trim().ifEmpty { null }, System.currentTimeMillis(), photo, keepTry)
        vm.pay(pay); tick(true); vm.sheet = null
        vm.say("${b.name} · ${ymTxt(period)} ödendi")
    }
    if (ex != null) {
        Gap(10.dp)
        InkBtn("Ödemeyi sil", Modifier.fillMaxWidth(), outline = true, color = C.stamp) {
            vm.sheet = null
            vm.remove("Ödeme silindi") { st -> st.copy(payments = st.payments.filter { it.id != ex.id }) }
        }
    }
}

/* ================= hangi fatura ================= */
@Composable
private fun ColumnScope.PickDueSheet(vm: Vm) {
    val s = vm.s
    val list = s.bills.filter { !it.archived }.mapNotNull { s.nextOpen(it) }.sortedBy { it.date }
    H("Ödeme yap", "Hangi faturayı ödedin?")
    Gap(8.dp)
    if (list.isEmpty()) Text(if (s.bills.isEmpty()) "Önce fatura ekle." else "Ödenmemiş fatura yok.", style = T.body, color = C.mute, modifier = Modifier.padding(vertical = 12.dp))
    list.forEach { d ->
        Leader(d.bill.name, shortDay(d.date), s.suggest(d.bill)?.let { (if (d.bill.fixed) "" else "~") + money(it, d.bill.currency) } ?: "—",
            sub = ymTxt(d.period) + " · " + when { d.days < 0 -> "${-d.days} gün gecikti"; d.days == 0L -> "bugün son gün"; else -> "${d.days} gün kaldı" },
            subColor = if (d.days <= 0) C.stamp else C.mute,
            mark = { Icon(catIcon(d.bill.cat), null, tint = C.ink, modifier = Modifier.size(18.dp)) },
        ) { vm.sheet = Sheet.Pay(d.bill.id, d.period) }
    }
}

@Composable
private fun ColumnScope.PhotoSheet(vm: Vm, file: String) {
    val bmp = remember(file) { runCatching { BitmapFactory.decodeFile(vm.photoFile(file).path)?.asImageBitmap() }.getOrNull() }
    H("Dekont")
    Gap(10.dp)
    if (bmp != null) Image(bmp, "Dekont", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)))
    else Text("Fotoğraf bulunamadı", style = T.body, color = C.mute)
}
