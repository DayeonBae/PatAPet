package com.patapet.notify

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.patapet.PatApp
import com.patapet.data.GameRepository
import com.patapet.logic.StatEngine
import com.patapet.logic.StatWarnings

// 앱이 꺼져 있을 때 스탯 확인 후 알림
class StatCheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        if (PatApp.isForeground) return Result.success()

        val state = GameRepository.loadFromDisk(applicationContext)
        if (!state.notificationsEnabled) return Result.success()
        val pet = StatEngine.project(state) ?: return Result.success()

        val prefs = applicationContext.getSharedPreferences("notify_state", Context.MODE_PRIVATE)
        val notified = prefs.getStringSet("notified", emptySet())!!.toMutableSet()
        notified.removeAll(StatWarnings.recovered(pet))

        StatWarnings.current(pet).forEach { w ->
            if (w.key !in notified) {
                NotificationHelper.show(applicationContext, w.key.hashCode(), w.title, w.message)
                notified += w.key
            }
        }
        prefs.edit().putStringSet("notified", notified).apply()
        return Result.success()
    }
}
