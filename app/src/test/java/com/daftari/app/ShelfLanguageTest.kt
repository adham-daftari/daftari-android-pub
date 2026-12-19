package com.daftari.app

import com.daftari.app.library.SHELF_HADITH_NOTE
import com.daftari.app.library.SHELF_RIJAL_MISSING
import com.daftari.app.library.SHELF_USUL_NOTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** نصوص الرفوف: فصحى بلا عامية، والنص اللاتيني معزول كوحدة واحدة (قرار ٣.٥٠.١). */
class ShelfLanguageTest {

    private val notes = listOf(SHELF_USUL_NOTE, SHELF_HADITH_NOTE, SHELF_RIJAL_MISSING)
    private val colloquial = listOf("مفيش", "مش ", "حاجة", "كده", "بتاع", "زي ما")

    @Test fun shelfNotesHaveNoColloquialWords() {
        notes.forEach { n ->
            colloquial.forEach { w ->
                assertTrue("لازم فصحى: لقيت «$w» في «$n»", !n.contains(w))
            }
        }
    }

    @Test fun rijalNoteIsFormalAndRecordedAsMissing() {
        assertEquals(
            "كتب الرجال (تراجم الرواة وأحوالهم): لم تُضف بعد، وتحتاج إلى مرجع. لا يوجد في التطبيق مصدر مرخّص لها، ولا نكتبها من عندنا.",
            SHELF_RIJAL_MISSING
        )
    }

    @Test fun latinNameWithParenthesesIsIsolatedAsOneUnit() {
        val out = U.bidi("بيانات fawazahmed0 (CC0)، وسم الجامع")
        assertTrue("المقطع كله لازم يكون جوه عزل واحد: «$out»", out.contains("\u2066fawazahmed0 (CC0)\u2069"))
    }

    @Test fun parenthesisedLatinLinkIsIsolatedWhole() {
        val out = U.bidi("من (github.com/foo/bar)، وهنا")
        assertTrue("الأقواس لازم تدخل العزل مع الرابط: «$out»", out.contains("\u2066(github.com/foo/bar)\u2069"))
    }

    @Test fun libraryNeverAttributesDecisionsToTheUser() {
        val dir = java.io.File("src/main/java/com/daftari/app/library")
        val banned = listOf("صاحب المشروع", "بقرار المستخدم", "بقرارك", "بطلبك", "حسب طلبك", "بناءً على طلبك", "مستبعد بطلب")
        val literal = Regex("\"([^\"\\\\\n]|\\\\.)*\"")
        val hits = mutableListOf<String>()
        dir.listFiles { f -> f.name.endsWith(".kt") }?.forEach { f ->
            literal.findAll(f.readText()).forEach { m ->
                banned.forEach { w -> if (m.value.contains(w)) hits.add("${f.name}: «$w» في ${m.value}") }
            }
        }
        assertTrue("نسبة قرار للمستخدم بدون نص من رسالته: ${hits.joinToString(" | ")}", hits.isEmpty())
    }

    @Test fun everyLibraryStringLiteralIsFormal() {
        val dir = java.io.File("src/main/java/com/daftari/app/library")
        assertTrue("مجلد المكتبة غير موجود: ${dir.absolutePath}", dir.isDirectory)
        val words = listOf("مفيش", "مش", "حاجة", "كده", "بتاع", "زي ما")
        val pats = words.associateWith {
            Regex("(?<![\\u0621-\\u064A])" + Regex.escape(it) + "(?![\\u0621-\\u064A])")
        }
        val literal = Regex("\"([^\"\\\\\n]|\\\\.)*\"")
        val hits = mutableListOf<String>()
        dir.listFiles { f -> f.name.endsWith(".kt") }?.forEach { f ->
            val src = f.readText()
            literal.findAll(src).forEach { m ->
                val t = m.value
                pats.forEach { (w, p) -> if (p.containsMatchIn(t)) hits.add("${f.name}: «$w» في $t") }
            }
        }
        assertTrue("عامية في نصوص المكتبة: ${hits.joinToString(" | ")}", hits.isEmpty())
    }

    @Test fun arabicOnlyTextIsUntouched() {
        val t = "سورة الهمزة، آية ٥ — نص عربي فقط"
        assertEquals(t, U.bidi(t))
    }
}
