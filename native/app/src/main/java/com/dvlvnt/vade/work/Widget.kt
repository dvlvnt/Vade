package com.dvlvnt.vade.work

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.dvlvnt.vade.MainActivity
import com.dvlvnt.vade.R
import com.dvlvnt.vade.data.Store
import com.dvlvnt.vade.data.dayTxt
import com.dvlvnt.vade.data.money
import com.dvlvnt.vade.data.nextOpen
import com.dvlvnt.vade.data.suggest

/** Ana ekran: yaklaşan ve geciken faturalar, fiş görünümünde */
object Widget {
    fun push(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        val ids = m.getAppWidgetIds(ComponentName(ctx, VadeWidget::class.java))
        if (ids.isNotEmpty()) VadeWidget().onUpdate(ctx, m, ids)
    }
}

class VadeWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        val s = Store.get(ctx).load()
        val list = s.bills.filter { !it.archived }.mapNotNull { s.nextOpen(it) }.sortedBy { it.date }.take(5)
        ids.forEach { id ->
            val v = RemoteViews(ctx.packageName, R.layout.w_vade)
            v.removeAllViews(R.id.rows)
            if (list.isEmpty()) {
                val r = RemoteViews(ctx.packageName, R.layout.w_row)
                r.setTextViewText(R.id.name, if (s.bills.isEmpty()) "Fatura ekle" else "Hepsi ödendi")
                r.setTextViewText(R.id.when_, ""); r.setTextViewText(R.id.amt, "")
                v.addView(R.id.rows, r)
            }
            list.forEach { d ->
                val r = RemoteViews(ctx.packageName, R.layout.w_row)
                r.setTextViewText(R.id.name, d.bill.name)
                val days = d.days
                r.setTextViewText(R.id.when_, when { days < 0 -> "${-days} gün gecikti"; days == 0L -> "bugün"; days == 1L -> "yarın"; else -> "${dayTxt(d.date)} · $days gün" })
                r.setTextColor(R.id.when_, if (days < 0) 0xFFE5322D.toInt() else if (days <= 2) 0xFF1B2230.toInt() else 0xFF6A7384.toInt())
                r.setTextViewText(R.id.amt, s.suggest(d.bill)?.let { money(it, d.bill.currency, 0) } ?: "")
                v.addView(R.id.rows, r)
            }
            val pi = PendingIntent.getActivity(ctx, 77, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            v.setOnClickPendingIntent(R.id.root, pi)
            m.updateAppWidget(id, v)
        }
    }
}
