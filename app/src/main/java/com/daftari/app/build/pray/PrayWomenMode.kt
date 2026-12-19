package com.daftari.app.build.pray

import android.app.KeyguardManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * خزنة السجل الخاص: تشفير AES-GCM بمفتاح في AndroidKeyStore (مفيش مفتاح مكتوب في الكود
 * ولا في الإعدادات، ومفيش إذن إضافي مطلوب). اللي بيتخزّن مشفّر: تواريخ البدء والأيام المحددة.
 *
 * **اللي بيتخزّن غير مشفّر — وبصراحة:** قائمة أيام الإيقاف (`pausedays`) كتواريخ ISO بس،
 * لأن دفتر الصلوات لازم يقراها عشان ما يحسبش اليوم فائتة. التواريخ لوحدها مالهاش معنى
 * ظاهر، لكن اللي عنده الجهاز ويقارنها بالتقويم يقدر يستنتج. ده حد الخصوصية الحالي.
 */
object PrayVault {
    private const val ALIAS = "pray_vault_v1"

    private fun key(): javax.crypto.SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore")
        ks.load(null)
        val e = ks.getEntry(ALIAS, null)
        if (e is java.security.KeyStore.SecretKeyEntry) return e.secretKey
        val kg = javax.crypto.KeyGenerator.getInstance("AES", "AndroidKeyStore")
        kg.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return kg.generateKey()
    }

    fun seal(plain: String): String? = try {
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        c.init(javax.crypto.Cipher.ENCRYPT_MODE, key())
        android.util.Base64.encodeToString(c.iv, android.util.Base64.NO_WRAP) + ":" +
            android.util.Base64.encodeToString(c.doFinal(plain.toByteArray(Charsets.UTF_8)), android.util.Base64.NO_WRAP)
    } catch (e: Throwable) { CrashGuard.log(e); null }

    fun open(blob: String): String? = try {
        val parts = blob.split(":")
        if (parts.size != 2) null else {
            val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            c.init(
                javax.crypto.Cipher.DECRYPT_MODE, key(),
                javax.crypto.spec.GCMParameterSpec(128, android.util.Base64.decode(parts[0], android.util.Base64.NO_WRAP))
            )
            String(c.doFinal(android.util.Base64.decode(parts[1], android.util.Base64.NO_WRAP)), Charsets.UTF_8)
        }
    } catch (e: Throwable) { CrashGuard.log(e); null }
}

/**
 * ITM-0393 — السجل الخاص (وضع المرأة).
 *
 * **اسم الشاشة محايد عن قصد** («السجل»)، وبتتفتح بقفل الجهاز، ومحتواها مشفّر.
 * بتوقف تتبّع الصلاة والصيام تلقائيًا في الأيام اللي المستخدم بيحددها (الدفتر بيتخطاها
 * فما بتحسبش فائتة)، وبتعدّ أيام القضاء اللي بتترتب على الأيام دي كأيام صيام.
 *
 * **ما فيها أي حكم شرعي من عندنا:** قسم الأحكام بيقول «محتاج مصدر» صريح، لأن مسائل
 * الحيض والصلاة والصيام مسائل تحتاج مصدرًا معتمدًا، والفراغ أهون من الاختراع.
 */
