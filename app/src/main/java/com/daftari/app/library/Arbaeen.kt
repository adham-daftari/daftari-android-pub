package com.daftari.app.library

import android.content.Context

/**
 * مصدر واحد لكتاب «الأربعون النووية»: ملف المكتبة نفسه اللي الفهرس بيقراه.
 * كان قبل كده في `arbaeen.json` منفصل، وده كان بيعمل نسختين من نفس الكتاب —
 * واحدة في البحث وواحدة في شاشة القراءة.
 *
 * **١٤ ديسمبر ٢٠٢٦:** كان `catch { emptyList() }` بيسيب شاشة الأربعين وكروت المراجعة
 * فاضيين في سكوت، من غير ما المستخدم يعرف السبب. دلوقتي التحميل بيرجّع [Load]،
 * والشاشات بتفرّق بين «الملف مش موجود/مش مقروء» و«الملف موجود وفاضي» — الاتنين
 * بيقولوا للمستخدم حاجة صريحة بدل شاشة بيضا.
 */
object Arbaeen {
    const val FILE = "library/books/940_arbaeen-nawawiya.001.jsonl"

    data class Item(val title: String, val text: String)

    /** نتيجة التحميل. «مش موجود» حالة ليها رسالة، مش ليستة فاضية. */
    sealed class Load {
        data class Ok(val header: LibraryJson.Header?, val items: List<Item>) : Load()
        data class Missing(val reason: String) : Load()
    }

    fun load(ctx: Context): Load {
        val text = try {
            ctx.assets.open(FILE).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            return Load.Missing("ملف الأربعين النووية مش موجود في النسخة دي، فالشاشة دي فاضية.")
        }
        return try {
            val h = LibraryJson.headerOf(text)
            val items = LibraryJson.parse("940_arbaeen-nawawiya", text).items
                .map { Item(it.chapter.ifBlank { "الحديث" }, it.text) }
            if (items.isEmpty()) Load.Missing("ملف الأربعين النووية موجود بس فاضي — مفيش أحاديث تتعرض.")
            else Load.Ok(h, items)
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            Load.Missing("ملف الأربعين النووية مش مقروء: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    /** للتوافق: أي مستدعي مش محتاج الرسالة بياخد ليستة فاضية زي الأول. */
    fun items(ctx: Context): List<Item> = (load(ctx) as? Load.Ok)?.items ?: emptyList()
    fun header(ctx: Context): LibraryJson.Header? = (load(ctx) as? Load.Ok)?.header
}
