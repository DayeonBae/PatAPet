package com.patapet

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.patapet.notify.NotificationHelper
import com.patapet.notify.StatCheckWorker
import java.util.concurrent.TimeUnit

// 앱 시작 설정 (알림 채널, 백그라운드 상태 확인 등록)
class PatApp : Application() {
    companion object {
        // 앱이 화면에 보이는 중인지
        @Volatile
        var isForeground = false
            private set
    }

    private var startedCount = 0

    // 알림 채널 생성 + 15분마다 상태 확인 예약
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)

        val request = PeriodicWorkRequestBuilder<StatCheckWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "stat_check", ExistingPeriodicWorkPolicy.KEEP, request
        )

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { startedCount++; isForeground = startedCount > 0 }
            override fun onActivityStopped(a: Activity) { startedCount--; isForeground = startedCount > 0 }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}
