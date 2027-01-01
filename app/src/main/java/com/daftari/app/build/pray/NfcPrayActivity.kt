package com.daftari.app.build.pray

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate

/**
 * ITM-0199 — وسم NFC على سجادة الصلاة: لمسه يسجل الصلاة ويفتح وضع الخشوع.
 *
 * هذه الشاشة بتستقبل `daftari://pray?salah=<اسم الصلاة>` من وسم NDEF، وبتسجّل الصلاة في
 * دفتر الصلوات بوقتها، وبتدّي زر يفتح وضع الخشوع.
 *
 * **المسار من الوسم:** الـActivity متعرّفة في المانيفست بإذن NFC و`intent-filter` للـ
 * `NDEF_DISCOVERED` على `daftari://pray` — فالوسم بيفتحها على طول. لو الوسم اتكتب من
 * أداة بره بنفس الـURI، نفس المسار بيشتغل.
 *
 * **اللي ما بتعملهوش:** كتابة الوسم نفسه. كتابة NDEF محتاجة `NfcAdapter.enableReaderMode`
 * من Activity في المقدمة، وتطبيق الكتابة (أو أمر كتابة) بيتعمل من أي أداة NFC على الجهاز.
 */
class NfcPrayActivity : AppCompatActivity() {

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val prayer = prayerFrom(intent?.data?.toString() ?: intent?.getStringExtra(EXTRA_SALAH))
        val sc = B2.screen(this, "وسم السجادة", if (prayer == null) "مفيش صلاة في الوسم" else "اتسجّلت صلاة " + prayer)
        val col = sc.col
        if (prayer != null) {
            PK.addRow(this, "log", org.json.JSONObject()
                .put("d", LocalDate.now().toString())
                .put("p", prayer)
                .put("t", System.currentTimeMillis())
                .put("src", "nfc"))
            col.addView(B2.card(this, 12, 14, 14).also { c ->
                c.addView(B2.t(this, "✓ " + prayer, 26f, B2.INK, bold = true, center = true).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                c.addView(B2.t(this, "اتسجّلت بوقتها من اللمسة", 11.5f, B2.MUTED, center = true).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
            })
        } else {
            col.addView(B2.card(this, 12, 12, 14).also { c ->
                c.addView(B2.t(this, "الوسم غير مقروء", 15f, B2.INK, bold = true))
                c.addView(B2.t(this, "المحتوى المتوقع: " + PREFIX + "الفجر (أو الظهر/العصر/المغرب/العشاء).", 11.5f, B2.MUTED))
            })
        }
        col.addView(B2.button(this, "افتح وضع الخشوع") {
            try {
                startActivity(Intent(this, com.daftari.app.MainActivity::class.java).putExtra("tab", "khushu"))
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        })
        col.addView(B2.button(this, "افتح دفتري", primary = false) {
            try { startActivity(Intent(this, com.daftari.app.MainActivity::class.java)) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        })
        col.addView(B2.t(this, "الزر بيفتح وضع الخشوع جوّه التطبيق. الوسم نفسه بيتكتب بأي أداة NFC على الجهاز.", 10.5f, B2.MUTED))
        setContentView(sc.root)
    }

    private fun prayerFrom(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val v = raw.substringAfter("salah=", "").ifBlank { raw.substringAfterLast("/") }
        return PK.FIVE.firstOrNull { v.contains(it) }
    }

    companion object {
        const val PREFIX = "daftari://pray?salah="
        const val EXTRA_SALAH = "salah"
    }
}
