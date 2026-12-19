package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Signs
import com.daftari.app.library.SignsScreen
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * تصنيف «علامات الساعة الكبرى» كما وصل من المدقق: `signs-final-13` هي نسخة الشحن
 * (قرار المحتوى ٢٠٢٦-١٢-١٢ ٢٣:٥١) — ٩ مداخل، وأرقام البخاري القديمة الغلط اتشالت.
 *
 * **سجل التغيير (٢٠٢٦-١٢-١٢):** `signs-final-9` كان فيه `source_old` و
 * `vocalization.matches_book_number` بأرقام حديث غلط (٣٢٥٦ · ٦١٤١ · ٣١٥١ بدل
 * ٣٤٣٩ · ٦٥٠٦ · ٣٣٢٩). الكود عمره ما قرأ الحقلين، وv13 شالهم من البيانات كمان،
 * والاختبار تحت بيثبت إنهم ما رجعوش.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class SignsTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun raw(): JSONArray = JSONArray(
        ctx.assets.open(Signs.ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })

    @Test fun nineEntriesInOrder() {
        val all = Signs.all(ctx)
        assertEquals("عدد المداخل", 9, all.size)
        assertEquals(
            listOf("sign-01", "sign-02", "sign-03", "sign-04", "sign-05", "sign-06", "sign-07", "sign-08", "sign-09"),
            all.map { it.id })
        assertEquals((1..9).toList(), all.map { it.order })
        assertEquals("الآيات العشر", all[0].title)
        // matn_kind زي ما الحزمة جابتها: list = متن فيه قائمة (sign-01 وsign-07)،
        // single = حديث كامل قصير (sign-08 وsign-09)، own = كارت وصف.
        assertEquals("list", all.first { it.id == "sign-01" }.matnKind)
        assertEquals("list", all.first { it.id == "sign-07" }.matnKind)
        assertEquals("single", all.first { it.id == "sign-08" }.matnKind)
        assertEquals("single", all.first { it.id == "sign-09" }.matnKind)
        assertTrue("الباقي كروت وصف", listOf("sign-02", "sign-03", "sign-04", "sign-05", "sign-06")
            .all { id -> all.first { it.id == id }.matnKind == "own" })
        // القائمة المرقّمة موجودة في المدخل الافتتاحي بس
        assertEquals(1, all.count { it.orderedList.isNotEmpty() })
        assertTrue("كلها صحيح", all.all { it.grade == "صحيح" })
        assertTrue("كلها متحققة حرفيًا", all.all { it.verifiedInSource })
    }

    /**
     * الترقيم والمصدر من الملف: صفر مطابقة مع hadith-api بالرقم.
     *
     * **سجل التغيير (٢٠٢٦-١٢-١٢، signs-final-13):** التست ده كان بيثبّت الأرقام الغلط
     * (٣٢٥٦ · ٦١٤١ · ٣١٥١). المدقق لقى إنها بتشاور على أحاديث تانية خالص، والصح
     * ٣٤٣٩ (الدجال) · ٦٥٠٦ · ٣٣٢٩. الأرقام القديمة كانت في `vocalization.matches_book_number`
     * والكود ما قراهوش، فالعرض فضل صح؛ التست هو اللي كان غلط.
     */
    @Test fun sourcesAsDelivered() {
        val byId = Signs.all(ctx).associateBy { it.id }
        assertEquals("صحيح مسلم ٢٩٠١", byId.getValue("sign-01").source)
        assertEquals("صحيح البخاري ٣٤٣٩", byId.getValue("sign-02").source)
        assertEquals("صحيح البخاري ٦٥٠٦", byId.getValue("sign-03").source)
        assertEquals("صحيح مسلم ٢٩٣٧", byId.getValue("sign-04").source)
        assertEquals("صحيح مسلم ٢٩٣٧", byId.getValue("sign-05").source)
        assertEquals("صحيح البخاري ٣٣٢٩", byId.getValue("sign-06").source)
        assertEquals("صحيح مسلم ٢٩٤٧", byId.getValue("sign-07").source)
        assertEquals("صحيح مسلم ٢٩٤١", byId.getValue("sign-08").source)
        assertEquals("صحيح مسلم ٢٩٠١", byId.getValue("sign-09").source)
    }

    /** قائمة العشر: عشر مواضع، وكل موضع بيربط على مدخل موجود. */
    @Test fun orderedListOfTen() {
        val all = Signs.all(ctx)
        val opener = all.first { it.orderedList.isNotEmpty() }
        assertEquals("عشر مواضع", 10, opener.orderedList.size)
        assertEquals((1..10).toList(), opener.orderedList.map { it.position })
        val ids = all.map { it.id }.toSet()
        assertTrue("كل رابط على مدخل موجود", opener.orderedList.all { it.entry in ids })
        assertEquals("الخسوف الثلاثة على sign-09", 3, opener.orderedList.count { it.entry == "sign-09" })
        assertTrue("سطر ترتيب الرواية", opener.orderedListNote.contains("شعبة"))
        assertTrue("سطر العدّ", opener.countNote.contains("تسع"))
    }

    /** الإسناد مرة واحدة: sign-04 وsign-05 نفس الإسناد، والتاني بيشاور على الأول. */
    @Test fun sharedSanad() {
        val all = Signs.all(ctx)
        val s4 = all.first { it.id == "sign-04" }
        val s5 = all.first { it.id == "sign-05" }
        assertEquals("إسناد واحد", s4.sanad, s5.sanad)
        assertTrue("إسناد sign-04 موجود", s4.sanad.length > 600)
        assertNull("sign-04 هو الأول", Signs.sameSanadAs(all, s4))
        assertNotNull("sign-05 بيشاور على sign-04", Signs.sameSanadAs(all, s5))
        assertEquals("sign-04", Signs.sameSanadAs(all, s5)!!.id)
        // sign-09 إسناده مستقل، مش نفس sign-01
        assertTrue("إسناد sign-09 مستقل", all.first { it.id == "sign-09" }.sanad != all.first().sanad)
    }

    /** بلوك «مختلف فيه»: تحت sign-01 (العاشرة) وتحت sign-07 (خلاف ابن مسعود في الدخان). */
    @Test fun disagreementBlocks() {
        val all = Signs.all(ctx).associateBy { it.id }
        assertTrue("sign-01", all.getValue("sign-01").notesAreDisagreement)
        assertTrue("sign-07", all.getValue("sign-07").notesAreDisagreement)
        assertTrue("sign-07 بيذكر ابن مسعود", all.getValue("sign-07").notes.contains("ابن مسعود"))
        assertFalse("sign-02 بلا خلاف", all.getValue("sign-02").notesAreDisagreement)
    }

    /** التنضيف للعرض بس: مفيش علامة اتجاه ولا تنصيص ولا نجمة ماركداون. */
    @Test fun nothingUnrenderable() {
        val bad = charArrayOf('\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '"', '*')
        for (s in Signs.all(ctx)) {
            for (t in listOf(s.text, s.textFull, s.notes, s.title, s.sanad, s.orderedListNote, s.countNote)) {
                for (ch in bad) assertFalse("${s.id}: حرف ${ch.code.toString(16)}", t.contains(ch))
            }
            assertFalse("${s.id}: متنه فاضي", s.text.isBlank())
            assertTrue("${s.id}: فيه حديث كامل", s.textFull.length > s.text.length)
            assertFalse("${s.id}: مسافات مكرّرة", s.text.contains("  "))
        }
        // scan-18 كان فيه نجمة ماركداون في ملاحظة sign-07 و`Signs` كان بيشيلها وقت العرض.
        // من signs-final-13 النجمة اتشالت من البيانات نفسها، فبقى الشرط صفر نجمة في الخام.
        for (e in 0 until raw().length()) {
            val o = raw().getJSONObject(e)
            for (k in o.keys()) {
                if (o.opt(k) is String) assertFalse("${o.optString("id")}: $k فيه **", o.optString(k).contains("**"))
            }
        }
    }

    @Test fun counts() {
        assertEquals("لا مداخل", SignsScreen.entries(0))
        assertEquals("مدخل واحد", SignsScreen.entries(1))
        assertEquals("مدخلان", SignsScreen.entries(2))
        assertEquals("تسعة مداخل", SignsScreen.entries(9))
        assertEquals("12 مدخلًا", SignsScreen.entries(12))
    }

    /**
     * حارس: الحقول اللي شايلة أرقام حديث قديمة غلط مش موجودة في الأصل المشحون،
     * والأرقام الغلط نفسها مش موجودة في أي مكان في الملف.
     */
    @Test fun staleHadithNumberFieldsAreGone() {
        val json = ApplicationProvider.getApplicationContext<android.content.Context>()
            .assets.open("library2/signs.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        for (field in listOf("source_old", "matches_book_number")) {
            assertFalse("$field رجع للأصل المشحون", json.contains("\"" + field + "\""))
        }
        for (wrong in listOf("٣٢٥٦", "٦١٤١", "٣١٥١")) {
            assertFalse("رقم حديث قديم غلط في الملف: $wrong", json.contains(wrong))
        }
        // والكود ما بيقراش `vocalization` أصلًا — ده فحص المصدر نفسه وقت التست.
        val src = java.io.File("src/main/java/com/daftari/app/library/Signs.kt").readText() +
            java.io.File("src/main/java/com/daftari/app/library/SignsScreen.kt").readText()
        assertFalse("الكود بيقرا vocalization", src.contains("vocalization"))
        assertFalse("الكود بيقرا source_old", src.contains("source_old"))
        assertFalse("الكود بيقرا matches_book_number", src.contains("matches_book_number"))
        assertFalse("الكود بيقرا source_note", src.contains("source_note"))
    }
}
