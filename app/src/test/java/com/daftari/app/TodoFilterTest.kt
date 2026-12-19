package com.daftari.app

import com.daftari.app.data.Todo
import com.daftari.app.data.TodoStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * فلتر شاشة المهام — **حالة فعلية، مش قراءة كود** (١٥ ديسمبر ٢٠٢٦).
 *
 * الشك كان إن فلتر «اليوم» بيطلّع فاضي. الفلتر نفسه في `TodoStore.filter` (`:42-48`):
 * `end = today`، والشرط `!dueDate.isAfter(end)` — يعني المفروض يضمّ المستحق النهارده
 * والمتأخر واللي بلا تاريخ، ويستبعد اللي لسه جاي. التست ده بيثبت السلوك ده على قائمة
 * مهام مبنية جوّاه، وبيثبت كمان إن الفلتر **مش بيرجّع فاضي** لما فيه مهام مستحقة.
 *
 * **كتبته، ومش متأكد إنه بيتنفّذ** — التشغيل عند الباني (`testReleaseUnitTest`).
 */
class TodoFilterTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 15)

    private fun t(id: String, due: String, done: Boolean = false) =
        Todo(id, "مهمة $id", due, -1, 1, done, today.toString())

    private fun due(list: List<Todo>) = list.map { it.id }.sorted()

    @Test fun todayFilterIsNotEmptyWhenSomethingIsDueToday() {
        val all = listOf(
            t("today", today.toString()),
            t("tomorrow", today.plusDays(1).toString()),
            t("later", today.plusDays(20).toString())
        )
        val shown = TodoStore.filter(all, "day", today)
        assertEquals(listOf("today"), due(shown))
        assertTrue("فلتر «اليوم» طلّع فاضي وفيه مهمة مستحقة النهارده", shown.isNotEmpty())
    }

    @Test fun todayFilterKeepsOverdueAndUndated() {
        val all = listOf(
            t("overdue", today.minusDays(3).toString()),
            t("undated", ""),
            t("tomorrow", today.plusDays(1).toString())
        )
        assertEquals(listOf("overdue", "undated"), due(TodoStore.filter(all, "day", today)))
    }

    @Test fun doneTasksAreStillListedAndSortedFirst() {
        val all = listOf(
            t("open", today.toString()),
            t("done", today.toString(), done = true)
        )
        val shown = TodoStore.filter(all, "day", today)
        assertEquals(2, shown.size)
        assertEquals("المُنجَز لازم يتصفّى الأول", "done", shown.first().id)
    }

    @Test fun weekAndMonthWidenTheWindow() {
        val all = listOf(
            t("today", today.toString()),
            t("in5", today.plusDays(5).toString()),
            t("in20", today.plusDays(20).toString()),
            t("in40", today.plusDays(40).toString())
        )
        assertEquals(listOf("in5", "today"), due(TodoStore.filter(all, "week", today)))
        assertEquals(listOf("in20", "in5", "today"), due(TodoStore.filter(all, "month", today)))
    }

    @Test fun allModeKeepsEverything() {
        val all = listOf(t("today", today.toString()), t("in40", today.plusDays(40).toString()))
        assertEquals(2, TodoStore.filter(all, "all", today).size)
    }

    /** تاريخ مكسور في التخزين ما يخفّيش المهمة — الشرط بيرجعها لو `parse` وقع. */
    @Test fun unparseableDateDoesNotHideTheTask() {
        val all = listOf(t("broken", "15/12/2026"))
        assertEquals(listOf("broken"), due(TodoStore.filter(all, "day", today)))
    }
}
