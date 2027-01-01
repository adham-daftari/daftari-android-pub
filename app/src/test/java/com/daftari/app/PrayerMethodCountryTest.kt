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
 *
 * **١ يناير ٢٠٢٧ — المفتاح بقى ISO2 مش الاسم.** الاسم النصي بيتغيّر (بريطانيا/المملكة
 * المتحدة · أمريكا/الولايات المتحدة)، والكود الثابت لأ. الاختبار بيحرس ده: الأسماء
 * **مش** بتشتغل، والأكواد هي اللي بتشتغل.
 */
class PrayerMethodCountryTest {

    @Test
    fun knownCountriesMapToTheirMethod() {
        assertEquals("EGYPTIAN", PrayerEngine.methodForCountry("EG"))
        assertEquals("UMM_AL_QURA", PrayerEngine.methodForCountry("SA"))
        assertEquals("UMM_AL_QURA", PrayerEngine.methodForCountry("AE"))
        assertEquals("KARACHI", PrayerEngine.methodForCountry("PK"))
        assertEquals("NORTH_AMERICA", PrayerEngine.methodForCountry("US"))
        assertEquals("NORTH_AMERICA", PrayerEngine.methodForCountry("CA"))
        assertEquals("MUSLIM_WORLD_LEAGUE", PrayerEngine.methodForCountry("ID"))
    }

    @Test
    fun isoIsCaseInsensitiveAndTrimmed() {
        assertEquals("EGYPTIAN", PrayerEngine.methodForCountry("eg"))
        assertEquals("EGYPTIAN", PrayerEngine.methodForCountry(" EG "))
    }

    /** الأسماء ما بقتش مفتاح: لو رجعت طريقة بالاسم، يبقى فيه جسر خفي لازم يتشال. */
    @Test
    fun countryNamesAreNotKeysAnymore() {
        assertNull(PrayerEngine.methodForCountry("مصر"))
        assertNull(PrayerEngine.methodForCountry("Egypt"))
        assertNull(PrayerEngine.methodForCountry("Saudi Arabia"))
    }

    @Test
    fun unknownCountryIsNullNotAGuess() {
        assertNull(PrayerEngine.methodForCountry("YE"))
        assertNull(PrayerEngine.methodForCountry(""))
        assertNull(PrayerEngine.methodForCountry(null))
        assertNull(PrayerEngine.methodForCountry("LB"))
    }

    @Test
    fun defaultIsNeutralNotEgyptian() {
        assertEquals("MUSLIM_WORLD_LEAGUE", PrayerEngine.DEFAULT_METHOD)
    }

    /** المدينة بترجّع كود البلد، والاسم مش مفتاح. */
    @Test
    fun citiesInTheAppMapToTheirCountry() {
        assertEquals("EG", PrayerEngine.isoOfCity("القاهرة"))
        assertEquals("EG", PrayerEngine.isoOfCity("أسوان"))
        assertEquals("SA", PrayerEngine.isoOfCity("الرياض"))
        assertEquals("AE", PrayerEngine.isoOfCity("دبي"))
        assertEquals("JO", PrayerEngine.isoOfCity("عمّان"))
        assertNull(PrayerEngine.isoOfCity("مدينة مش في القايمة"))
    }

    /** الكود اللي بترجّعه المدينة بيتحوّل لطريقة فعلًا — الحلقة كاملة. */
    @Test
    fun cityIsoFeedsTheMethodTable() {
        assertEquals("EGYPTIAN", PrayerEngine.methodForCountry(PrayerEngine.isoOfCity("القاهرة")))
        assertEquals("UMM_AL_QURA", PrayerEngine.methodForCountry(PrayerEngine.isoOfCity("الرياض")))
    }
}
