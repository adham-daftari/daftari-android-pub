package com.daftari.app

import com.daftari.app.prayer.SoundPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ITM-0158 — مدير الصوتيات المركزي.
 *
 * القاعدة اللي البند بيطلبها: صوت بلا سطر ترخيص مايتشغّلش، والقرار في مكان واحد
 * مش في كل شاشة. الاختبار بيثبت القاعدة على الحالتين، وبيثبت إن **غياب الجدول
 * كله** معناه صمت — مش معناه إن كل حاجة مسموحة.
 */
class SoundPolicyTest {

    @After
    fun clear() { SoundPolicy.install(emptyList()) }

    @Test
    fun withNoLicenceTableNothingPlays() {
        SoundPolicy.install(emptyList())
        assertFalse("ملف موجود بس مفيش ترخيص = مرفوض", SoundPolicy.mayPlay("tasbih_tick", true))
        assertFalse(SoundPolicy.hasTable())
    }

    @Test
    fun aSoundWithALicenceRowAndAFilePlays() {
        SoundPolicy.install(listOf(SoundPolicy.Licensed("tasbih_tick", "cc-by-4.0", "مصدر الصوت")))
        assertTrue(SoundPolicy.mayPlay("tasbih_tick", true))
        assertTrue(SoundPolicy.hasTable())
    }

    @Test
    fun aLicensedSoundWithoutItsFileDoesNotPlay() {
        SoundPolicy.install(listOf(SoundPolicy.Licensed("tasbih_tick", "cc-by-4.0", "مصدر الصوت")))
        assertFalse("الترخيص موجود والملف لا", SoundPolicy.mayPlay("tasbih_tick", false))
    }

    @Test
    fun aDifferentSoundIsNotCoveredBySomeoneElsesRow() {
        SoundPolicy.install(listOf(SoundPolicy.Licensed("tasbih_tick", "cc-by-4.0", "مصدر الصوت")))
        assertFalse(SoundPolicy.mayPlay("adhkar_other", true))
    }

    @Test
    fun theRefusalReasonIsDifferentForMissingFileAndMissingLicence() {
        SoundPolicy.install(emptyList())
        assertEquals("مفيش سطر ترخيص للصوت ده", SoundPolicy.reason("x", true))
        assertEquals("الملف غير موجود على الجهاز", SoundPolicy.reason("x", false))
        SoundPolicy.install(listOf(SoundPolicy.Licensed("x", "l", "a")))
        assertEquals("", SoundPolicy.reason("x", true))
    }

    @Test
    fun theLicenceRowIsReadableForAttribution() {
        SoundPolicy.install(listOf(SoundPolicy.Licensed("x", "cc-by-4.0", "فلان")))
        assertEquals("cc-by-4.0", SoundPolicy.licenceOf("x")?.licenceId)
        assertEquals("فلان", SoundPolicy.licenceOf("x")?.attribution)
    }
}
