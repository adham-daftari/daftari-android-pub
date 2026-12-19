package com.daftari.app

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Paths
import com.daftari.app.library.PathsScreen
import com.daftari.app.library.SourcesNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * إثبات الحاجتين مع بعض على ٣٢٠dp@١٦٠٪: **كارت مسار فيه إحالة بالرقمين** + **سطر التنزيل تحته**.
 *
 * الكارت بيتبني بـ`PathsScreen.cardFor` — **نفس الدالة اللي الشاشة بتستخدمها**، مش نسخة مبنية
 * بالإيد. ومقياس الخط ١٦٠٪ بيتطبق بـ`createConfigurationContext` (مش `setFontScale`،
 * لأنه ما بيغيّرش الـconfig اللي بنقيس عليه — قياس ٢٠٢٦-١٢-١٣ ٠٠:٣٨).
 *
 * دي رندر من الكود (Robolectric) مش من جهاز — تخطيط ومسافات وألوان، مش تشكيل عربي.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xxhdpi")
class PathsCardNoteRenderTest {

    private val base get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** كونтекست بمقياس خط ١٦٠٪ — التكبير الحقيقي للنص. */
    private fun ctx160(): android.content.Context {
        val cfg = Configuration(base.resources.configuration)
        cfg.fontScale = 1.6f
        return base.createConfigurationContext(cfg)
    }

    private fun texts(v: View, out: MutableList<TextView>) {
        if (v is TextView) out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
    }

    @Test
    fun cardWithTwoNumberCitationAndNoteAt320x160() {
        val ctx = ctx160()
        val d = ctx.resources.displayMetrics.density
        val entry = Paths.load(ctx).flatMap { it.entries }.first { it.citation?.usable == true }

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
            setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
        }
        col.addView(PathsScreen.cardFor(ctx, entry))
        col.addView(SourcesNote.view(ctx) { })

        val wPx = (320 * d).toInt()
        col.measure(
            View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        col.layout(0, 0, col.measuredWidth, col.measuredHeight)

        val all = ArrayList<TextView>()
        texts(col, all)
        val joined = all.joinToString("\n") { it.text?.toString() ?: "" }
        // الإحالة بالرقمين، والكلمتين معاهم — مش رقمين عريانين.
        assertTrue("الإحالة فيها «حديث»: $joined", joined.contains("حديث"))
        assertTrue("الإحالة فيها «ترقيم متصل»", joined.contains("ترقيم متصل"))
        assertTrue("اسم المجموعة ظاهر", joined.contains(entry.citation!!.collection))
        // سطر التنزيل مرة واحدة
        assertEquals("سطر التنزيل مرة واحدة",
            1, all.count { it.text?.toString() == SourcesNote.TANZIL_LINE })
        assertEquals("«المصادر» مرة واحدة", 1, all.count { it.text?.toString() == SourcesNote.LINK_WORD })
        // ومفيش نص بره عرض الكارت (قصّ)
        // **القص مش «عرض السطر الواحد أكبر من الخانة»** — النص بيلف. القص هو:
        // سطر واحد أوسع من المتاح، أو `ellipsize` مظبوط.
        // (الفحص الأول قاس عرض النص كسطر واحد وفشل على أي نص بيلف — نفس غلط الشريط.)
        val overflow = ArrayList<String>()
        for (t in all) {
            if (t.text.isNullOrBlank()) continue
            val avail = (t.width - t.paddingLeft - t.paddingRight).toFloat()
            val lay = t.layout ?: continue
            for (line in 0 until lay.lineCount) {
                if (lay.getLineWidth(line) > avail + 1) overflow.add("«${t.text}» سطر $line ${lay.getLineWidth(line).toInt()} > ${avail.toInt()}")
            }
            if (t.ellipsize != null) overflow.add("«${t.text}» فيه ellipsize")
        }
        assertTrue("قصّ في النص: $overflow", overflow.isEmpty())

        val b = Bitmap.createBitmap(col.measuredWidth, col.measuredHeight, Bitmap.Config.ARGB_8888)
        col.draw(Canvas(b))
        File("/downloads/paths-card-and-note-320x160.png").outputStream().use {
            b.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        b.recycle()
        assertTrue("الرندر اتعمل", File("/downloads/paths-card-and-note-320x160.png").length() > 5000)
    }

    /**
     * `ruqya#43` بالتحديد: مفيش `citation` فالشاشة بتعرض `source` زي ما هو،
     * و**«· سنني ٣٣٨٨» اختفت** (paths-v13) — آخر مدخل كان بيطلّع رمز داخلي للمستخدم.
     */
    @Test
    fun ruqya43FallsBackToSourceWithoutInternalToken() {
        val ctx = ctx160()
        val d = ctx.resources.displayMetrics.density
        val path = Paths.load(ctx).first { it.name == "ruqya" }
        val entry = path.entries.first { it.id == 43 }
        assertTrue("ruqya#43 المفروض بلا citation", entry.citation?.usable != true)
        assertTrue("«سنني» لسه في النص: ${entry.source}", !entry.source.contains("سنني"))

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
            setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
        }
        col.addView(PathsScreen.cardFor(ctx, entry))
        col.addView(SourcesNote.view(ctx) { })
        col.measure(
            View.MeasureSpec.makeMeasureSpec((320 * d).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        col.layout(0, 0, col.measuredWidth, col.measuredHeight)
        val all = ArrayList<TextView>()
        texts(col, all)
        val joined = all.joinToString("\n") { it.text?.toString() ?: "" }
        assertTrue("«سنني» ظهر على الشاشة", !joined.contains("سنني"))
        assertTrue("سطر المصدر ظاهر", joined.contains("أبو داود"))
        val b = Bitmap.createBitmap(col.measuredWidth, col.measuredHeight, Bitmap.Config.ARGB_8888)
        col.draw(Canvas(b))
        File("/downloads/paths-ruqya43-and-note-320x160.png").outputStream().use {
            b.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        b.recycle()
        assertTrue("الرندر اتعمل", File("/downloads/paths-ruqya43-and-note-320x160.png").length() > 5000)
    }
}
