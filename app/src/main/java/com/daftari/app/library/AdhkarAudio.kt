package com.daftari.app.library

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.daftari.app.CrashGuard
import org.json.JSONObject
import java.io.File

/**
 * ٢٢ ديسمبر ٢٠٢٦ — **مشغّل صوت الأذكار.**
 *
 * ليه: المستخدم طلب المشايخ في الأذكار صريحًا، والـ٨٤ مقطع كانوا في الحزمة ومحدش بيشغّلهم:
 * `grep` على الشاشات التلاتة (`Adhkar2Screen` · `AdhkarBabScreen` · `AdhkarSectionsScreen`)
 * طلع **صفر `MediaPlayer`**، والمستهلك الوحيد لـ`sounds.json` كان `ReminderSound` —
 * يعني المقاطع كانت **نغمات تنبيه** بس، مش سماع لذكر.
 *
 * القواعد (قرار صاحب المشروع ٢٢ ديسمبر ٤:٣٤م):
 *  ١) اللي له مقطع: يشتغل. اللي مالهوش (٢٥ من ١٠٩): **مفيش زرار خالص** — لا معطّل ولا رسالة خطأ.
 *  ٢) **MediaPlayer واحد** لكل شاشة، بيتوقف لما تخرج أو لما تشغّل ذكر تاني.
 *  ٣) اختيار الصوت: الدخين افتراضي لو موجود، وإلا أول صوت متاح للذكر.
 *  ٤) إثبات باللوج: `DAFTARI_SOUND` فيه اسم الملف والحالة.
 *
 * **المصدر الوحيد للحقيقة هو `assets/sounds/sounds.json`:**
 *  · `sounds[]` = المقاطع المسجّلة **بمصدر وترخيص** (٨٤ أذكار) — دي اللي بتتعرض.
 *  · ٢٣ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق: التطبيق شخصي، والأصوات اللي ملفاتها موجودة بتتعرض.**
 *    الـ٤٢ مقطع الباقية (الغامدي · المعيقلي · صبحي · الدخين · الكردي · وقارئ غير معروف)
 *    اتنقلوا لـ`sounds[]` بترخيص مكتوب صريح **«غير موثّق — للمراجعة لو التطبيق اتشارك»**،
 *    ومفيش قارئ منسوب بالغلط (اللي مش معروف مكتوب «قارئ غير معروف»). المسجّل في
 *    `credits.json`. القاعدة اللي فضلت: ممنوع ندّعي مصدر أو ترخيص مش موجود.
 *  · الربط بالذكر عن طريق `adhkar_id` (مثال `hisn-005`) اللي في البيانات نفسها،
 *    مش عن طريق تخمين رقم في الكود. المصدر: `daftari-data/sounds/sounds.json`.
 */
object AdhkarAudio {

    const val TAG = "DAFTARI_SOUND"

    /** الملف الصوتي بصوته، جاهز من الفهرس. */
    data class Clip(val voice: String, val file: String, val bytes: Long)

    /** الصوت المفضّل افتراضيًا لو الذكر له أكتر من مقطع (قرار صاحب المشروع). */
    private const val PREFERRED = "الدخين"

    private var index: Map<String, List<Clip>>? = null
    private var player: MediaPlayer? = null
    private var playingId: String? = null
    private var playingFile: String? = null

