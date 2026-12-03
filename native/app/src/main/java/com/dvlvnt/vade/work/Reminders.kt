package com.dvlvnt.vade.work

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dvlvnt.vade.MainActivity
import com.dvlvnt.vade.R
import com.dvlvnt.vade.data.AppState
import com.dvlvnt.vade.data.Ping
import com.dvlvnt.vade.data.Store
import com.dvlvnt.vade.data.dayTxt
import com.dvlvnt.vade.data.money
import com.dvlvnt.vade.data.pings
import com.dvlvnt.vade.data.suggest
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/** Hatırlatmalar: bir sonraki hatırlatma anına alarm kurulur, zamanı gelenler bildirilir */
object Reminders {
    const val CH = "vade-hatirlat"

    fun channel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CH, "Fatura hatırlatmaları", NotificationManager.IMPORTANCE_HIGH).apply { description = "Yaklaşan, bugün son günü olan ve geciken faturalar" })
    }

    /** Zamanı gelenleri bildir, sonrakine alarm kur */
    fun run(ctx: Context) {
        val store = Store.get(ctx)
        val s = store.load()
        val now = LocalDateTime.now()
        val all = s.pings(now)
        val sent = store.sent()
        val due = all.filter { !it.at.isAfter(now) && it.key !in sent }
        // 36 saatten eski olanlar sessizce geçilir (telefon uzun süre kapalı kaldıysa bildirim yağmuru olmasın)
        val fresh = due.filter { ChronoUnit.HOURS.between(it.at, now) < 36 }
        // aynı fatura için yalnızca en yenisi
        fresh.groupBy { it.due.bill.id }.values.map { l -> l.maxBy { it.at } }.forEach { show(ctx, s, it) }
        if (due.isNotEmpty()) store.markSent(due.map { it.key })
        val next = all.firstOrNull { it.at.isAfter(now) && it.key !in sent }
        schedule(ctx, next?.at)
    }

    private fun schedule(ctx: Context, at: LocalDateTime?) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, PingReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pi)
        if (at == null) return
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    private fun show(ctx: Context, s: AppState, p: Ping) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        channel(ctx)
        val b = p.due.bill
        val amt = s.suggest(b)?.let { (if (b.fixed) "" else "yaklaşık ") + money(it, b.currency) }
        val days = p.due.days
        val (title, body) = when {
            days > 0 -> "${b.name} faturası yaklaşıyor" to "Son gün ${dayTxt(p.due.date)}, $days gün kaldı" + (amt?.let { ". Tutar $it" } ?: "")
            days == 0L -> "Bugün son gün: ${b.name}" to "Son ödeme bugün" + (amt?.let { ". Tutar $it" } ?: "") + ". Ödeyince uygulamaya işle."
            else -> "${b.name} ödendi mi?" to "Son gün ${dayTxt(p.due.date)}'ydı (${-days} gün geçti). Ödediysen tutarı gir."
        }
        val id = (b.id + p.due.period).hashCode() and 0x7FFFFFFF
        val open = PendingIntent.getActivity(ctx, id, Intent(ctx, MainActivity::class.java).putExtra("bill", b.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val pay = PendingIntent.getActivity(ctx, id + 1, Intent(ctx, MainActivity::class.java).putExtra("pay", b.id).putExtra("period", p.due.period).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(R.drawable.ic_stat_vade)
            .setColor(0xFF2B2FE0.toInt())
            .setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open).setAutoCancel(true)
            .addAction(0, "Ödedim", pay)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_stat_vade).setContentTitle(title).setContentText("Ayrıntı için kilidi aç").build())
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }

    fun cancel(ctx: Context, billId: String, period: String) {
        NotificationManagerCompat.from(ctx).cancel((billId + period).hashCode() and 0x7FFFFFFF)
    }

    fun ensureWorker(ctx: Context) {
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("vade-check", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<CheckWorker>(1, TimeUnit.HOURS).build())
    }
}

class PingReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) { Reminders.run(ctx); Widget.push(ctx) }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) { Reminders.run(ctx); Reminders.ensureWorker(ctx); Widget.push(ctx) }
}

/** Yedek kontrol: alarm kaçarsa saatte bir */
class CheckWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result { Reminders.run(applicationContext); Widget.push(applicationContext); return Result.success() }
}
