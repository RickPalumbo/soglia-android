package com.soglia.app.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.soglia.app.data.repository.WellnessRepository
import com.soglia.app.data.system.AlarmScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class WellnessReminderReceiver : BroadcastReceiver() {

    @Inject lateinit var wellnessRepository: WellnessRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_WELLNESS_REMINDER) return
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, 0L)
        if (reminderId == 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                wellnessRepository.handleReminderTriggered(reminderId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
