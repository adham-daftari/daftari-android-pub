package com.daftari.app

import com.daftari.app.library.LibNote
import com.daftari.app.library.TafsirPages
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * تفسير ابن كثير مش محمّل في النسخة دي، لكن المستخدم ما كانش بيتقال له كده:
 * كان بيدوس سورة من ١١٤ ويلاقي فقرة ترخيص ويكي مصدر وبس — صفحة فاضية من غير رسالة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class TafsirMissingTest {

    @Test fun missingTafsirShowsAMessageNotAnEmptyLicencePage() {
        var wentBack = false
        val rows = TafsirPages.missing { wentBack = true }

        assertTrue("لازم يكون فيه صفوف تتعرض", rows.isNotEmpty())
        assertTrue("ممنوع صفحة فاضية فيها ترخيص وبس", rows.all { it.text == LibNote.TAFSIR }.not())
        assertTrue("لازم عنوان صريح للمستخدم", rows.any { it.text == TafsirPages.MISSING_TITLE })
        assertTrue("لازم سبب مكتوب", rows.any { it.text == TafsirPages.MISSING_BODY })
        assertTrue("لازم يكون فيه صف بلا نص فاضي", rows.none { it.text.isBlank() })

        val back = rows.firstOrNull { it.onClick != null }
        assertTrue("لازم طريق رجوع", back != null)
        back!!.onClick!!.invoke()
        assertTrue("الرجوع لازم ينفّذ فعلًا", wentBack)
    }

    @Test fun unreadableTafsirFileGivesNoRows() {
        // ملف تالف أو مش موجود: parse بيرجّع null، واللي بينادي هو اللي يقرر يعرض إيه
        assertNull(TafsirPages.parse(""))
        assertNull(TafsirPages.parse("{ ليس JSON صالحًا"))
        assertNull(TafsirPages.parse("""{"sections": []}"""))
    }
}
