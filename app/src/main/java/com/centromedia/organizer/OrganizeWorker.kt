package com.centromedia.organizer

import android.content.Context
import android.net.Uri
import androidx.work.*
import com.centromedia.data.Prefs
import java.util.concurrent.TimeUnit

/** Revisa la carpeta elegida cada 12 h y organiza lo nuevo (solo con Wi-Fi/carga no es necesario: usa batería no baja). */
class OrganizeWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val prefs = Prefs.get(applicationContext)
        val tree = prefs.organizerTree
        if (tree.isBlank()) return Result.success()
        return runCatching {
            val r = Organizer.run(applicationContext, Uri.parse(tree))
            prefs.lastOrganizeReport = r.report()
            Result.success()
        }.getOrElse { Result.retry() }
    }

    companion object {
        private const val NAME = "auto_organize"
        fun schedule(ctx: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(ctx)
            if (!enabled) { wm.cancelUniqueWork(NAME); return }
            val req = PeriodicWorkRequestBuilder<OrganizeWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
