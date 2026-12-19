package com.daftari.app.mushaf.core

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.daftari.app.CrashGuard

/**
 * ITM-0746 — متى يتنفّذ فحص سلامة ملف المصحف.
 *
 * على نمط `SyncScheduler` الموجود: `JobScheduler` مش WorkManager، لأن المشروع ما بيشحنش
 * WorkManager ومحتاجين مهمة دورية واحدة بس. مفيش قيد شبكة — الفحص محلي بحت.
 *
 * المهمة دورية كل ٢٤ ساعة، و`IntegrityCheck.runIfDue` جواها بيمنع التنفيذ لو الفحص الأخير
 * كان قريب، فمش بنعمل شغل مكرر لو التطبيق اتفتح كذا مرة.
 */
object IntegrityScheduler {

    private const val JOB_ID = 7312

    fun schedule(context: Context) {
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, IntegrityJobService::class.java))
            .setPersisted(true)
            .setPeriodic(IntegrityCheck.INTERVAL_MS)
            .build()
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        runCatching { scheduler.schedule(job) }
    }

    fun cancel(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        runCatching { scheduler.cancel(JOB_ID) }
    }
}

/**
 * ينفّذ الفحص في الخلفية. `JobService` بيتنده على الـmain thread، فالشغل بيتنفّذ في Thread
 * منفصل و`onStartJob` بترجّع true لحد ما يخلص — عشان ما نأخّرش الإقلاع ولا نقلل من سلاسة الشاشة.
 */
class IntegrityJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        Thread {
            try { IntegrityCheck.checkOnAppOpen(applicationContext) } catch (e: Throwable) { CrashGuard.log(e) }
            jobFinished(params, false)
        }.start()
        return true
    }

    /** مفيش إعادة محاولة: الفحص هيتكرر في الدورة الجاية، والفشل مسجّل مش مخفي. */
    override fun onStopJob(params: JobParameters?): Boolean = false
}
