package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Adhkar2
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * بابان بيتطابق عنوانهما بعد شيل الحركات = المستخدم بيشوف بابين بنفس الاسم.
 * الفرق في الحركات ما بيترندرش، فالعين مش هتشوف فرق، والقارئ هيحسبهم باب واحد مكرر.
 *
 * **مقيس ١٤ ديسمبر ٢٠٢٦:** الاختبار ده **بيفشل** على الحزمة الحالية `library2/adhkar.json`
 * (v39, 132 مجموعة) بزوج واحد:
 *   «الاستغفار والتوبة» (5 مداخل, ch-005, app_category)
 *   «الاستِغْفَارُ والتَّوبَةُ» (6 مداخل, ch-129, hisn_chapter)
 * اتسجّل بـ`@Ignore` لحد ما المدقق الديني يحسم اسم البابين (قرار ١٤ ديسمبر: تغيير المحتوى
 * قراره، مش قراري). **لما يتصلّح، شيل `@Ignore` وامسح السطر ده** — الاختبار بعدها هو اللي
 * يمنع رجوع التعارض.
 *
 * نفس الفحص شغّال وقت التحميل في `Adhkar2.groups`: بيسجّل التعارض في سجل الأعطال بصوت عالي
 * وما بيرميش استثناء، لأن التطبيق ما بيقعش عشان تعارض بيانات.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class AdhkarTitleCollisionTest {

    @Ignore("يفشل على v39: «الاستغفار والتوبة» ch-005 و«الاستِغْفَارُ والتَّوبَةُ» ch-129 بيتطابقوا بعد شيل الحركات — بانتظار قرار المدقق (١٤ ديسمبر ٢٠٢٦)")
    @Test
    fun noTwoChaptersShowTheSameName() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val groups = Adhkar2.groups(ctx)
        assertTrue("حزمة الأذكار ما اتفكّتش — مش معنى ده إن مفيش تعارض", groups.isNotEmpty())
        val collisions = Adhkar2.titleCollisions(groups)
        val detail = collisions.joinToString(" | ") { (a, b) ->
            "\"" + a.titleClean.ifBlank { a.name } + "\" (" + a.entries.size + ") == \"" +
                b.titleClean.ifBlank { b.name } + "\" (" + b.entries.size + ")"
        }
        assertTrue("بابان بنفس الاسم بعد شيل الحركات: $detail", collisions.isEmpty())
    }

    /** الفحص نفسه لازم يشتغل: عنوانان متطابقان لازم يتلقطوا، والمختلفين لأ. */
    @Test
    fun theCheckItselfCatchesAndIgnores() {
        assertTrue(
            Adhkar2.titleKey("الاستغفار والتوبة") == Adhkar2.titleKey("الاستِغْفَارُ والتَّوبَةُ")
        )
        assertTrue(
            Adhkar2.titleKey("أذكار الصباح والمساء") != Adhkar2.titleKey("الصباح والمساء")
        )
    }
}
