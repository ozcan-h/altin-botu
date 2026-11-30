package com.honeyday.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import com.honeyday.app.notifications.NotificationHelper
import com.honeyday.app.notifications.WorkScheduler
import com.honeyday.app.security.LockManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class HoneyDayApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var lockManager: LockManager

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(lockManager)
        WorkScheduler.scheduleDaily(this)
        WorkScheduler.rescheduleNow(this)
    }
}