    /**
     * يقرا الفهرس مرة واحدة: `adhkar_id → [مقاطع]` من `sounds[]` بس.
     * الملفات اللي مش موجودة في `assets` بتتشال (مفيش زرار لذكر ملفه ناقص).
     */
    @Synchronized
    fun index(ctx: Context): Map<String, List<Clip>> {
        index?.let { return it }
        val out = HashMap<String, MutableList<Clip>>()
        try {
            val raw = ctx.assets.open("sounds/sounds.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONObject(raw).optJSONArray("sounds")
            if (arr != null) for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("adhkar_id")
                if (id.isBlank()) continue
                val file = o.optString("file")
                if (file.isBlank()) continue
                // الملف لازم يكون في الحزمة فعلًا — وإلا الزرار بيكذب.
                val exists = try { ctx.assets.open(file).use { true } } catch (e: Throwable) { false }
                if (!exists) continue
                out.getOrPut(id) { ArrayList() }.add(
                    Clip(o.optString("voice").ifBlank { "—" }, file, o.optLong("bytes", 0))
                )
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        val m = out.mapValues { (_, v) -> v.toList() }
        index = m
        Log.i(TAG, "DAFTARI_SOUND index_clips=" + m.size)
        return m
    }

    /** المقطع المختار للذكر: المفضّل لو موجود، وإلا الأول. `null` = الذكر مالهوش مقطع. */
    fun clipFor(ctx: Context, adhkarId: String): Clip? {
        val list = index(ctx)[adhkarId] ?: return null
        if (list.isEmpty()) return null
        return list.firstOrNull { it.voice.contains(PREFERRED) } ?: list.first()
    }

    fun hasClip(ctx: Context, adhkarId: String): Boolean = clipFor(ctx, adhkarId) != null

    /** بيشغّل مقطع الذكر. بيرجع true لو التشغيل بدأ فعلًا. */
    @Synchronized
    fun play(ctx: Context, adhkarId: String): Boolean {
        val clip = clipFor(ctx, adhkarId)
        if (clip == null) {
            // مش المفروض نوصل هنا: الزرار مش بيتعرض أصلًا لذكر بلا مقطع.
            Log.i(TAG, "DAFTARI_SOUND id=" + adhkarId + " state=no_clip")
            return false
        }
        stop()
        return try {
            val afd = ctx.assets.openFd(clip.file)
            val mp = MediaPlayer()
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnCompletionListener { m ->
                Log.i(TAG, "DAFTARI_SOUND file=" + clip.file + " state=completed")
                try { m.release() } catch (x: Throwable) { CrashGuard.log(x) }
                if (player === m) { player = null; playingId = null; playingFile = null }
            }
            mp.setOnErrorListener { m, what, extra ->
                Log.i(TAG, "DAFTARI_SOUND file=" + clip.file + " state=error what=" + what + " extra=" + extra)
                try { m.release() } catch (x: Throwable) { CrashGuard.log(x) }
                if (player === m) { player = null; playingId = null; playingFile = null }
                true
            }
            mp.prepare()
            mp.start()
            player = mp
            playingId = adhkarId
            playingFile = clip.file
            Log.i(TAG, "DAFTARI_SOUND id=" + adhkarId + " file=" + clip.file +
                " voice=" + clip.voice + " state=started duration_ms=" + mp.duration)
            true
        } catch (e: Throwable) {
            CrashGuard.log(e)
            Log.i(TAG, "DAFTARI_SOUND file=" + clip.file + " state=failed " + e.message)
            player = null; playingId = null; playingFile = null
            false
        }
    }

    /** بيوقف أي تشغيل جاري. بيتنادى لما تخرج من الشاشة أو تشغّل ذكر تاني. */
    @Synchronized
    fun stop() {
        val p = player ?: return
        val f = playingFile ?: "?"
        try { if (p.isPlaying) p.stop() } catch (e: Throwable) { CrashGuard.log(e) }
        try { p.release() } catch (e: Throwable) { CrashGuard.log(e) }
        Log.i(TAG, "DAFTARI_SOUND file=" + f + " state=stopped")
        player = null; playingId = null; playingFile = null
    }

    /** الذكر اللي بيتشغّل دلوقتي (عشان الزرار يعرف يرسم نفسه «شغال»). */
    fun playingId(): String? = playingId

    /** لوج واحد تقيسه الجولة: كام ذكر له مقطع وكام لأ. */
    fun logCoverage(ctx: Context) {
        val m = index(ctx)
        Log.i(TAG, "DAFTARI_SOUND_COVERAGE with_clip=" + m.size +
            " clips=" + m.values.sumOf { it.size })
    }
}
