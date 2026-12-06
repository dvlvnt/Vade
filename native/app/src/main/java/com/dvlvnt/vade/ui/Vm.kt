package com.dvlvnt.vade.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.dvlvnt.vade.data.AppState
import com.dvlvnt.vade.data.Payment
import com.dvlvnt.vade.data.Store
import com.dvlvnt.vade.data.newId
import com.dvlvnt.vade.data.ym
import com.dvlvnt.vade.work.Reminders
import com.dvlvnt.vade.work.Widget
import java.io.File
import kotlinx.coroutines.launch

sealed interface Scr {
    data object Home : Scr
    data class BillS(val id: String) : Scr
    data object Stats : Scr
    data object Settings : Scr
}

sealed interface Sheet {
    data class Edit(val id: String?) : Sheet
    data class Pay(val billId: String, val period: String, val payId: String? = null) : Sheet
    data object PickDue : Sheet
    data class Photo(val file: String) : Sheet
}

class Vm(app: Application) : AndroidViewModel(app) {
    private val store = Store.get(app)
    var s by mutableStateOf(store.load()); private set
    val stack = mutableStateListOf<Scr>(Scr.Home)
    var sheet by mutableStateOf<Sheet?>(null)
    var month by mutableStateOf(ym())
    var view by mutableStateOf("fis") // fis | list
    var locked by mutableStateOf(s.lock)
    var hiddenAt = 0L
    var askNotif by mutableStateOf(false)
    var printed by mutableStateOf<String?>(null) // az önce ödenen: damga animasyonu
    var querying by mutableStateOf<List<String>?>(null) // internetten sorgulanacak faturalar

    /** Sorgu sonucunu faturaya yazar */
    fun saveQuery(id: String, total: Double, due: java.time.LocalDate?) {
        update { st -> st.copy(bills = st.bills.map { if (it.id == id) it.copy(owed = total, owedDue = due?.toString(), owedAt = System.currentTimeMillis()) else it }) }
    }

    data class Snack(val msg: String, val action: String? = null, val undo: (() -> Unit)? = null, val id: Long = System.nanoTime())
    var snack by mutableStateOf<Snack?>(null)

    var auth: ((() -> Unit) -> Unit)? = null
    var bioError: () -> String? = { null }

    init {
        Reminders.channel(app); Reminders.ensureWorker(app); Reminders.run(app)
        com.dvlvnt.vade.data.Fx.init(app)
        kotlinx.coroutines.MainScope().launch { com.dvlvnt.vade.data.Fx.refresh() }
    }

    val top: Scr get() = stack.last()
    fun go(x: Scr) { stack.add(x) }
    fun back(): Boolean {
        if (sheet != null) { sheet = null; return true }
        if (stack.size > 1) { stack.removeAt(stack.lastIndex); return true }
        if (month != ym()) { month = ym(); return true }
        return false
    }
    fun say(t: String) { snack = Snack(t) }

    fun update(fn: (AppState) -> AppState) {
        s = fn(s); store.save(s)
        val ctx = getApplication<Application>()
        runCatching { Reminders.run(ctx) }
        runCatching { Widget.push(ctx) }
    }

    fun remove(msg: String, fn: (AppState) -> AppState) {
        val before = s
        update(fn)
        snack = Snack(msg, "Geri al", { update { before } })
    }

    fun pay(p: Payment) {
        update { st -> st.copy(payments = st.payments.filter { it.id != p.id } + p) }
        Reminders.cancel(getApplication(), p.billId, p.period)
        printed = p.billId + "|" + p.period
    }

    /* ---------- dekont fotoğrafı ---------- */
    private fun dir() = File(getApplication<Application>().filesDir, "receipts").apply { mkdirs() }
    fun photoFile(name: String) = File(dir(), name)

    /** Seçilen resmi küçültüp uygulamanın içine kopyalar, dosya adını döner */
    fun savePhoto(uri: Uri): String? = runCatching {
        val cr = getApplication<Application>().contentResolver
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, o) }
        var sample = 1
        while (o.outWidth / sample > 2000 || o.outHeight / sample > 2000) sample *= 2
        val bmp = cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }!!
        val name = "r_${newId()}.jpg"
        photoFile(name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        name
    }.getOrNull()

    /* ---------- yedek ---------- */
    fun backupText(pass: String?) = store.backupText(s, pass)
    fun isLocked(text: String) = store.isLocked(text)
    /** 0 tamam, 1 şifre gerekli/yanlış, 2 Vade yedeği değil */
    fun importBackup(text: String, pass: String?): Int {
        val r = store.parseBackup(text, pass) ?: return if (store.isLocked(text)) 1 else 2
        update { it.copy(bills = r.first, payments = r.second) }
        return 0
    }
}
