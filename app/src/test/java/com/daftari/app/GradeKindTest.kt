package com.daftari.app

import com.daftari.app.library.GradeKind
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * تصنيف نوع الدرجة — التمييز في الشاشة مبني عليه، فلو التصنيف غلط «ضعيف» هيتلون
 * كلون «صحيح». الاختبار بيقيس الحالات اللي بتظهر فعلًا في `library2/adhkar.json`.
 */
class GradeKindTest {

    @Test
    fun weakTypesAreWeak() {
        for (g in listOf("ضعيف", "ضَعِيف", "ضعيف جدًا", "شديد الضعف", "موضوع", "منكر", "باطل", "متروك", "شاذ")) {
            assertEquals("«$g» لازم تتصنّف ضعيفة", GradeKind.Kind.WEAK, GradeKind.of(g))
        }
    }

    @Test
    fun soundTypesAreSound() {
        for (g in listOf("صحيح", "حسن", "حسن صحيح", "صحيح لغيره", "متفق عليه")) {
            assertEquals("«$g» لازم تتصنّف مقبولة", GradeKind.Kind.SOUND, GradeKind.of(g))
        }
    }

    @Test
    fun unknownIsOther() {
        for (g in listOf("", "  ", "الدرجة تحت المراجعة", "لا يوجد")) {
            assertEquals("«$g» لازم تكون OTHER", GradeKind.Kind.OTHER, GradeKind.of(g))
        }
    }

    @Test
    fun markerOnlyOnWeak() {
        assertEquals("⚠ ", GradeKind.marker(GradeKind.Kind.WEAK))
        assertEquals("", GradeKind.marker(GradeKind.Kind.SOUND))
        assertEquals("", GradeKind.marker(GradeKind.Kind.OTHER))
    }
}
