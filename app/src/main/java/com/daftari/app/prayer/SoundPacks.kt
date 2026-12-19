package com.daftari.app.prayer

import android.content.Context
import android.util.Log
import com.daftari.app.CrashGuard
import com.daftari.app.data.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * ١٩ ديسمبر ٢٠٢٦ — حزم أصوات قابلة للتنزيل، واختيار صوت لكل **نوع تنبيه**.
 *
 * قرار صاحبه: «صوت لكل نوع، مش صوت واحد لكل حاجة» — أذان · إقامة · أذكار · جمعة ·
 * صيام · صلاة على النبي. والاختيار **لكل صلاة** في الأذان باقي تحت ده، وبيغلب اختيار
 * النوع لأنه أخصّ.
 *
 * الحزم **مش** في `assets`: البناء بيمسح `assets` ويحطّ محتوى ريبو البيانات مكانه،
 * وأي حزمة هناك بتتمسح في أول بناء. الحزم بتتنزّل من GitHub Releases في الريبو العام
 * (CDN، من غير توكن) وتُخزَّن في `filesDir`.
 *
 * التثبيت مش بيثق في الشبكة: تنزيل لملف `.part` ← مطابقة `sha256` ← نقل ← ملف `.ok`
 * فيه البصمة والحجم. ملف بلا `.ok` = مش منزّل، ولو الملف اتقصّ أو اتغيّر الطول بيتعامل
 * معاه كأنه مش موجود. مفيش «يمكن يكون نزل» في مكان بيشغّل صوت في صلاة.
 *
 * الترتيب في التشغيل (ومفيش استبدال صامت في أي خطوة):
 *   ملف المستخدم للنوع ← حزمة النوع المختارة ← المضمّن (زي ما كان) ← صوت الإشعار.
 * وأي خطوة بتفشل بتتسجل في `DAFTARI_SOUNDPACK` بسببها.
 */
object SoundPacks {

    const val TAG = "DAFTARI_SOUNDPACK"

    /** الفهرس على الريبو العام. ملف ثابت، بيتقرا من غير توكن. */
    const val INDEX_URL = "https://raw.githubusercontent.com/adham-daftari/daftari-android-pub/main/sound-packs/index.json"

    private const val UA = "Daftari/3.5 (personal Android app; contact: owner)"
    private const val MAX_BYTES = 40L * 1024 * 1024

    /** أنواع التنبيه اللي ليها صوت. `kinds` = مفاتيح `ReminderSound` اللي النوع ده بيغطيها. */
    data class Category(val id: String, val label: String, val kinds: List<String>)

    val CATEGORIES = listOf(
        Category("adhan", "أذان", listOf("adhan")),
        Category("iqama", "إقامة", listOf("iqama")),
        Category("adhkar", "أذكار", listOf("adhkar", "dhikr")),
        Category("jumuah", "جمعة", listOf("jumuah")),
        Category("fast", "صيام", listOf("fast")),
        Category("salawat", "صلاة على النبي", listOf("salawat"))
    )

    fun categoryOf(kind: String): String? = CATEGORIES.firstOrNull { kind in it.kinds }?.id
    fun labelOf(id: String): String = CATEGORIES.firstOrNull { it.id == id }?.label ?: id
    fun kindsOf(id: String): List<String> = CATEGORIES.firstOrNull { it.id == id }?.kinds ?: emptyList()

    /** حزمة كما هي في الفهرس. الحجم والبصمة والترخيص **إجبارية** — حزمة بلا ترخيص مالهاش وجود. */
    data class Pack(
        val id: String, val name: String, val reciter: String, val category: String,
        val bytes: Long, val sha256: String, val url: String,
        val licence: String, val licenceUrl: String, val source: String, val audio: String
    ) {
        val sizeText: String get() = String.format(Locale.ROOT, "%.1f", bytes / 1048576.0) + " م.ب"
    }

    /** نتيجة قراءة الفهرس: إما حزم، أو سبب فشل واحد صريح. */
    data class Parsed(val packs: List<Pack>, val error: String)

    // ---------------- قراءة الفهرس (دالة نقية) ----------------

    private fun hex64(s: String): Boolean = s.length == 64 && s.all { it in "0123456789abcdefABCDEF" }

