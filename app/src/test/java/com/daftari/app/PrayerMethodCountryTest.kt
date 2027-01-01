package com.daftari.app

import com.daftari.app.prayer.PrayerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ١ يناير ٢٠٢٧ — **البلد بيحدد طريقة الحساب، مش المسافة** (قرار Main).
 *
 * القاهرة↔عمّان ٥٠٠ كم وطريقتهم مختلفة، فأقرب مدينة مش بديل عن البلد. الاختبار ده بيقفل
 * الجدول: كل بلد معروف بيرجّع طريقته، وأي بلد مش في الجدول بيرجّع null (والشاشة بتحط
 * رابطة العالم الإسلامي + سطر تأكيد).
 */
class PrayerMethodCountryTest {

    @Test
    fun knownCountriesMapToTheirMethod() {
        assertEquals("EGYPTIAN", PrayerEngine.methodForCountry("مصر"))
        assertEquals("UMM_AL_QURA", PrayerEngine.methodForCountry("السعودية"))
        assertEquals("UMM_AL_QURA", PrayerEngine.methodForCountry("الإمارات"))
        assertEquals("KARACHI", PrayerEngine.methodForCountry("باكستان"))
        assertEquals("NORTH_AMERICA", PrayerEngine.methodForCountry("أمريكا"))
        assertEquals("NORTH_AMERICA", PrayerEngine.methodForCountry("كندا"))
        assertEquals("MUSLIM_WORLD_LEAGUE", PrayerEngine.methodForCountry("إندونيسيا"))
    }

    @Test
    fun englishCountryNamesWorkToo() {
        assertEquals("EGYPTIAN", PrayerEngine.methodForCountry("Egypt"))
        assertEquals("UMM_AL_QURA", PrayerEngine.methodForCountry("Saudi Arabia"))
        assertEquals("NORTH_AMERICA", PrayerEngine.methodForCountry("Canada"))
    }

    @Test
    fun unknownCountryIsNullNotAGuess() {
        assertNull(PrayerEngine.methodForCountry("اليمن"))
        assertNull(PrayerEngine.methodForCountry(""))
        assertNull(PrayerEngine.methodForCountry(null))
        assertNull(PrayerEngine.methodForCountry("لبنان"))
    }

    @Test
    fun defaultIsNeutralNotEgyptian() {
        assertEquals("MUSLIM_WORLD_LEAGUE", PrayerEngine.DEFAULT_METHOD)
    }

    @Test
    fun citiesInTheAppMapToTheirCountry() {
        assertEquals("مصر", PrayerEngine.countryOfCity("القاهرة"))
        assertEquals("مصر", PrayerEngine.countryOfCity("أسوان"))
        assertEquals("السعودية", PrayerEngine.countryOfCity("الرياض"))
        assertEquals("الإمارات", PrayerEngine.countryOfCity("دبي"))
        assertEquals("الأردن", PrayerEngine.countryOfCity("عمّان"))
        assertNull(PrayerEngine.countryOfCity("مدينة مش في القايمة"))
    }
}
