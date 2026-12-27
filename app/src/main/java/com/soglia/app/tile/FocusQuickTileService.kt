package com.soglia.app.tile

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.soglia.app.MainActivity
import com.soglia.app.R
import com.soglia.app.core.designsystem.formatDurationCompact
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.data.repository.FocusRepository
import com.soglia.app.domain.engine.RuleEvaluator
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Quick Settings tile to start a 45-minute focus session in one tap from the status shade.
 */
@AndroidEntryPoint
class FocusQuickTileService : TileService() {

    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var clockProvider: ClockProvider

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch { refreshTileState() }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val active = focusRepository.getActiveSessionsSnapshot()
            if (active.isNotEmpty()) {
                val intent = Intent(this@FocusQuickTileService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = android.app.PendingIntent.getActivity(
                        this@FocusQuickTileService,
                        0,
                        intent,
                        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(intent)
                }
            } else {
                val settings = focusRepository.currentSettings()
                if (settings.distractingPackages.isEmpty()) {
                    val intent = Intent(this@FocusQuickTileService, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                } else {
                    focusRepository.startSession(
                        label = "Focus ${settings.defaultQuickMinutes}m",
                        durationMinutes = settings.defaultQuickMinutes,
                        targetPackages = settings.distractingPackages,
                        protectionLevel = ProtectionLevel.STANDARD,
                        isPomodoro = false,
                        pomodoroWorkMinutes = 25,
                        pomodoroBreakMinutes = 5,
                        blockDuringPomodoroBreak = true,
                        emergencyPassesTotal = 0,
                        enableDnd = settings.enableDndByDefault
                    )
                    refreshTileState()
                }
            }
        }
    }

    private suspend fun refreshTileState() {
        val tile = qsTile ?: return
        val active = focusRepository.getActiveSessionsSnapshot().maxByOrNull { it.endEpochMs }
        if (active != null) {
            val remaining = RuleEvaluator.effectiveSessionRemainingMs(
                active,
                clockProvider.nowEpochMs(),
                clockProvider.elapsedRealtimeMs()
            )
            tile.state = Tile.STATE_ACTIVE
            tile.label = getString(R.string.app_name)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.qs_tile_active_subtitle, formatDurationCompact(remaining))
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.label = getString(R.string.qs_tile_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.qs_tile_idle_subtitle)
            }
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
