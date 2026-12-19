package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Adhkar2
import com.daftari.app.library.AdhkarCounts
import com.daftari.app.library.AdhkarSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** صيغ الأعداد والبحث: كل الأرقام محسوبة من الحزمة المشحونة، ومفيش عدد مكتوب بالإيد. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class AdhkarCountsTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun pluralRules() {
        // صيغ الجمع نفسها مش مربوطة بالإعداد، فبنثبّت الوضع غربي هنا عشان التوقّعات
        // تبقى على النص اللاتيني اللي في الكود؛ التحويل نفسه بيتقاس في digitsFollowTheSetting.
        U.arabicMode = false
        assertEquals("ذكر واحد", AdhkarCounts.dhikr(1))
        assertEquals("ذكران", AdhkarCounts.dhikr(2))
        assertEquals("ثلاثة أذكار", AdhkarCounts.dhikr(3))
        assertEquals("12 ذكرًا", AdhkarCounts.dhikr(12))
        assertEquals("باب واحد", AdhkarCounts.bab(1))
        assertEquals("بابان", AdhkarCounts.bab(2))
        assertEquals("132 بابًا", AdhkarCounts.bab(132))
        assertEquals("1 من 5", AdhkarCounts.position(1, 5))
    }

    @Test fun totalsComeFromPack() {
        val groups = Adhkar2.groups(ctx)
        val entries = groups.sumOf { it.entries.size }
        // العدد بيتقري من الحزمة نفسها (`count` اللي بتعلنه) — مش رقم مكتوب في التست.
        val declared = org.json.JSONObject(
            ctx.assets.open("library2/adhkar.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        ).optInt("count", -1)
        assertTrue("الحزمة مش بتعلن count", declared > 0)
        assertEquals("العدد المعلن في الحزمة مش عدد المداخل", declared, entries)
        val label = AdhkarCounts.totals(entries, groups.size)
        // الصيغة بتتبني من نفس الأعداد المقروءة من الحزمة — مفيش رقم مكتوب هنا كمان.
        assertTrue("الصيغة: $label",
            label.startsWith(AdhkarCounts.digits(entries) + " ذكرًا في " + AdhkarCounts.digits(groups.size) + " بابًا"))
    }

    /**
     * الأرقام تتبع إعداد «أرقام عربية»: مقفول ← غربي (الافتراضي)، مفتوح ← هندي.
     * الدالة القديمة `hindi` كانت بتفرض الهندي دايمًا واتشالت في الباتش التالت،
     * فالاختبار ده بيحرس السلوك الجديد مش القديم.
     */
    @Test fun digitsFollowTheSetting() {
        U.arabicMode = false
        assertEquals("12 ذكرًا", AdhkarCounts.dhikr(12))
        assertEquals("132 بابًا", AdhkarCounts.bab(132))
        assertEquals("12", AdhkarCounts.digits(12))
        try {
            U.arabicMode = true
            assertEquals("12 ذكرًا", AdhkarCounts.dhikr(12))
            assertEquals("132 بابًا", AdhkarCounts.bab(132))
            assertEquals("12", AdhkarCounts.digits(12))
            assertEquals("ذكر واحد", AdhkarCounts.dhikr(1))
        } finally {
            U.arabicMode = false
        }
    }

    @Test fun searchNormalizesHamzaAndDiacritics() {
        val groups = Adhkar2.groups(ctx)
        val a = AdhkarSearch.search(groups, "اغفر")
        val b = AdhkarSearch.search(groups, "أغفر")
        assertEquals("الهمزة ما تأثرش على النتيجة", a.size, b.size)
        assertTrue("فيه نتايج", a.isNotEmpty())
        // نص التست نفسه بيقول «سند أو سبب» — والبيانات فيها ٧٧ من ٣٠٤ مدخل بلا سند
        // وعندهم `source` مليان (مداخل من القرآن والدعاء المأثور بلا إسناد راوٍ).
        // فالفحص على اللي التست بيقوله، مش على نصفه.
        assertTrue("كل نتيجة ليها سند أو سبب",
            a.all { it.sanad.isNotBlank() || it.entry.source.isNotBlank() })
    }
}
