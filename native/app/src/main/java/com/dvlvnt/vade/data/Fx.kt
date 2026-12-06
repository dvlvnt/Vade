package com.dvlvnt.vade.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * Döviz kurları: 1 birim yabancı para kaç TL. Avrupa Merkez Bankası günlük kurları (anahtar gerekmez).
 * Son alınan kur telefonda saklanır; internet yoksa onu kullanır.
 */
object Fx {
    val CURS = listOf("TRY", "EUR", "USD", "PLN")
    var rates by mutableStateOf<Map<String, Double>>(emptyMap()); private set
    var at by mutableStateOf(0L); private set
    private var sp: SharedPreferences? = null

    fun init(c: Context) {
        if (sp != null) return
        sp = c.applicationContext.getSharedPreferences("fx", Context.MODE_PRIVATE)
        val p = sp!!
        rates = CURS.drop(1).mapNotNull { k -> p.getFloat(k, 0f).takeIf { it > 0 }?.let { k to it.toDouble() } }.toMap()
        at = p.getLong("at", 0)
    }

    /** 1 birim → TL. TL için 1. Kur yoksa null. */
    fun rate(cur: String): Double? = if (cur == "TRY") 1.0 else rates[cur]
    fun toTry(v: Double, cur: String): Double? = rate(cur)?.let { v * it }

    suspend fun refresh(force: Boolean = false) = withContext(Dispatchers.IO) {
        if (!force && System.currentTimeMillis() - at < 4 * 3600_000L && rates.size == 3) return@withContext
        val got = runCatching { frankfurter("https://api.frankfurter.dev/v1/latest?base=EUR&symbols=TRY,USD,PLN") }.getOrNull()
            ?: runCatching { frankfurter("https://api.frankfurter.app/latest?from=EUR&to=TRY,USD,PLN") }.getOrNull()
            ?: runCatching { erApi() }.getOrNull()
            ?: return@withContext
        rates = got; at = System.currentTimeMillis()
        sp?.edit()?.apply { got.forEach { (k, v) -> putFloat(k, v.toFloat()) }; putLong("at", at) }?.apply()
    }

    private fun get(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "Vade")
        return c.inputStream.bufferedReader().use { it.readText() }.also { c.disconnect() }
    }

    /** EUR tabanlı kurdan TL karşılıkları */
    private fun fromEur(tryPerEur: Double, usdPerEur: Double, plnPerEur: Double) =
        mapOf("EUR" to tryPerEur, "USD" to tryPerEur / usdPerEur, "PLN" to tryPerEur / plnPerEur)

    private fun frankfurter(u: String): Map<String, Double> {
        val r = JSON.parseToJsonElement(get(u)).jsonObject["rates"]!!.jsonObject
        return fromEur(r["TRY"]!!.jsonPrimitive.doubleOrNull!!, r["USD"]!!.jsonPrimitive.doubleOrNull!!, r["PLN"]!!.jsonPrimitive.doubleOrNull!!)
    }

    private fun erApi(): Map<String, Double> {
        val r = JSON.parseToJsonElement(get("https://open.er-api.com/v6/latest/EUR")).jsonObject["rates"]!!.jsonObject
        return fromEur(r["TRY"]!!.jsonPrimitive.doubleOrNull!!, r["USD"]!!.jsonPrimitive.doubleOrNull!!, r["PLN"]!!.jsonPrimitive.doubleOrNull!!)
    }
}

/** Ödemenin TL karşılığı: ödendiği günün kuru (kayıtlıysa), yoksa bugünkü */
fun Payment.inTry(): Double = if (currency == "TRY") amount else tryAmt ?: Fx.toTry(amount, currency) ?: amount
/** Bir faturanın tutarının bugünkü TL karşılığı */
fun Bill.inTry(v: Double): Double = Fx.toTry(v, currency) ?: v
