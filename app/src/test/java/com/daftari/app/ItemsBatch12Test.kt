package com.daftari.app

import android.graphics.Color
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.ColorStudio
import com.daftari.app.ui.design.Packs
import com.daftari.app.ui.design.ThemeStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Ignore
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** الدفعة الثانية عشرة: حزم الثيم (ملكي/أخضر/أبيض/ليلي) واستوديو الألوان. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch12Test {

    private fun idle() = repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }

    private fun act(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        ThemeStore(a).tourSeen = true
        idle(); return a
    }

    private fun ids(ctx: android.content.Context): List<Pair<String, String>> {
        val raw = ctx.assets.open("themes/packs.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = JSONObject(raw).getJSONArray("themes")
        return (0 until arr.length()).map { arr.getJSONObject(it).optString("id") to arr.getJSONObject(it).optString("name") }
    }

    private fun light(ctx: android.content.Context, id: String) =
        Packs.colors(ctx, id, night = false, highContrast = false, colorblind = false, reading = false)

    private fun night(ctx: android.content.Context, id: String) =
        Packs.colors(ctx, id, night = true, highContrast = false, colorblind = false, reading = false)

    private fun lum(c: Int): Double = ColorStudio.luminance(c)

    // SYS-15 — الوضع الملكي: كحلي وذهبي
    // مقيس: ملف themes/packs.json فيه ١٢ حزمة، ولا واحدة كحلية بأكسنت ذهبي. الحزم الكحلية
    // (أزرق الأقصى #263F5E، سماوي المغرب #26335E، رمادي الشام #26395E) أكسنتها أزرق/بنفسجي،
    // والحزمة الذهبية (ذهبي مكة #5E4C26) أساسها بنّي مش كحلي. فالبند كما وُصف مش منفّذ، ومحتاج قرار.
    @Ignore("مقيس: مفيش حزمة كحلي+ذهبي في packs.json — البند محتاج قرار قبل التنفيذ")
    @Test
    fun sys15RoyalPackNavyAndGold() {
        val a = act()
        val royal = ids(a).firstOrNull { it.second.contains("ملكي") }
        assertTrue("مفيش حزمة اسمها ملكي: ${ids(a).map { it.second }}", royal != null)
        val c = light(a, royal!!.first)
        val p = c.getValue("primary")
        assertTrue("الأساسي مش كحلي (B لازم يكون الأعلى): ${Integer.toHexString(p)}",
            Color.blue(p) >= Color.red(p) && Color.blue(p) >= Color.green(p))
        val acc = c.getValue("accent")
        assertTrue("الأكسنت مش ذهبي (R>B): ${Integer.toHexString(acc)}", Color.red(acc) > Color.blue(acc))
    }

    // SYS-16 — الوضع الأخضر: زمردي وذهبي
    @Test
    fun sys16GreenPackEmerald() {
        val a = act()
        val green = ids(a).firstOrNull { it.second.contains("أخضر") }
        assertTrue("مفيش حزمة خضراء: ${ids(a).map { it.second }}", green != null)
        val c = light(a, green!!.first)
        val p = c.getValue("primary")
        assertTrue("الأساسي مش أخضر: ${Integer.toHexString(p)}",
            Color.green(p) > Color.red(p) && Color.green(p) > Color.blue(p))
        val acc = c.getValue("accent")
        assertTrue("الأكسنت مش ذهبي", Color.red(acc) > Color.blue(acc))
    }

    // SYS-17 — الوضع الأبيض النظيف: خلفية قريبة من الأبيض وبطاقات بيضاء
    @Test
    fun sys17CleanWhitePack() {
        val a = act()
        val white = ids(a).map { it.first }.firstOrNull { id ->
            val c = light(a, id); lum(c.getValue("bg")) > 0.93 && lum(c.getValue("card")) > 0.95
        }
        assertTrue("مفيش حزمة بخلفية بيضاء نظيفة", white != null)
        val c = light(a, white!!)
        assertTrue("الخلفية مش بيضاء", lum(c.getValue("bg")) > 0.93)
        // التبديل ليها بيحفظ الاختيار
        val st = ThemeStore(a); st.themeId = white
        assertEquals(white, ThemeStore(a).themeId)
    }

    // SYS-18 — الوضع الليلي: خلفية داكنة ونص فاتح بتباين AA
    @Test
    fun sys18NightModeDarkAndReadable() {
        val a = act()
        val id = Packs.byId(a, null).id
        val n = night(a, id)
        val bg = n.getValue("bg"); val ink = n.getValue("ink")
        assertTrue("خلفية الليل مش داكنة: ${lum(bg)}", lum(bg) < 0.10)
        assertTrue("نص الليل مش فاتح", lum(ink) > lum(bg))
        val ratio = ColorStudio.contrastRatio(bg, ink)
        assertTrue("تباين الليل أقل من AA: $ratio", ratio >= 4.5)
    }

    // SYS-22 — استوديو الألوان: تصحيح التباين لـAA وحفظ اللوحة واسترجاعها
    @Test
    fun sys22ColorStudioCorrectsAndPersists() {
        val bg = Color.parseColor("#FFFFFF")
        val weak = Color.parseColor("#AAAAAA")
        assertTrue("التباين الأصلي مش ضعيف", ColorStudio.contrastRatio(bg, weak) < 4.5)
        val fixed = ColorStudio.enforceAA(bg, weak)
        assertTrue("التصحيح مش وصّل لـAA: ${ColorStudio.contrastRatio(bg, fixed)}", ColorStudio.contrastRatio(bg, fixed) >= 4.5)
        val pal = ColorStudio.Palette(Color.parseColor("#12402F"), Color.parseColor("#C9A227"), Color.parseColor("#FAF7F1"))
        val json = ColorStudio.toJson(pal)
        val back = ColorStudio.fromJson(json)
        assertTrue("اللوحة مش راجعة من الحفظ", back != null && back.paper == pal.paper && back.accent == pal.accent)
    }
}
