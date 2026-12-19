package com.daftari.app

import android.app.NotificationManager
import android.content.Intent
import com.daftari.app.prayer.AdhanReceiver
import com.daftari.app.prayer.AdhanScheduler
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * مسار التنبيه الحقيقي: نبعت Broadcast للمستقبل بنفس الشكل اللي المنبّه بيبعته،
 * ونتأكد إن إشعارًا اتسجل فعلًا في مدير الإشعارات. ده بيعدّي على AdhanReceiver نفسه، مش على دالة معزولة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class AlertPathTest {
    private val app get() = RuntimeEnvironment.getApplication()

    private fun fire(kind: String, prayer: String = "العشاء") {
        val i = Intent(app, AdhanReceiver::class.java).apply {
            putExtra(AdhanScheduler.EXTRA_PRAYER, prayer)
            putExtra(AdhanScheduler.EXTRA_KIND, kind)
        }
        AdhanReceiver().onReceive(app, i)
    }

    private fun postedCount(): Int =
        shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size

    @Test fun todoReminderPostsANotification() {
        val before = postedCount()
        fire("todo", "مراجعة الورد")
        assertTrue("تذكير المهمة ما عملش إشعار", postedCount() > before)
    }

    @Test fun hifzReminderPostsANotification() {
        val before = postedCount()
        fire("hifz", "التحفيظ")
        assertTrue("تذكير التحفيظ ما عملش إشعار", postedCount() > before)
    }

    @Test fun kanzReminderPostsANotification() {
        val before = postedCount()
        fire("kanz", "الكنز")
        assertTrue("تذكير الكنز ما عملش إشعار", postedCount() > before)
    }

    @Test fun adhkarReminderPostsANotification() {
        val before = postedCount()
        fire("adhkar", "أذكار الصباح")
        assertTrue("تذكير الأذكار ما عملش إشعار", postedCount() > before)
    }

    @Test fun adhanPostsANotification() {
        val before = postedCount()
        fire("adhan", "المغرب")
        assertTrue("الأذان ما عملش إشعار", postedCount() > before)
    }

    @Test fun quietHoursStopTheSoundButKeepTheNotification() {
        // العقد الموثّق في شاشة «الأذان والإقامة»: في ساعات الهدوء لا يعمل ملف الصوت، والإشعار يصل.
        val p = com.daftari.app.data.Prefs(app)
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        p.quietFrom = h * 60
        p.quietTo = ((h + 1) % 24) * 60
        org.junit.Assert.assertFalse("الملف اشتغل في ساعات الهدوء", com.daftari.app.prayer.ReminderSound.playAlert(app, "adhkar"))
        val before = postedCount()
        fire("adhkar", "أذكار المساء")
        assertTrue("الإشعار اختفى في ساعات الهدوء", postedCount() > before)
        p.quietFrom = 0; p.quietTo = 0
    }
}
