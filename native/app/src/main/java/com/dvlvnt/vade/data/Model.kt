package com.dvlvnt.vade.data

import kotlinx.serialization.Serializable

// Eski Vade (web) kaydıyla uyumlu alan adları: yedek doğrudan içe alınır

@Serializable
data class Rule(val d: Int = 0, val t: String = "18:00") // d: son güne göre gün (−3: üç gün önce, 0: son gün, 2: iki gün sonra)

@Serializable
data class Remind(val rules: List<Rule> = listOf(Rule(-3, "18:00"), Rule(0, "18:00")), val daily: Boolean = true, val off: Boolean = false)

@Serializable
data class Bill(
    val id: String,
    val cat: String = "diger",
    val name: String = "Fatura",
    val currency: String = "TRY",
    val dueDay: Int = 15,
    val every: Int = 1,              // kaç ayda bir: 1, 3, 6, 12 ya da özel
    val start: String? = null,       // ilk dönem "YYYY-MM"
    val created: Long = 0,
    val fixed: Boolean = false,      // tutar sabit mi
    val amount: Double? = null,      // sabit tutar
    val remind: Remind = Remind(),
    val note: String? = null,
    val archived: Boolean = false,
    // internetten borç sorgulama (odeme.com.tr): kurum sayfası, kurum adı, abone/sözleşme no
    val qPath: String? = null,
    val qName: String? = null,
    val qNo: String? = null,
    // son sorgunun sonucu
    val owed: Double? = null,
    val owedDue: String? = null,
    val owedAt: Long = 0,
)

@Serializable
data class Payment(
    val id: String,
    val billId: String,
    val period: String,              // "YYYY-MM"
    val date: String,                // ödeme günü
    val amount: Double = 0.0,
    val currency: String = "TRY",
    val note: String? = null,
    val ts: Long = 0,
    val photo: String? = null,       // dekont dosya adı
    val tryAmt: Double? = null,      // döviz ödemede o günün kuruyla TL karşılığı
)

@Serializable
data class AppState(
    val bills: List<Bill> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val lock: Boolean = false,
    val lockAfter: Int = 60,
    val hide: Boolean = false,
    val secure: Boolean = false,
    val haptic: Boolean = true,
)

fun newId(): String = (1..8).map { "abcdefghijklmnopqrstuvwxyz0123456789".random() }.joinToString("")

/** Kategoriler: eski Vade ile aynı kimlikler */
data class Cat(val id: String, val name: String, val color: Long)

val CATS = listOf(
    Cat("elektrik", "Elektrik", 0xFFFFC531), Cat("su", "Su", 0xFF3CC4E8), Cat("dogalgaz", "Doğalgaz", 0xFFFF7A3D),
    Cat("internet", "İnternet", 0xFF2FD8B4), Cat("telefon", "Telefon", 0xFF5C8DFF), Cat("kira", "Kira", 0xFF9B7BFF),
    Cat("aidat", "Aidat", 0xFFB0A3FF), Cat("kart", "Kredi kartı", 0xFFFF5C8A), Cat("kredi", "Kredi", 0xFFA5E05A),
    Cat("sigorta", "Sigorta", 0xFFE8A0FF), Cat("vergi", "Vergi", 0xFFFF9E9E), Cat("abonelik", "Abonelik", 0xFF7FD1FF),
    Cat("diger", "Diğer", 0xFFC9D3CE),
)
fun catOf(id: String) = CATS.find { it.id == id } ?: CATS.last()
