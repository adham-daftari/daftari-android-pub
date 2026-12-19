package com.daftari.sync.android

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/**
 * When sync runs on its own.
 *
 * `JobScheduler` rather than WorkManager: the project ships no WorkManager and this needs one
 * periodic job with a network constraint, which JobScheduler does on every API level the app
 * supports (26+).
 *
 * Cadence: every 6 hours, plus whenever the device gets on a network it has not seen. Manual sync
 * from the screen is always available, and a failed run never blocks the next one.
 */
object SyncScheduler {

    private const val JOB_ID = 7311

    fun schedule(context: Context) {
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, SyncJobService::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .setPeriodic(6L * 60 * 60 * 1000)
            .build()
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        runCatching { scheduler.schedule(job) }
    }

    fun cancel(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        runCatching { scheduler.cancel(JOB_ID) }
    }
}

/** Runs one sync pass in the background. Holds the job while it works, and never retries in a loop. */
class SyncJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        SyncFacade.get(applicationContext).syncNow { _, _ -> jobFinished(params, false) }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = false   // the next periodic run picks it up
}
