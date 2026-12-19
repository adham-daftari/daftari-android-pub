package com.daftari.app.review

import android.content.Context
import com.daftari.app.data.Prefs

/**
 * ITM-0243 — حالة لكل مادة: مسودة / قيد المراجعة / معتمدة.
 *
 * قبل كده كان فيه «معتمد» Boolean في سجل المراجعة وبس، ومفيش حالة تُكتب وتُقرأ لكل مادة.
 * هنا الحالة بتتحفظ على الجهاز بمفتاح لكل مادة، وسجل المراجعة يفضل مصدر «معتمدة» لما
 * مفيش حالة محفوظة.
 *
 * ITM-0245 — البوابة: **الافتراضي إن أي مادة موجودة تفضل ظاهرة**. البوابة بتخفي بس
 * المادة اللي متحطّ عليها «مسودة» صراحةً، عشان ما تختفيش مواد من المستخدم من غير سبب.
 */
enum class MaterialState(val code: String, val label: String) {
    DRAFT("draft", "مسودة"),
    IN_REVIEW("review", "قيد المراجعة"),
    APPROVED("approved", "معتمدة");

    companion object {
        fun fromCode(code: String?): MaterialState? = values().firstOrNull { it.code == code }
    }
}

object MaterialStates {

    private fun key(id: String) = "mat_state_$id"

    /** الحالة المحفوظة صراحةً، أو null لو مفيش. */
    fun saved(ctx: Context, id: String): MaterialState? =
        MaterialState.fromCode(Prefs(ctx).getS(key(id)))

    /** يحفظ حالة المادة. */
    fun save(ctx: Context, id: String, state: MaterialState) {
        Prefs(ctx).putS(key(id), state.code)
    }

    /** يمسح الحالة المحفوظة فترجع المادة لسلوكها الافتراضي. */
    fun clear(ctx: Context, id: String) {
        Prefs(ctx).putS(key(id), null)
    }

    /**
     * الحالة الفعلية: المحفوظة لو موجودة، وإلا «معتمدة» لو سجل المراجعة بيعتبرها معتمدة،
     * وإلا «مسودة».
     */
    fun effective(ctx: Context, id: String, approvedInRegistry: Boolean): MaterialState =
        saved(ctx, id) ?: if (approvedInRegistry) MaterialState.APPROVED else MaterialState.DRAFT

    /**
     * ITM-0245: هل المادة تظهر في النسخة المنشورة؟
     * تظهر إلا لو المستخدم/المراجع حطّ عليها «مسودة» صراحةً.
     */
    fun isPublished(ctx: Context, id: String): Boolean = saved(ctx, id) != MaterialState.DRAFT

    /** عدّاد لكل حالة على مجموعة مواد — للوحة التغطية. */
    fun counts(ctx: Context, ids: List<String>, approvedIds: Set<String> = emptySet()): Map<MaterialState, Int> {
        val out = LinkedHashMap<MaterialState, Int>()
        for (s in MaterialState.values()) out[s] = 0
        for (id in ids) {
            val s = effective(ctx, id, id in approvedIds)
            out[s] = (out[s] ?: 0) + 1
        }
        return out
    }

    /** المواد الظاهرة فقط — للاستخدام عند العرض في النسخة المنشورة. */
    fun published(ctx: Context, ids: List<String>): List<String> = ids.filter { isPublished(ctx, it) }
}
