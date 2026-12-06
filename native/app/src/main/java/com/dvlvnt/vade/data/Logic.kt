package com.dvlvnt.vade.data

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

val TR: Locale = Locale.forLanguageTag("tr-TR")
val MONTHS = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

fun fmt(v: Double, d: Int = 2): String {
    val f = NumberFormat.getNumberInstance(TR); f.minimumFractionDigits = d; f.maximumFractionDigits = d
    return f.format(v)
}
fun tl(v: Double, d: Int = 2) = fmt(v, d) + " TL"
fun curSym(c: String) = when (c) { "TRY" -> "TL"; "EUR" -> "EUR"; "USD" -> "USD"; "PLN" -> "PLN"; else -> c }
fun money(v: Double, c: String = "TRY", d: Int = 2) = fmt(v, if (d == 2 && v % 1.0 == 0.0) 0 else d) + " " + curSym(c)

fun parseNum(s: String): Double? {
    val t = s.trim().replace(" ", "")
    if (t.isEmpty()) return null
    val n = if (t.contains(',')) t.replace(".", "").replace(',', '.') else if (Regex("^\\d+\\.\\d{1,2}$").matches(t)) t else t.replace(".", "")
    return n.toDoubleOrNull()
}

fun ym(d: LocalDate = LocalDate.now()): String = YearMonth.from(d).toString()
fun ymOf(s: String): YearMonth = YearMonth.parse(s)
fun ymTxt(s: String): String = ymOf(s).let { "${MONTHS[it.monthValue - 1]} ${it.year}" }
fun dayTxt(d: LocalDate): String = "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
fun dayTxtY(d: LocalDate): String = "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]} ${d.year}"
fun today(): LocalDate = LocalDate.now()

fun everyTxt(n: Int) = when (n) { 1 -> "Aylık"; 2 -> "2 ayda bir"; 3 -> "3 ayda bir"; 6 -> "6 ayda bir"; 12 -> "Yıllık"; else -> "$n ayda bir" }

/* ---------- dönemler ---------- */
fun Bill.startYm(): String = start ?: ym(if (created > 0) java.time.Instant.ofEpochMilli(created).atZone(java.time.ZoneId.systemDefault()).toLocalDate() else today())

/** Bu fatura bu ay ödenecek mi */
fun Bill.dueIn(k: String): Boolean {
    val s = ymOf(startYm()); val m = ymOf(k)
    if (m.isBefore(s)) return false
    val diff = ChronoUnit.MONTHS.between(s, m)
    return diff % every.coerceAtLeast(1) == 0L
}

fun Bill.dueDate(k: String): LocalDate { val m = ymOf(k); return m.atDay(dueDay.coerceIn(1, m.lengthOfMonth())) }

fun AppState.paymentsOf(billId: String, k: String) = payments.filter { it.billId == billId && it.period == k }
fun AppState.isPaid(billId: String, k: String) = payments.any { it.billId == billId && it.period == k }

data class Due(val bill: Bill, val period: String, val date: LocalDate) {
    val days: Long get() = ChronoUnit.DAYS.between(today(), date)
}

/** Ödenmemiş en eski dönem (gecikmiş olabilir), 24 aydan eskiye bakmaz */
fun AppState.nextOpen(b: Bill): Due? {
    var m = ymOf(b.startYm())
    val floor = YearMonth.now().minusMonths(24)
    if (m.isBefore(floor)) m = floor
    repeat(60) {
        val k = m.toString()
        if (b.dueIn(k) && !isPaid(b.id, k)) return Due(b, k, b.dueDate(k))
        m = m.plusMonths(1)
    }
    return null
}

/** Bir ayın fişi: o ay ödenecek faturalar */
fun AppState.monthItems(k: String): List<Due> = bills.filter { !it.archived && it.dueIn(k) }.map { Due(it, k, it.dueDate(k)) }.sortedBy { it.date }

/** Önceki aylardan kalan ödenmemişler */
fun AppState.overdueBefore(k: String): List<Due> {
    val m = ymOf(k)
    return bills.filter { !it.archived }.mapNotNull { nextOpen(it) }.filter { ymOf(it.period).isBefore(m) }.sortedBy { it.date }
}

/** Değişken faturada önerilen tutar: sabitse sabit, değilse son ödeme */
fun AppState.suggest(b: Bill): Double? = when {
    b.fixed -> b.amount
    // internetten yeni sorgulanmış borç varsa o
    b.currency == "TRY" && b.owed != null && b.owed > 0 && System.currentTimeMillis() - b.owedAt < 40L * 86_400_000 -> b.owed
    else -> payments.filter { it.billId == b.id }.maxByOrNull { it.period }?.amount ?: b.amount
}

fun AppState.paidSum(k: String) = payments.filter { it.period == k }.sumOf { it.inTry() }
fun AppState.monthTotal(k: String): Double = monthItems(k).sumOf { d -> paymentsOf(d.bill.id, k).sumOf { it.inTry() }.takeIf { isPaid(d.bill.id, k) } ?: (suggest(d.bill)?.let { d.bill.inTry(it) } ?: 0.0) }

fun ruleTxt(r: Rule): String = when {
    r.d < 0 -> "${abs(r.d)} gün önce"
    r.d == 0 -> "Son gün"
    else -> "${r.d} gün sonra"
} + ", " + r.t

fun hm(t: String): LocalTime = runCatching { LocalTime.parse(t) }.getOrDefault(LocalTime.of(18, 0))

/* ---------- hatırlatmalar ---------- */
data class Ping(val at: LocalDateTime, val key: String, val due: Due, val kind: String) // kind: before | today | late

/** Gelecek ve geçmiş (bugüne kadar) bütün hatırlatma anları */
fun AppState.pings(now: LocalDateTime = LocalDateTime.now()): List<Ping> {
    val out = mutableListOf<Ping>()
    bills.filter { !it.archived && !it.remind.off }.forEach { b ->
        val d = nextOpen(b) ?: return@forEach
        b.remind.rules.forEach { r ->
            val at = d.date.plusDays(r.d.toLong()).atTime(hm(r.t))
            out += Ping(at, "${b.id}|${d.period}|${r.d}", d, if (r.d < 0) "before" else if (r.d == 0) "today" else "late")
        }
        // son gün geçtiyse ödeyene kadar her gün
        if (b.remind.daily) {
            val t = hm(b.remind.rules.maxByOrNull { it.d }?.t ?: "18:00")
            var day = d.date.plusDays(1)
            val last = now.toLocalDate().plusDays(1)
            while (!day.isAfter(last)) {
                out += Ping(day.atTime(t), "${b.id}|${d.period}|L$day", d, "late")
                day = day.plusDays(1)
            }
        }
    }
    return out.sortedBy { it.at }
}
