package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Adhkar2
import com.daftari.app.ui.adhkar.AdhkarStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * مصدر واحد للأذكار.
 *
 * **١٤ ديسمبر ٢٠٢٦:** كان فيه ملفين — `assets/adhkar.json` (١٣٢ بابًا · ٢٦٧ ذكرًا) و
 * `library2/adhkar.json` (١٣٤ بابًا · ٣٠٣ ذكر). شاشتين بيعرضوا رقمين مختلفين لنفس الأذكار.
 * اتوحّد المصدر على `library2` عن طريق [Adhkar2]، والملف القديم بقى بلا قارئ.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class AdhkarStoreTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test fun everyAdhkarScreenReadsTheSameSource() {
        AdhkarStore.reset()
        val groups = Adhkar2.groups(ctx)
        assertTrue("الحزمة فاضية أو الفك فشل: ${Adhkar2.lastError}", groups.isNotEmpty())

        val sections = AdhkarStore.get(ctx)
        assertEquals("عدد الأبواب في الشاشة لازم يساوي عدد الأبواب في المصدر", groups.size, sections.size)

        val bad = mutableListOf<String>()
        groups.forEachIndexed { i, g ->
            val s = sections[i]
            val title = g.titleClean.ifBlank { g.name }
            if (s.title != title) bad.add("باب $i: «${s.title}» ≠ «$title»")
            if (s.items.size != g.entries.size) bad.add("باب «$title»: ${s.items.size} ذكرًا ≠ ${g.entries.size}")
            if (s.items.any { it.text.isBlank() }) bad.add("باب «$title»: ذكر بنص فاضي")
            if (s.items.any { it.repeat < 1 }) bad.add("باب «$title»: تكرار أقل من ١")
        }
        assertTrue("الأذكار مش من مصدر واحد:\n" + bad.take(6).joinToString("\n"), bad.isEmpty())
    }

    @Test fun noScreenReadsTheLegacyAdhkarAsset() {
        val root = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("مفيش مجلد مصدر")
        val bad = root.walkTopDown().filter { it.extension == "kt" }
            .filter { it.readText().contains("\"adhkar.json\"") }
            .map { it.name }.toList()
        assertTrue("كود لسه بيقرا الملف القديم: " + bad.joinToString("، "), bad.isEmpty())
    }

    @Test fun repeatIsReadFromTheSourceNeverInvented() {
        assertEquals(1, AdhkarStore.repeatOf(""))
        assertEquals(100, AdhkarStore.repeatOf("مائة مرة"))
        assertEquals(3, AdhkarStore.repeatOf("٣ مرات"))
        assertEquals(7, AdhkarStore.repeatOf("7"))
        assertEquals(1, AdhkarStore.repeatOf("يقال عند كل صلاة"))
    }

    @Test fun noAdhkarScreenClaimsTheContentIsUnavailable() {
        val root = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("مفيش مجلد مصدر")
        val bad = root.walkTopDown().filter { it.extension == "kt" }
            .filter { it.readText().contains("محتوى الأذكار غير متاح في هذه النسخة") }
            .map { it.name }.toList()
        assertTrue("شاشات لسه بتقول إن المحتوى غير متاح: " + bad.joinToString("، "), bad.isEmpty())

        // والمحتوى فعلًا متاح من المصدر الوحيد — الرسالة كانت بتقول «مش متاح» وهو موجود
        AdhkarStore.reset()
        assertTrue("الشاشة هتفضل فاضية لو المصدر فشل: ${Adhkar2.lastError}", AdhkarStore.get(ctx).isNotEmpty())
    }

    @Test fun wirdSectionsResolveToRealGroups() {
        // نفس الثلاثة اللي في Adhkar2Screen.WIRD_SECTIONS — لو عنوانهم اتغيّر في الحزمة،
        // الورد هيرجع ٠/٠ بصمت، فبنفشل هنا بدل ما يختفي من الشاشة.
        val wants = listOf("الصباح والمساء", "قبل النوم", "بعد السلام")
        val titles = Adhkar2.groups(ctx).map { it.titleClean.ifBlank { it.name } }
        val missing = wants.filter { w -> titles.none { it.contains(w) } }
        assertTrue("أبواب الورد مش لاقية عنوانها في الحزمة: " + missing.joinToString("، "), missing.isEmpty())
    }
}
