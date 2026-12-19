package com.daftari.app.prayer

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.data.Prefs

class NextPrayerWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) { refresh(ctx) }
    companion object {
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx) ?: return
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, NextPrayerWidget::class.java)) ?: return
            if (ids.isEmpty()) return
            val prefs = Prefs(ctx)
            val views = RemoteViews(ctx.packageName, R.layout.widget_next_prayer)
            // ١٤ ديسمبر ٢٠٢٦: بلا مدينة المواقيت بتتحسب على إحداثيات القاهرة، فالودجت ما يعرضش
            // وقتًا غلط. نفس نص شاشة المواقيت: «حدد مدينتك».
            if (!prefs.locationSet) {
                views.setTextViewText(R.id.tvWidgetNext, "حدد مدينتك")
                views.setTextViewText(R.id.tvWidgetCount, "")
                views.setOnClickPendingIntent(R.id.tvWidgetNext, PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                ids.forEach { mgr.updateAppWidget(it, views) }
                return
            }
            val next = PrayerEngine.nextPrayer(prefs)
            if (next == null) {
                views.setTextViewText(R.id.tvWidgetNext, "دفتري")
                views.setTextViewText(R.id.tvWidgetCount, "")
            } else {
                val cal = java.util.Calendar.getInstance(); cal.time = next.second
                val t = com.daftari.app.U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE)))
                views.setTextViewText(R.id.tvWidgetNext, "الصلاة القادمة: " + next.first + " " + t)
                val diffMin = ((next.second.time - System.currentTimeMillis()) / 60000).toInt()
                // ١٥ ديسمبر ٢٠٢٦: «بعد 1 ساعة و 5 دقيقة» غلط. العدد بيتطابق مع المعدود:
                // ١ مفرد · ٢ مثنى مجرور (بعد «بعد») · ٣–١٠ جمع · ١١+ مفرد منصوب.
                val hh = diffMin / 60
                val mm = diffMin % 60
                val parts = ArrayList<String>()
                if (hh > 0) parts.add(when {
                    hh == 1 -> "ساعة"; hh == 2 -> "ساعتين"; hh in 3..10 -> "$hh ساعات"; else -> "$hh ساعة" })
                if (mm > 0) parts.add(when {
                    mm == 1 -> "دقيقة"; mm == 2 -> "دقيقتين"; mm in 3..10 -> "$mm دقائق"; else -> "$mm دقيقة" })
                views.setTextViewText(R.id.tvWidgetCount, if (parts.isEmpty()) "الآن" else "بعد " + parts.joinToString(" و"))
            }
            views.setOnClickPendingIntent(R.id.tvWidgetNext, PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            ids.forEach { mgr.updateAppWidget(it, views) }
        }
    }
}
