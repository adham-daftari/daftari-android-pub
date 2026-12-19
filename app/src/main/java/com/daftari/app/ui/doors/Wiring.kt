package com.daftari.app.ui.doors

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.ui.design.DesignTokens

/**
 * الرسم الواحد للتنقل: كل شاشة مسلَّمة مسجَّلة هنا باسم واحد.
 * الشاشة بتتفتح بالاسم (fqcn) عن طريق Reflection، فمفيش `when` طويلة
 * ولا اعتماد على كلاس شاشة معيّن في الكومبايل.
 *
 * الشاشات اللي ليها نسختين (قشرة + نسخة حيّة) سجّلنا الحيّة بس،
 * والقشرة اتشالت. اللي لسه قشرة بلا نسخة حيّة متسجّلة باسمها وجنبها «(قشرة)».
 */
object Wiring {

    data class E(val fqcn: String, val label: String, val group: String, val b5: Int, val want: String = "", val badge: String = "")

    val all: List<E> = listOf(
        E("com.daftari.app.blk2.S50Live", "الإعدادات", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S51Live", "إعدادات السبحة", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S48Live", "المهام والأوراد", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S45Live", "الممارسة", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S43Live", "الدروس", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S44Live", "المسارات", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S58Live", "التغطية", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S42Live", "الحديث", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S47Live", "البودكاست", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S46Live", "المجتمع", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S57Live", "التصحيحات", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S59Live", "سجل الأعطال", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S60Live", "الأدمن", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S41Live", "الإشارات والآيات", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S53Privacy", "الخصوصية", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S54About", "عن دفتري", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S55Sources", "المصادر", "شاشات 41–60", -1),
        E("com.daftari.app.blk2.S56Licenses", "التراخيص", "شاشات 41–60", -1),
        E("com.daftari.app.ui.blk3.S61Screen", "مراجعة المزيد", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S62Screen", "استوديو الألوان", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S63Screen", "الأنماط والخطوط", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S64Screen", "حزم الواجهة", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S65Screen", "المعرض", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S66Screen", "الرسوم", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S67Screen", "أدوات النص", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S68Screen", "أدواتي", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S69Screen", "أهدافي", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S70Screen", "أسبوعي الإيماني", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S71Screen", "أيام الصيام", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S72Screen", "أقرب المساجد", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S73Screen", "الإسناد", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S74Screen", "الفتاوى", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S75Screen", "الطاعات", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S76Screen", "الرخصة", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S77Screen", "الاستواء", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S78Screen", "الصلاة الحاضرة", "شاشات 61–79", -1),
        E("com.daftari.app.ui.blk3.S79Screen", "الطباعة", "شاشات 61–79", -1),
        E("com.daftari.app.build.blk4.B4ZakatLive", "حاسبة الزكاة", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4CalcLive", "الحاسبة", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4SabhaLive", "السبحة", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4TimersLive", "المؤقتات", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4HijriLive", "التقويم الهجري", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4NotifLive", "الإشعارات", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4ToolsSettingsLive", "إعدادات الأدوات", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4FamilyLive", "الأسرة", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4InheritLive", "المواريث", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4Dua", "الدعاء", "شاشات 80–98", -1, "", "قيد البناء"),
        E("com.daftari.app.build.blk4.B4ToolsHubLive", "لوحة الأدوات", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4Dialogs", "الحوارات", "شاشات 80–98", -1, "", "قيد البناء"),
        E("com.daftari.app.build.blk4.B4SuraReaderLive", "قارئ السورة", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4Adhkar", "الأذكار", "شاشات 80–98", -1, "", "قيد البناء"),
        E("com.daftari.app.build.blk4.B4LocationLive", "الموقع", "شاشات 80–98", -1),
        E("com.daftari.app.build.blk4.B4SuraIndexLive", "فهرس السور", "شاشات 80–98", -1),
        E("com.daftari.app.library.Adhkar2Screen", "الأذكار", "شاشات 22–25", -1),
        E("com.daftari.app.library.AdhkarBabScreen", "أذكار الصباح والمساء", "شاشات 22–25", -1, "الصباح والمساء"),
        E("com.daftari.app.library.AdhkarBabScreen", "أذكار النوم", "شاشات 22–25", -1, "نوم"),
        E("", "الدعاء والرقية", "شاشات 26–40", 26),
        E("", "إعدادات الأذكار", "شاشات 26–40", 27),
        E("", "الأذان", "شاشات 26–40", 28),
        E("", "فهرس السور", "شاشات 26–40", 29),
        E("", "قارئ السورة", "شاشات 26–40", 30),
        E("", "التفاسير", "شاشات 26–40", 31),
        E("", "الإشعارات", "شاشات 26–40", 32),
        E("", "البحث", "شاشات 26–40", 34),
        E("", "البحث الشامل", "شاشات 26–40", 35),
        E("", "المكتبة", "شاشات 26–40", 36),
        E("", "أقسام المكتبة", "شاشات 26–40", 37),
        E("", "بطاقات المعرفة", "شاشات 26–40", 38),
        E("", "الكنز", "شاشات 26–40", 39),
        E("", "النصوص", "شاشات 26–40", 40),
    )

    val groups: List<Pair<String, List<E>>> =
        all.groupBy { it.group }.toList()

    fun find(id: String): E? = all.firstOrNull { it.fqcn == id }

    /** يفتح أي شاشة بالاسم. يرجع false لو الكلاس مش موجود أو مش Fragment. */
    fun instantiate(ctx: android.content.Context, id: String): Fragment? {
        val e = find(id) ?: return null
        if (e.b5 >= 0) return B5HostFragment().apply {
            arguments = Bundle().apply { putInt("b5_id", e.b5) }
        }
        // شاشات بتاخد اسم باب من البيانات نفسها: بنحلّ الاسم من الحزمة وقت الفتح،
        // مش بنكتبه في الكود. لو الباب مش موجود في البيانات الشاشة ما بتتفتحش
        // بدل ما تفتح فاضية.
        if (e.want.isNotEmpty()) {
            val g = try {
                val all = com.daftari.app.library.Adhkar2.groups(ctx)
                all.firstOrNull { it.name == e.want }
            } catch (t: Throwable) { null }
            return g?.let { com.daftari.app.library.AdhkarBabScreen.make(it.name) }
        }
        return try {
            Class.forName(e.fqcn).getDeclaredConstructor().newInstance() as? Fragment
        } catch (t: Throwable) {
            null
        }
    }

    /** كل الشاشات اللي الكلاس بتاعها مش موجود فعلاً في الـAPK. */
    fun missing(): List<String> = all.filter { it.b5 < 0 }.mapNotNull { e ->
        try { Class.forName(e.fqcn); null } catch (t: Throwable) { e.fqcn }
    }
}

/** مضيف شاشات blk5: بانيها View مش Fragment، فبنغلّفه هنا. */
class B5HostFragment : Fragment() {
    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val id = arguments?.getInt("b5_id", -1) ?: -1
        val ctx = requireContext()
        return try {
            com.daftari.app.build.blk5.B5Screens.of(id)?.let { it.build(ctx) }
                ?: msg(ctx, "شاشة " + id + " مش موجودة في السجل")
        } catch (t: Throwable) {
            msg(ctx, "شاشة " + id + " مش قادرة تتبني")
        }
    }

    private fun msg(ctx: android.content.Context, s: String): View =
        TextView(ctx).apply {
            text = s
            gravity = Gravity.CENTER
            setTextColor(DesignTokens.CARD)
            textSize = 16f
        }
}

/**
 * فهرس الشاشات: قائمة واحدة مجمّعة بالحِزم. دي الشاشة اللي بتوصّل
 * لأي شاشة مش موصولة من البار السفلي، وبتمنع إن حد يتوه.
 */
