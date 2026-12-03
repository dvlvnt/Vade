package com.dvlvnt.vade.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant

val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true; isLenient = true; explicitNulls = false }

/** Durum telefonda Android donanım anahtarıyla şifreli saklanır */
class Store(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("vade", Context.MODE_PRIVATE)

    fun load(): AppState {
        val raw = sp.getString(KEY, null) ?: return AppState()
        val plain = runCatching { Crypto.dec(raw) }.getOrNull() ?: return AppState()
        return runCatching { JSON.decodeFromString(AppState.serializer(), plain) }.getOrDefault(AppState())
    }

    fun save(s: AppState) { sp.edit().putString(KEY, Crypto.enc(JSON.encodeToString(AppState.serializer(), s))).apply() }

    /* gönderilmiş hatırlatmalar */
    fun sent(): Set<String> = sp.getStringSet("sent", emptySet()) ?: emptySet()
    fun markSent(keys: Collection<String>) {
        val all = (sent() + keys).toList().takeLast(600).toSet()
        sp.edit().putStringSet("sent", all).apply()
    }

    fun backupText(s: AppState, pass: String?): String {
        val inner = buildJsonObject {
            put("app", "vade"); put("v", 2); put("at", Instant.now().toString())
            put("bills", JSON.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(Bill.serializer()), s.bills))
            put("payments", JSON.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(Payment.serializer()), s.payments))
        }.toString()
        if (pass.isNullOrEmpty()) return inner
        val (salt, iv, ct) = Crypto.lock(inner, pass)
        return buildJsonObject {
            put("app", "vade"); put("v", 3); put("at", Instant.now().toString())
            put("enc", buildJsonObject { put("salt", salt); put("iv", iv); put("ct", ct) })
        }.toString()
    }

    fun isLocked(text: String) = runCatching { JSON.parseToJsonElement(text).jsonObject["enc"] is JsonObject }.getOrDefault(false)

    /** Eski Vade'nin ya da bu sürümün yedeği → (faturalar, ödemeler). Şifre yanlışsa null */
    fun parseBackup(text0: String, pass: String?): Pair<List<Bill>, List<Payment>>? = runCatching {
        var o = JSON.parseToJsonElement(text0).jsonObject
        (o["enc"] as? JsonObject)?.let { e ->
            val plain = Crypto.unlock(e["salt"]!!.jsonPrimitive.content, e["iv"]!!.jsonPrimitive.content, e["ct"]!!.jsonPrimitive.content, pass ?: return null) ?: return null
            o = JSON.parseToJsonElement(plain).jsonObject
        }
        val b = o["bills"] as? JsonArray ?: return null
        val p = o["payments"] as? JsonArray ?: JsonArray(emptyList())
        val bills = b.mapNotNull { runCatching { JSON.decodeFromJsonElement(Bill.serializer(), it) }.getOrNull() }
        val pays = p.mapNotNull { runCatching { JSON.decodeFromJsonElement(Payment.serializer(), it) }.getOrNull() }
        bills to pays
    }.getOrNull()

    companion object {
        const val KEY = "vade.v1"
        @Volatile private var inst: Store? = null
        fun get(ctx: Context): Store = inst ?: synchronized(this) { inst ?: Store(ctx).also { inst = it } }
    }
}