    /**
     * بتقرا نص الفهرس وبترجّع إما الحزم كلها أو سبب فشل. **بترفض الفهرس كله** لو فيه
     * حزمة واحدة ناقصة البيانات: فهرس نصه سليم وواحدة جواه بايظة = خلطة، ومش هنختار
     * منها اللي يبان لطيف.
     */
    fun parseIndex(json: String): Parsed {
        val packs = ArrayList<Pack>()
        try {
            val root = JSONObject(json)
            val a: JSONArray = root.optJSONArray("packs") ?: return Parsed(emptyList(), "الفهرس مافيهوش قايمة «packs»")
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: return Parsed(emptyList(), "الحزمة رقم " + (i + 1) + " مش كائن JSON")
                val id = o.optString("id").trim()
                if (id.isEmpty()) return Parsed(emptyList(), "حزمة رقم " + (i + 1) + " بلا معرّف")
                val cat = o.optString("category").trim()
                if (cat !in CATEGORIES.map { it.id }) return Parsed(emptyList(), "الحزمة " + id + ": نوع غير معروف «" + cat + "»")
                val sha = o.optString("sha256").trim()
                if (!hex64(sha)) return Parsed(emptyList(), "الحزمة " + id + ": بصمة sha256 مش ٦٤ خانة سداسية")
                val bytes = o.optLong("bytes", 0L)
                if (bytes <= 0L || bytes > MAX_BYTES) return Parsed(emptyList(), "الحزمة " + id + ": حجم غير مقبول (" + bytes + ")")
                val url = o.optString("url").trim()
                if (!url.startsWith("https://")) return Parsed(emptyList(), "الحزمة " + id + ": الرابط مش https")
                val lic = o.optString("licence").trim()
                val licUrl = o.optString("licenceUrl").trim()
                val src = o.optString("source").trim()
                if (lic.isEmpty()) return Parsed(emptyList(), "الحزمة " + id + ": بلا ترخيص — مش هتتنشر ومش هتتنزّل")
                if (src.isEmpty()) return Parsed(emptyList(), "الحزمة " + id + ": بلا صفحة مصدر")
                val name = o.optString("name").trim().ifEmpty { id }
                packs.add(Pack(id, name, o.optString("reciter").trim(), cat, bytes, sha.lowercase(Locale.ROOT),
                    url, lic, licUrl, src, o.optString("audio").trim().ifEmpty { "audio.m4a" }))
            }
            return Parsed(packs, "")
        } catch (e: Throwable) {
            return Parsed(emptyList(), "الفهرس مش JSON سليم: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    // ---------------- البصمة (دالة نقية) ----------------

    fun sha256Hex(b: ByteArray): String = try {
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { String.format(Locale.ROOT, "%02x", it) }
    } catch (e: Throwable) { "" }

    /** "" = سليم. غير كده = سبب الرفض بكلام ينفع يتعرض. */
    fun verify(b: ByteArray, p: Pack): String = when {
        b.isEmpty() -> "الملف فاضي"
        b.size.toLong() != p.bytes -> "الحجم مش مطابق: نزل " + b.size + " والمتوقع " + p.bytes
        sha256Hex(b) != p.sha256 -> "البصمة مش مطابقة — الملف مش هو اللي في الفهرس"
        else -> ""
    }

    // ---------------- التخزين ----------------

    fun dir(ctx: Context): File = File(ctx.filesDir, "sound_packs")

    fun audioOf(ctx: Context, p: Pack): File = File(File(dir(ctx), p.id), p.audio)

    private fun okOf(ctx: Context, p: Pack): File = File(File(dir(ctx), p.id), ".ok")

    /** منزّلة وسليمة؟ الملف موجود، و`.ok` موجود، والطول هو اللي اتكتب وقت التثبيت. */
    fun installed(ctx: Context, p: Pack): Boolean = try {
        val f = audioOf(ctx, p); val ok = okOf(ctx, p)
        if (!f.exists() || !ok.exists()) false
        else {
            val parts = ok.readText().trim().split(" ")
            f.length() > 0 && parts.size == 2 && parts[1].toLongOrNull() == f.length()
        }
    } catch (e: Throwable) { false }

    /** بيرجّع "" لو نجح، أو سبب الفشل. بينادي من خيط خلفي (شبكة). */
    fun downloadAndInstall(ctx: Context, p: Pack): String {
        var part: File? = null
        try {
            val d = File(dir(ctx), p.id); d.mkdirs()
            part = File(d, p.audio + ".part")
            val c = URL(p.url).openConnection() as HttpURLConnection
            c.connectTimeout = 15000; c.readTimeout = 30000
            c.setRequestProperty("User-Agent", UA)
            try {
                if (c.responseCode !in 200..299) return "الخادم رد " + c.responseCode
                val len = c.contentLengthLong
                if (len > MAX_BYTES) return "الملف أكبر من الحد المسموح"
                c.inputStream.use { inp -> part.outputStream().use { out -> inp.copyTo(out) } }
            } finally { c.disconnect() }
            val bytes = part.readBytes()
            val bad = verify(bytes, p)
            if (bad.isNotEmpty()) { part.delete(); Log.e(TAG, "install refused id=" + p.id + " — " + bad); return bad }
            val out = audioOf(ctx, p)
            if (!part.renameTo(out)) { part.copyTo(out, overwrite = true); part.delete() }
            okOf(ctx, p).writeText(p.sha256 + " " + out.length())
            Log.i(TAG, "installed id=" + p.id + " bytes=" + out.length())
            return ""
        } catch (e: Throwable) {
            CrashGuard.log(e)
            try { part?.delete() } catch (x: Throwable) {}
            return "التنزيل فشل: " + (e.message ?: e.javaClass.simpleName)
        }
    }

    fun delete(ctx: Context, p: Pack): Boolean = try {
        val d = File(dir(ctx), p.id)
        var ok = true
        d.listFiles()?.forEach { if (!it.delete()) ok = false }
        if (!d.delete()) ok = false
        // الاختيار اللي كان بيشاور عليها بيرجع للافتراضي — مش بيفضل معلّق على صوت مش موجود.
        if (chosen(ctx, p.category) == p.id) setChosen(ctx, p.category, null)
        ok
    } catch (e: Throwable) { CrashGuard.log(e); false }

    // ---------------- الاختيار ----------------

    fun chosen(ctx: Context, category: String): String? = try {
        Prefs(ctx).getS("sp_pick_" + category)?.takeIf { it.isNotBlank() }
    } catch (e: Throwable) { null }

    /**
     * اختيار حزمة لنوع. `null` = رجوع للافتراضي. وبيصفّر أي ملف شخصي لنفس النوع،
     * عشان يفضل **اختيار واحد** لكل نوع ومايبقاش فيه صوتين بيتنافسوا.
     */
    fun setChosen(ctx: Context, category: String, packId: String?) {
        try {
            Prefs(ctx).putS("sp_pick_" + category, packId)
            if (packId != null) for (k in kindsOf(category)) if (k != "adhan") ReminderSound.clear(ctx, k)
            Log.i(TAG, "choose category=" + category + " pack=" + (packId ?: "default"))
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** الملف اللي الحزمة المختارة للنوع ده بتقدمه، أو null (وساعتها السلسلة بتكمل زي ما هي). */
    fun fileFor(ctx: Context, kind: String): File? = try {
        val cat = categoryOf(kind)
        if (cat == null) null else {
            val id = chosen(ctx, cat)
            if (id == null) null else {
                val p = cachedIndex(ctx).firstOrNull { it.id == id }
                if (p == null) { Log.e(TAG, "chosen pack not in cached index: " + id); null }
                else {
                    val f = audioOf(ctx, p)
                    if (!f.exists() || !File(File(dir(ctx), p.id), ".ok").exists()) {
                        Log.e(TAG, "chosen pack missing on disk: " + id); null
                    } else f
                }
            }
        }
    } catch (e: Throwable) { CrashGuard.log(e); null }

    /** وصف الحالة للعرض: «مختار: كذا» / «مختار: كذا (ناقص)» / «افتراضي». */
    fun statusLabel(ctx: Context, category: String): String {
        val id = chosen(ctx, category) ?: return "الافتراضي"
        val p = cachedIndex(ctx).firstOrNull { it.id == id }
        if (p == null) return "مختار: " + id + " (مش في الفهرس)"
        return "مختار: " + p.name + (if (installed(ctx, p)) "" else " (ناقص)")
    }

    // ---------------- الفهرس المخزَّن ----------------

    private fun indexFile(ctx: Context): File = File(dir(ctx), "index.json")

    /** آخر فهرس اتقرا بنجاح. فاضي = مفيش فهرس (يعني مفيش حزم معروفة). */
    fun cachedIndex(ctx: Context): List<Pack> = try {
        val f = indexFile(ctx)
        if (!f.exists()) emptyList() else parseIndex(f.readText()).packs
    } catch (e: Throwable) { emptyList() }

    /** بيجيب الفهرس من الشبكة (احترام بوابة الأوفلاين) ويخزّنه. بيرجّع (حزم، خطأ). */
    fun refresh(ctx: Context): Parsed {
        if (!com.daftari.app.build.sys.SysBOffline.allowed(ctx)) return Parsed(emptyList(), "الوضع بلا إنترنت مفعّل — التنزيل متوقف")
        return try {
            val c = URL(INDEX_URL).openConnection() as HttpURLConnection
            c.connectTimeout = 15000; c.readTimeout = 20000
            c.setRequestProperty("User-Agent", UA)
            val text = try {
                if (c.responseCode !in 200..299) return Parsed(emptyList(), "الخادم رد " + c.responseCode)
                c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            } finally { c.disconnect() }
            val parsed = parseIndex(text)
            if (parsed.error.isEmpty()) {
                indexFile(ctx).parentFile?.mkdirs()
                indexFile(ctx).writeText(text)
                Log.i(TAG, "index packs=" + parsed.packs.size)
            } else Log.e(TAG, "index rejected — " + parsed.error)
            parsed
        } catch (e: Throwable) {
            CrashGuard.log(e)
            Parsed(emptyList(), "تعذّر جلب الفهرس: " + (e.message ?: e.javaClass.simpleName))
        }
    }
}