class PrayWomenMode : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var unlocked = false
    private var data = JSONObject()
    private var credCb: (() -> Unit)? = null

    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) { unlocked = true; load(); build() }
        else Toast.makeText(requireContext(), "مفتوحش", Toast.LENGTH_SHORT).show()
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "السجل", "بيانات محفوظة ومشفّرة على جهازك")
        col = sc.col
        if (unlocked) { load(); build() } else { askUnlock() }
        return sc.root
    }

    private fun askUnlock() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "السجل", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "بيانات محفوظة ومشفّرة على جهازك", 11f, B2.SUB, center = true))
        val card = B2.card(ctx, 12, 16, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "الشاشة دي مقفولة", 15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "بتتفتح بقفل جهازك (بصمة أو نمط أو رقم). المحتوى مشفّر بمفتاح في خزنة أندرويد، ومش بيتزامن ولا بيتبعت لأي مكان.", 11.5f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.button(ctx, "افتح") { unlock() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 12)
            }
        })
        val km = ctx.getSystemService(KeyguardManager::class.java)
        if (km == null || !km.isDeviceSecure) {
            card.addView(B2.t(ctx, "جهازك بلا قفل شاشة — فعّل قفل من إعدادات الهاتف، وإلا الخصوصية دي على ضمانة إن الجهاز في إيدك.", 10.5f, 0xFF9B2C2C.toInt(), center = true).apply {
                setPadding(0, B2.dp(ctx, 8), 0, 0)
            })
        }
    }

    private fun unlock() {
        val ctx = ctx0
        val km = ctx.getSystemService(KeyguardManager::class.java)
        if (km == null || !km.isDeviceSecure) { unlocked = true; load(); build(); return }
        @Suppress("DEPRECATION")
        val i = km.createConfirmDeviceCredentialIntent("السجل", "تحقق للفتح")
        if (i == null) { unlocked = true; load(); build(); return }
        credCb = { unlocked = true; load(); build() }
        try { launcher.launch(i) } catch (e: Throwable) { CrashGuard.log(e); unlocked = true; load(); build() }
    }

    private fun load() {
        val raw = PK.s(ctx0, "vault", "")
        data = if (raw.isBlank()) JSONObject() else (PrayVault.open(raw)?.let {
            try { JSONObject(it) } catch (e: Throwable) { JSONObject() }
        } ?: JSONObject())
    }

    private fun persist() {
        val blob = PrayVault.seal(data.toString())
        if (blob == null) {
            Toast.makeText(ctx0, "تعذّر التشفير — البيانات ما اتكتبتش", Toast.LENGTH_LONG).show()
            return
        }
        PK.set(ctx0, "vault", blob)
        syncPaused()
    }

    /** الأيام المحددة بتتنسخ لتواريخ إيقاف في دفتر الصلوات، فما بتتحسبش فائتة. */
    private fun syncPaused() {
        val marked = data.optJSONArray("marked") ?: JSONArray()
        val old = PK.rows(ctx0, "pausedays").filter { it.optString("why") != "private" }
        val list = ArrayList<JSONObject>(old)
        for (i in 0 until marked.length()) {
            val d = marked.optString(i)
            if (d.isNotBlank()) list.add(JSONObject().put("id", "v" + d).put("from", d).put("to", d).put("why", "private"))
        }
        PK.saveRows(ctx0, "pausedays", list)
    }

    private fun days(): MutableList<String> {
        val out = ArrayList<String>()
        val a = data.optJSONArray("marked") ?: return out
        for (i in 0 until a.length()) out.add(a.optString(i))
        return out
    }

    private fun saveDays(l: List<String>) {
        val a = JSONArray()
        l.distinct().sorted().forEach { a.put(it) }
        data.put("marked", a)
        persist()
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "السجل", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "بيانات محفوظة ومشفّرة على جهازك", 11f, B2.SUB, center = true))

        val marked = days()
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "أيام موقوفة مسجّلة", 12f, B2.MUTED))
        card.addView(B2.t(ctx, PK.n(ctx, marked.size), 30f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "الدفتر بيتخطى الأيام دي: مش بتتحسب فائتة ولا بتكسر السلسلة.", 11f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

        col.addView(B2.section(ctx, "تسجيل الأيام"))
        val tCard = B2.card(ctx, 12, 8, 14)
        col.addView(tCard)
        val today = LocalDate.now()
        for (off in 0..13) {
            val d = today.minusDays(off.toLong())
            val on = d.toString() in marked
            val r = B2.row(ctx, GlyphKind.CHECK, com.daftari.app.U.weekday(d) + " " + PK.n(ctx, d.dayOfMonth),
                if (off == 0) "النهارده" else "قبل " + PK.n(ctx, off) + " يوم",
                chip = if (on) "موقوف" else "", chipDark = on)
            r.setOnClickListener {
                val l = days()
                if (on) l.remove(d.toString()) else l.add(d.toString())
                saveDays(l)
                build()
            }
            tCard.addView(r)
            PK.hr(ctx, tCard, 2, 2)
        }

        col.addView(B2.section(ctx, "القضاء"))
        val qCard = B2.card(ctx, 12, 12, 14)
        col.addView(qCard)
        qCard.addView(B2.t(ctx, "أيام الصيام اللي اتوقفت", 12f, B2.MUTED))
        qCard.addView(B2.t(ctx, PK.n(ctx, marked.size), 26f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        qCard.addView(B2.button(ctx, "ضيفها لعدّاد فوائت الصيام", primary = false) {
            prefs.qadaFasts = prefs.qadaFasts + marked.size
            Toast.makeText(ctx, "اتضافت لعدّاد فوائت الصيام", Toast.LENGTH_SHORT).show()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.section(ctx, "الأحكام"))
        val rCard = B2.card(ctx, 12, 12, 14)
        col.addView(rCard)
        rCard.addView(B2.t(ctx, "محتاج مصدر", 13f, 0xFF9B2C2C.toInt(), bold = true))
        rCard.addView(B2.t(ctx, "أحكام الحيض والصلاة والصيام مسائل شرعية محتاجة مصدرًا معتمدًا (كتاب فقه أو فتوى مجمع). الشاشة ما بتكتبش حكمًا من عندها، وما بتفتيش.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        rCard.addView(B2.t(ctx, "المحتوى لسه مش موثّق", 11f, 0xFF9B2C2C.toInt(), bold = true).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        col.addView(B2.note(ctx, "التشفير: AES-GCM بمفتاح في AndroidKeyStore — المفتاح ما بيتصدّرش ولا بيتنسخ. القائمة اللي بتقراها شاشة الصلوات هي تواريخ إيقاف مجرّدة بس، من غير أي وصف."))
        col.addView(B2.button(ctx, "اقفل الشاشة", primary = false) {
            unlocked = false
            askUnlock()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })
    }
}
