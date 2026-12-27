package com.soglia.app.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.soglia.app.data.repository.FocusRepository
import com.soglia.app.data.system.AlarmScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SessionBoundaryReceiver : BroadcastReceiver() {

    @Inject lateinit var focusRepository: FocusRepository

    override fun onReceive(context: Context, intent: Intent) {
        val sessionId = intent.getLongExtra(AlarmScheduler.EXTRA_SESSION_ID, 0L)
        if (sessionId == 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    AlarmScheduler.ACTION_SESSION_EXPIRED -> focusRepository.handleSessionExpired(sessionId)
                    AlarmScheduler.ACTION_POMODORO_PHASE -> focusRepository.handlePomodoroTransition(sessionId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
