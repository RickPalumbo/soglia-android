package com.soglia.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.soglia.app.MainActivity
import com.soglia.app.R
import com.soglia.app.core.designsystem.formatDurationCompact
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.time.SystemClockProvider
import com.soglia.app.data.repository.FocusRepository
import com.soglia.app.domain.engine.RuleEvaluator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun focusRepository(): FocusRepository
}

class SogliaGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val repo = entryPoint.focusRepository()
        val clock = SystemClockProvider()
        val settings = repo.currentSettings()
        val active = repo.getActiveSessionsSnapshot().maxByOrNull { it.endEpochMs }

        val dayBucket = RuleEvaluator.currentDayBucketKey(
            clock.nowEpochMs(),
            clock.zoneId(),
            settings.dailyResetHour
        )
        val reclaimed = if (settings.reclaimedDateIso == dayBucket) settings.reclaimedMinutesToday else 0
        val streak = settings.currentStreakDays

        val statusText = when {
            active == null -> context.getString(R.string.widget_status_idle)
            active.protectionLevel == ProtectionLevel.HARD -> context.getString(
                R.string.widget_status_hard,
                formatDurationCompact(
                    RuleEvaluator.effectiveSessionRemainingMs(active, clock.nowEpochMs(), clock.elapsedRealtimeMs())
                )
            )
            else -> context.getString(
                R.string.widget_status_active,
                formatDurationCompact(
                    RuleEvaluator.effectiveSessionRemainingMs(active, clock.nowEpochMs(), clock.elapsedRealtimeMs())
                )
            )
        }

        val statusColor = when {
            active == null -> Color(0xFF9AA6B8)
            active.protectionLevel == ProtectionLevel.HARD -> Color(0xFFF43F5E)
            else -> Color(0xFF10B981)
        }

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(22.dp)
                        .background(Color(0xFF11151C))
                        .padding(14.dp)
                        .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = context.getString(R.string.app_name),
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFEAF0F6)),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Text(
                            text = context.getString(R.string.widget_streak_value, streak),
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFF59E0B)),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    Spacer(GlanceModifier.height(6.dp))

                    Text(
                        text = statusText,
                        style = TextStyle(
                            color = ColorProvider(statusColor),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )

                    Spacer(GlanceModifier.height(4.dp))

                    Text(
                        text = context.getString(R.string.widget_reclaimed_value, reclaimed),
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF9AA6B8)),
                            fontSize = 12.sp
                        )
                    )

                    if (active == null && settings.distractingPackages.isNotEmpty()) {
                        Spacer(GlanceModifier.height(10.dp))
                        Row(
                            modifier = GlanceModifier
                                .cornerRadius(12.dp)
                                .background(Color(0xFF10B981))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clickable(actionRunCallback<StartQuickFocusAction>()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(GlanceModifier.width(2.dp))
                            Text(
                                text = context.getString(R.string.widget_action_start),
                                style = TextStyle(
                                    color = ColorProvider(Color(0xFF0B0D12)),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(GlanceModifier.width(2.dp))
                        }
                    }
                }
            }
        }
    }
}

class StartQuickFocusAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val repo = entryPoint.focusRepository()
        val settings = repo.currentSettings()
        if (settings.distractingPackages.isEmpty()) {
            val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        }
        repo.startSession(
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
    }
}
