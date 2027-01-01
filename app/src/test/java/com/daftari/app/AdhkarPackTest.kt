package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Adhkar2
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * الحزمة المشحونة = **v25** («دي نسخة الشحن»، قرار المحتوى ٢٠٢٦-١٢-١٢ ٢٣:٤٥):
 * ٣٠٤ مدخلًا (٢٦٠ حصن + ٤٤ أصلية)، ١٣٢ بابًا.
 *
 * **سجل التغيير (٢٠٢٦-١٢-١٢):** الاختبار ده كان مربوط بـ scan-18 (٣١٤ مدخلًا / ١٤٢ بابًا)
 * و`merged_from` بشكل `{hisn_no, sanad, matn}`. الحزمة v25 غيّرت الاتنين:
 *  - العدد بقى ٣٠٤/١٣٢، و`number` اتنقل جوه `source.number`، والسند فضل في `sanad`.
 *  - `merged_from` بقى **قائمة معرّفات** (`["dhikr-013","dhikr-058"]`) مش كائنات،
 *    و`similar_to` بقى هو اللي شايل التشابه (٢٠ مدخل) منفصل عن الدمج (٤ مداخل).
 *  - الأرقام ٢٤ · ٢٦ · ١١٥ · ١٣٣ · ١٤١ · ١٤٢ · ١٤٣ من ترقيم حصن مش موجودة في v25،
 *    والباب ٤٥ بقى باب ملاحظة وروابط (`hisn-ch-045`) — قرار مدقق المحتوى، مش عيب شحن.
 *  - مداخل `narration` (hisn-238 · 242 · 266) متنها فاضي بقصد والمحتوى في `context`
 *    + `display_note_ar`، فاختبار «مفيش مدخل بلا نص» بقى «مفيش مدخل بلا متن ولا حكاية». **١ يناير ٢٠٢٧: المتون دي اتملت (daftari-data `970c9e0`) فبقى العدد ٠.**
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class AdhkarPackTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun raw(): JSONObject = JSONObject(
        ctx.assets.open("library2/adhkar.json").bufferedReader(Charsets.UTF_8).use { it.readText() })

    @Test fun countsAndSanad() {
        val all = Adhkar2.groups(ctx).flatMap { it.entries }
        // ٢٠ ديسمبر ٢٠٢٦ — ٣٠٣ ← ٣٠٢: `hisn-225` اتشال من المصدر لأنه موقوف على عمار بن ياسر
        // («البخاري مع الفتح 1/82، موقوفًا معلقًا») وليس ذكرًا مرفوعًا، ومكانه مش الأذكار.
        // ٢٦ ديسمبر ٢٠٢٦ — ٣٠٣ مش ٣٠٢: الحزمة v46 ضافت `dhikr-305` (آية الكرسي) في
        // «الصباح والمساء». الرقم ده بيقيس الحزمة نفسها، فهو بيتحرك معاها بالقصد —
        // والمدخل الجديد موثّق في changelog الحزمة بنصّه ومصدره.
        assertEquals("إجمالي المداخل (٣٠٥ ناقص dhikr-041 المدموج في 034، ناقص hisn-225 الموقوف)", 303, all.size)
        // ٢٦ ديسمبر ٢٠٢٦ — ٤٤ مش ٤٣: `dhikr-305` (آية الكرسي) اتضاف في الحزمة v46.
        assertEquals("الأصلية (v46: ٤٥ ناقص المدموج)", 44, all.count { it.id.startsWith("dhikr-") })
        val added = all.filter { it.id.startsWith("hisn-") }
        assertEquals("المضافة (v25 بعد شيل hisn-225)", 259, added.size)
        // v25: السند في `sanad` ورقم المرجع في `source.number`.
        assertTrue("كل مضاف له رقم حصن", added.all { it.number != null && it.number!! > 0 })
        // ٣٣ مدخل حصن في v25 بلا `sanad` — منقولة بسندها من موضع آخر أو حكايات؛
        // القديم كان بيفترض سند للكل. بنفحص اللي بيتعرض بدل ما نفترض.
        assertTrue("مفيش مدخل بلا متن ولا حكاية", all.all { it.displayText.isNotBlank() })
        // ١ يناير ٢٠٢٧ — ٣ ← ٠: متون hisn-238 · 242 · 266 اتملت بأمر المحتوى
        // (daftari-data 970c9e0)، فمفيش حكاية بلا متن تاني. الاختبار فضل بيقيس
        // العدد بالقصد: أي مدخل جديد يوصل بلا متن هيفشّله.
        assertEquals("حكايات بلا متن (بعد امتلاء متون hisn-238/242/266)", 0, all.count { it.text.isBlank() && it.context.isNotBlank() })
        assertTrue("كل حكاية معاها سطر يوضّح إنها حكاية", all.filter { it.text.isBlank() }.all { it.displayNote.isNotBlank() })
    }

    /** حساب أبواب ومداخل v25: ١٣٢ بابًا، ٢٦٠ مدخل حصن مستقل، ٤ مداخل فيها `merged_from`. */
    @Test fun hisn267Accounting() {
        val root = raw()
        val groups = root.getJSONArray("groups")
        assertEquals("عدد الأبواب (v44: ١٣٢ في v25 + ch-133 وch-134 من مراجعة المدقق)", 134, groups.length())
        val independent = HashSet<Int>()
        val merged = HashMap<String, String>()
        val mergedIds = HashSet<String>()
        val allIds = HashSet<String>()
        for (g in 0 until groups.length()) {
            val entries = groups.getJSONObject(g).getJSONArray("entries")
            for (i in 0 until entries.length()) {
                val e = entries.getJSONObject(i)
                val id = e.getString("id")
                allIds.add(id)
                if (id.startsWith("hisn-")) independent.add(id.removePrefix("hisn-").toInt())
                // v25: `merged_from` قائمة معرّفات نصية، مش كائنات بسند ومتن.
                val mf = e.optJSONArray("merged_from") ?: continue
                merged[id] = ""
                for (j in 0 until mf.length()) mergedIds.add(mf.getString(j))
            }
        }
        assertEquals("المستقلة (v25 بعد شيل hisn-225 الموقوف)", 259, independent.size)
        assertEquals("معرّفات مدمجة (v25)", 5, mergedIds.size)
        assertEquals("عدد المداخل اللي فيها merged_from", 4, merged.size)
        // اللي بيتبني عليه الشحن: مفيش مدخل ظاهر مرتين، ومفيش معرّف مدمج لسه ظاهر مستقل.
        assertEquals("معرّف مدمج ظاهر كمان مستقل", 0, mergedIds.count { it in allIds })
        // الأرقام دي من ترقيم حصن مش موجودة في v25 (قرار مدقق المحتوى ٢٠٢٦-١٢-١٢).
        // الباب ٤٥ بقى باب ملاحظة وروابط: `hisn-ch-045`.
        // ٢٠ ديسمبر ٢٠٢٦ — ٢٢٥ مضاف: `hisn-225` اتشال من المصدر بقرار مدقق المحتوى
        // (موقوف على عمار بن ياسر، مش ذكر مرفوع)، فبقى غايب عن الترقيم عن قصد مش بالسهو.
        assertEquals("غايب من ترقيم حصن: ${(1..267).filter { it !in independent }}",
            setOf(24, 26, 115, 133, 141, 142, 143, 225), (1..267).filter { it !in independent }.toSet())
        // الباب الفاضي = بلا مداخل وبلا ملاحظة
        var emptyBabs = 0
        for (g in 0 until groups.length()) {
            val go = groups.getJSONObject(g)
            val n = go.getJSONArray("entries").length()
            if (n == 0 && go.optString("note").isBlank()) emptyBabs++
        }
        assertEquals("أبواب فاضية بلا ملاحظة", 0, emptyBabs)
        // باب ٤٥ موجود كباب ملاحظة بلا متون، وبملاحظة وروابط (مش باب فاضي).
        var noteOnly = 0
        for (g in 0 until groups.length()) {
            val go = groups.getJSONObject(g)
            if (go.optBoolean("note_only") && go.optString("note").isNotBlank()) noteOnly++
        }
        assertEquals("أبواب ملاحظة فقط (v25)", 1, noteOnly)
    }

    /**
     * توكنات القوالب (`{{need}}` / `{{deceasedName}}`).
     *
     * **سجل التغيير (٢٠٢٦-١٢-١٢، v25):** في scan-18 كانت التوكنات محصورة في حقل `narrator`
     * (اللي مش بيترندر)، والاختبار كان بيتأكد من الحصر ده. v25 شال حقل `narrator` نهائيًا
     * ومفيش أي توكن في الحزمة كلها — فالاختبار بقى **أشد**: صفر توكن في أي حقل.
     */
    @Test fun templateTokensStayOutOfRenderedFields() {
        val root = raw()
        val groups = root.getJSONArray("groups")
        val tokenFields = HashSet<String>()
        val rendered = listOf("text", "sanad", "note", "title_clean", "chapter_instruction",
            "display_note_ar", "context", "entries_note")
        for (g in 0 until groups.length()) {
            val go = groups.getJSONObject(g)
            for (f in rendered) {
                assertTrue("حقل بيترندر فيه توكن: $f في الباب $g", !go.optString(f).contains("{{"))
            }
            val entries = go.getJSONArray("entries")
            for (i in 0 until entries.length()) {
                val e = entries.getJSONObject(i)
                for (f in rendered) {
                    assertTrue("${e.getString("id")}: $f فيه توكن", !e.optString(f).contains("{{"))
                }
                e.optJSONArray("variants")?.let { va ->
                    for (k in 0 until va.length()) assertTrue("${e.getString("id")}: variant فيه توكن",
                        !va.getJSONObject(k).optString("text").contains("{{"))
                }
                for (f in e.keys()) {
                    if (e.optString(f).contains("{{")) tokenFields.add(f)
                }
            }
        }
        // v25: صفر توكن في الحزمة المشحونة (كان `narrator` في scan-18، واتشال)
        assertEquals(emptySet<String>(), tokenFields)
        // والتنضيف وقت العرض بيشيلها لو دخلت أي حقل بيترندر
        assertEquals("اللهم اغفر لـ وارفع", Adhkar2.cleanText("اللهم اغفر لـ{{deceasedName}} وارفع"))
    }
}
