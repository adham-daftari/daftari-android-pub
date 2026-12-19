package com.daftari.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import java.util.Locale

/**
 * موقع الجهاز لما المستخدم يسمح بيه. لو مفيش إذن أو مفيش قراءة، بنرجع لموقع محفوظ (القاهرة افتراضيًا).
 * مش بنسأل الشبكة ولا بنرفع حاجة لأي مكان — القراءة من الجهاز وبس.
 */
object DeviceLocation {

    fun granted(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** آخر قراءة معروفة من الجهاز، أو null لو مفيش إذن/قراءة. */
    fun lastFix(ctx: Context): Pair<Double, Double>? {
        if (!granted(ctx)) return null
        return try {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            var best: android.location.Location? = null
            for (p in providers) {
                val l = try { lm.getLastKnownLocation(p) } catch (e: Throwable) { null } ?: continue
                if (best == null || l.time > best!!.time) best = l
            }
            best?.let { it.latitude to it.longitude }
        } catch (e: Throwable) { null }
    }

    /** يحدّث الموقع المحفوظ من قراءة الجهاز. بيرجع true لو اتغيّر حاجة. */
    fun applyFix(ctx: Context, prefs: Prefs): Boolean {
        val fix = lastFix(ctx) ?: return false
        val changed = Math.abs(prefs.lat - fix.first) > 0.01 || Math.abs(prefs.lon - fix.second) > 0.01
        prefs.lat = fix.first
        prefs.lon = fix.second
        // ١٩ ديسمبر ٢٠٢٦ — نفس القاعدة: إحداثيات بلا اسم = «موقع مخصص»، مش اسم مدينة قديم.
        prefs.cityName = "موقع مخصص"
        // ١٥ ديسمبر ٢٠٢٦: الإحداثيات والمنطقة الزمنية لازم يتغيّروا مع بعض. قبل كده الإحداثيات
        // كانت بتتحدّث والمنطقة تفضل زي ما هي، فمواقيت أتلانتا تتعرض بساعة القاهرة (فجر ١٢:٥٨).
        // المصدر هنا الجهاز نفسه، فأقرب إشارة للمنطقة هي منطقة الجهاز → نفضّي cityTz.
        prefs.cityTz = ""
        val name = cityName(ctx, fix.first, fix.second)
        if (name != null) prefs.cityName = name else if (changed) prefs.cityName = "موقعك الحالي"
        prefs.locationSet = true
        return true
    }

    /** اسم أقرب مدينة من الجهاز نفسه (Geocoder). ممكن يرجع null لو الجهاز مش عنده خدمة أسماء. */
    fun cityName(ctx: Context, lat: Double, lon: Double): String? = try {
        @Suppress("DEPRECATION")
        val list = Geocoder(ctx, Locale("ar")).getFromLocation(lat, lon, 1)
        val a = list?.firstOrNull()?.locality ?: list?.firstOrNull()?.subAdminArea
        if (a.isNullOrBlank()) null else a
    } catch (e: Throwable) { null }
}
