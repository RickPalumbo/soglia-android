package com.soglia.app.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soglia.app.R
import com.soglia.app.core.designsystem.AmbientAuroraBackground
import com.soglia.app.core.designsystem.AmberContainer
import com.soglia.app.core.designsystem.AmberPause
import com.soglia.app.core.designsystem.CoralContainer
import com.soglia.app.core.designsystem.CoralHard
import com.soglia.app.core.designsystem.CyanWater
import com.soglia.app.core.designsystem.EmeraldContainer
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.EncouragementCard
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.FocusOrbHero
import com.soglia.app.core.designsystem.IndigoContainer
import com.soglia.app.core.designsystem.IndigoDeep
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.ObsidianSurfaceElevated
import com.soglia.app.core.designsystem.StatusPill
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.core.designsystem.formatDurationCompact
import com.soglia.app.core.designsystem.formatElapsedHuman
import com.soglia.app.core.model.EncouragementTier
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.feature.wellness.wellnessVisuals
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onOpenPermissions: () -> Unit,
    onOpenBrainDump: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenWellness: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Standard-session early exit friction dialog
    state.sessionPendingFrictionEnd?.let {
        var waitSeconds by remember(it.id) { mutableIntStateOf(30) }
        var typedPhrase by remember(it.id) { mutableStateOf("") }
        val targetPhrase = stringResource(R.string.block_standard_phrase_target)

        LaunchedEffect(it.id) {
            while (waitSeconds > 0) {
                delay(1000L)
                waitSeconds--
            }
        }

        AlertDialog(
            onDismissRequest = viewModel::dismissFrictionEnd,
            title = { Text(stringResource(R.string.friction_end_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.friction_end_body))
                    Text(
                        text = stringResource(R.string.block_standard_wait_fmt, waitSeconds),
                        color = AmberPause,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (waitSeconds == 0) {
                        Text(
                            text = "${stringResource(R.string.block_standard_phrase_prompt)} \"$targetPhrase\"",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        OutlinedTextField(
                            value = typedPhrase,
                            onValueChange = { value -> typedPhrase = value },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmFrictionEnd,
                    enabled = waitSeconds == 0 && typedPhrase.trim().equals(targetPhrase, ignoreCase = true)
                ) {
                    Text(stringResource(R.string.friction_end_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissFrictionEnd) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (state.showQuickSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setQuickSheetVisible(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ObsidianSurfaceElevated
        ) {
            QuickSessionSheetContent(
                targetCount = state.settings.distractingPackages.size,
                defaultDnd = state.settings.enableDndByDefault,
                onGoToRules = {
                    viewModel.setQuickSheetVisible(false)
                    onOpenRules()
                },
                onStart = { duration, level, isPomo, work, brk, keepBlocked, passes, dnd ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.startQuickSession(
                        durationMinutes = duration,
                        protectionLevel = level,
                        isPomodoro = isPomo,
                        pomodoroWorkMinutes = work,
                        pomodoroBreakMinutes = brk,
                        blockDuringBreak = keepBlocked,
                        emergencyPasses = passes,
                        enableDnd = dnd
                    )
                }
            )
        }
    }

    val active = state.unifiedActiveBlock
    val primaryGlow = when (active?.highestLevel) {
        ProtectionLevel.HARD -> CoralHard
        ProtectionLevel.STANDARD -> IndigoDeep
        ProtectionLevel.LIGHT -> EmeraldFocus
        null -> EmeraldFocus
    }
    val secondaryGlow = when (active?.highestLevel) {
        ProtectionLevel.HARD -> IndigoDeep
        ProtectionLevel.STANDARD -> EmeraldFocus
        ProtectionLevel.LIGHT -> CyanWater
        null -> IndigoDeep
    }

    AmbientAuroraBackground(
        primaryGlow = primaryGlow,
        secondaryGlow = secondaryGlow,
        intensity = if (active != null) 0.22f else 0.14f,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = contentPadding.calculateTopPadding() + 14.dp,
                bottom = contentPadding.calculateBottomPadding() + 26.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = when (active?.highestLevel) {
                                ProtectionLevel.HARD -> stringResource(R.string.home_greeting_hard)
                                ProtectionLevel.LIGHT, ProtectionLevel.STANDARD -> stringResource(R.string.home_greeting_active)
                                null -> stringResource(R.string.home_greeting_idle)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    StatusPill(
                        text = "${state.settings.currentStreakDays} gg",
                        accentColor = AmberPause,
                        containerColor = AmberContainer
                    )
                }
            }

            // Accessibility-disabled warning banner
            item {
                AnimatedVisibility(visible = !state.permissions.accessibilityEnabled) {
                    ExpressiveCard(
                        containerColor = CoralContainer,
                        borderColor = CoralHard.copy(alpha = 0.5f),
                        onClick = onOpenPermissions
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = CoralHard,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_accessibility_warning_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = stringResource(R.string.home_accessibility_warning_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = CoralHard)
                        }
                    }
                }
            }

            // Centerpiece Hero: Orbital Focus Timer (Covers BOTH Manual Sessions AND Active Schedules!)
            item {
                if (active != null) {
                    val accent = primaryGlow
                    val container = when (active.highestLevel) {
                        ProtectionLevel.HARD -> CoralContainer
                        ProtectionLevel.STANDARD -> IndigoContainer
                        ProtectionLevel.LIGHT -> EmeraldContainer
                    }
                    val endClock = remember(active.furthestEndEpochMs) {
                        Instant.ofEpochMilli(active.furthestEndEpochMs)
                            .atZone(ZoneId.systemDefault())
                            .toLocalTime()
                            .format(DateTimeFormatter.ofPattern("HH:mm"))
                    }
                    val elapsedText = formatElapsedHuman(active.elapsedMs)
                    val encouragementMsg = when (active.encouragementTier) {
                        EncouragementTier.STARTING -> stringResource(R.string.encourage_starting, elapsedText)
                        EncouragementTier.FLOWING -> stringResource(R.string.encourage_flowing, elapsedText)
                        EncouragementTier.DEEP_FLOW -> stringResource(R.string.encourage_deep_flow, elapsedText)
                        EncouragementTier.MASTER -> stringResource(R.string.encourage_master, elapsedText)
                    }
                    val encouragementSub = if (active.isScheduledOnly) {
                        stringResource(R.string.encourage_sub_scheduled, active.protectedAppCount)
                    } else {
                        stringResource(R.string.encourage_sub_apps, active.protectedAppCount)
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            active.activeLabels.forEach { lbl ->
                                StatusPill(
                                    text = lbl,
                                    accentColor = accent,
                                    containerColor = container.copy(alpha = 0.85f)
                                )
                            }
                            state.pomodoroPhase?.let { phase ->
                                StatusPill(
                                    text = if (phase.isBreak) {
                                        stringResource(R.string.home_active_pomodoro_break)
                                    } else {
                                        stringResource(R.string.home_active_pomodoro_work)
                                    },
                                    accentColor = if (phase.isBreak) AmberPause else EmeraldFocus,
                                    containerColor = ObsidianSurfaceElevated
                                )
                            }
                        }

                        FocusOrbHero(
                            accentColor = accent,
                            secondaryColor = secondaryGlow,
                            progress = active.progress,
                            isActive = true,
                            size = 242.dp
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                StatusPill(
                                    text = stringResource(R.string.home_elapsed_badge, elapsedText),
                                    accentColor = accent,
                                    containerColor = ObsidianBackground.copy(alpha = 0.72f)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = formatDurationCompact(active.remainingMs),
                                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = stringResource(R.string.home_active_ends_at, endClock),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        EncouragementCard(
                            tier = active.encouragementTier,
                            message = encouragementMsg,
                            subtitle = encouragementSub,
                            accentColor = accent,
                            containerColor = container
                        )

                        // Context-aware action row
                        val manual = active.primarySession
                        if (manual != null) {
                            if (manual.protectionLevel == ProtectionLevel.HARD) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = CoralHard, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = stringResource(R.string.home_active_hard_locked),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { viewModel.requestEndSession(manual) },
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(stringResource(R.string.home_end_session))
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.setQuickSheetVisible(true) },
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.home_add_extra_focus))
                            }
                        }
                    }
                } else {
                    // Idle welcoming orb + 1-tap friendly presets
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { viewModel.setQuickSheetVisible(true) }
                        ) {
                            FocusOrbHero(
                                accentColor = EmeraldFocus,
                                secondaryColor = CyanWater,
                                progress = 0f,
                                isActive = false,
                                size = 216.dp
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldFocus),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = ObsidianBackground,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.home_quick_block_cta),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }

                        // Upcoming scheduled block pill
                        state.upcomingSchedule?.let { next ->
                            val startClock = remember(next.startEpochMs) {
                                Instant.ofEpochMilli(next.startEpochMs)
                                    .atZone(ZoneId.systemDefault())
                                    .toLocalTime()
                                    .format(DateTimeFormatter.ofPattern("HH:mm"))
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(ObsidianSurfaceElevated.copy(alpha = 0.85f))
                                    .clickable { onOpenRules() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = IndigoDeep, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (next.isToday) {
                                        stringResource(R.string.home_upcoming_today, next.ruleName, startClock)
                                    } else {
                                        stringResource(R.string.home_upcoming_next, next.ruleName, startClock)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        // One-tap presets row for effortless non-tech UX
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickPresetChip(
                                modifier = Modifier.weight(1f),
                                top = "15m",
                                bottom = stringResource(R.string.preset_quick_break),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.quickStartPreset(15, onOpenRules)
                                }
                            )
                            QuickPresetChip(
                                modifier = Modifier.weight(1f),
                                top = "25m",
                                bottom = stringResource(R.string.preset_quick_pomodoro),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.quickStartPreset(25, onOpenRules)
                                }
                            )
                            QuickPresetChip(
                                modifier = Modifier.weight(1f),
                                top = "45m",
                                bottom = stringResource(R.string.preset_quick_focus),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.quickStartPreset(45, onOpenRules)
                                }
                            )
                            QuickPresetChip(
                                modifier = Modifier.weight(1f),
                                top = null,
                                bottom = stringResource(R.string.preset_quick_custom),
                                onClick = { viewModel.setQuickSheetVisible(true) }
                            )
                        }
                    }
                }
            }

            // Wellness & Gentle Reminders Card
            item {
                val reminder = state.nextWellnessReminder
                val accent = reminder?.let { wellnessVisuals(it.icon).second } ?: CyanWater
                val container = reminder?.let { wellnessVisuals(it.icon).third } ?: ObsidianSurfaceElevated
                val iconVec = reminder?.let { wellnessVisuals(it.icon).first } ?: Icons.Rounded.AutoAwesome

                ExpressiveCard(
                    onClick = onOpenWellness,
                    containerColor = container.copy(alpha = 0.65f),
                    borderColor = accent.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(iconVec, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reminder?.title ?: stringResource(R.string.wellness_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                            Text(
                                text = if (reminder != null) {
                                    stringResource(
                                        R.string.home_wellness_subtitle,
                                        reminder.intervalMinutes,
                                        reminder.completedTodayCount
                                    )
                                } else {
                                    stringResource(R.string.home_wellness_manage)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        if (reminder != null) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.completeWellnessReminder(reminder)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = ObsidianBackground
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.wellness_mark_done), style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = accent)
                        }
                    }
                }
            }

            // Metrics row (Focus Score, Reclaimed, Streak)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricMiniCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.AutoAwesome,
                        label = stringResource(R.string.home_metric_focus_score),
                        value = "${state.focusScore}",
                        accent = EmeraldFocus,
                        onClick = onOpenAnalytics
                    )
                    MetricMiniCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Timer,
                        label = stringResource(R.string.home_metric_reclaimed),
                        value = stringResource(R.string.home_metric_minutes_fmt, state.reclaimedMinutesToday),
                        accent = IndigoDeep,
                        onClick = onOpenAnalytics
                    )
                    MetricMiniCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = stringResource(R.string.home_metric_streak),
                        value = stringResource(R.string.home_metric_days_fmt, state.settings.currentStreakDays),
                        accent = AmberPause,
                        onClick = onOpenAnalytics
                    )
                }
            }

            // Brain Dump inbox shortcut card
            item {
                ExpressiveCard(onClick = onOpenBrainDump) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = IndigoDeep,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.home_brain_dump_card_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                            Text(
                                text = if (state.unresolvedNotesCount > 0) {
                                    stringResource(R.string.home_brain_dump_card_subtitle, state.unresolvedNotesCount)
                                } else {
                                    stringResource(R.string.home_brain_dump_card_empty)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
                    }
                }
            }

            // Smart Permissions Card (collapses sleekly when essential permissions are healthy)
            item {
                val perms = state.permissions
                val essentialsOk = perms.essentialMissingCount == 0
                if (essentialsOk) {
                    ExpressiveCard(
                        onClick = onOpenPermissions,
                        containerColor = EmeraldContainer.copy(alpha = 0.45f),
                        borderColor = EmeraldFocus.copy(alpha = 0.3f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.home_permissions_healthy_pill),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = EmeraldFocus)
                        }
                    }
                } else {
                    val missing = perms.recommendedMissingCount
                    ExpressiveCard(
                        onClick = onOpenPermissions,
                        borderColor = AmberPause.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = AmberPause)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.home_permissions_card_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary
                                )
                            }
                            StatusPill(
                                text = stringResource(R.string.home_permissions_missing_count, missing),
                                accentColor = AmberPause,
                                containerColor = AmberContainer
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.home_permissions_manage),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPresetChip(
    top: String?,
    bottom: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ExpressiveCard(
        modifier = modifier,
        onClick = onClick,
        containerColor = ObsidianSurfaceElevated.copy(alpha = 0.85f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (top != null) {
                Text(
                    text = top,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldFocus,
                    textAlign = TextAlign.Center
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = EmeraldFocus,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = bottom,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MetricMiniCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit
) {
    ExpressiveCard(modifier = modifier, onClick = onClick) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(8.dp))
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSessionSheetContent(
    targetCount: Int,
    defaultDnd: Boolean,
    onGoToRules: () -> Unit,
    onStart: (
        durationMinutes: Int,
        level: ProtectionLevel,
        isPomodoro: Boolean,
        workMinutes: Int,
        breakMinutes: Int,
        keepBlockedInBreak: Boolean,
        emergencyPasses: Int,
        enableDnd: Boolean
    ) -> Unit
) {
    val presets = listOf(15, 25, 45, 60, 90)
    var durationMinutes by remember { mutableIntStateOf(45) }
    var customInput by remember { mutableStateOf("") }
    var level by remember { mutableStateOf(ProtectionLevel.STANDARD) }
    var isPomodoro by remember { mutableStateOf(false) }
    var blockInBreak by remember { mutableStateOf(true) }
    var emergencyPasses by remember { mutableIntStateOf(1) }
    var enableDnd by remember { mutableStateOf(defaultDnd) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.quick_sheet_title), style = MaterialTheme.typography.headlineSmall, color = TextPrimary)

        if (targetCount == 0) {
            ExpressiveCard(containerColor = AmberContainer, onClick = onGoToRules) {
                Text(stringResource(R.string.quick_sheet_no_apps_warning), style = MaterialTheme.typography.bodyMedium, color = AmberPause)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onGoToRules() }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.quick_sheet_target_apps, targetCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Text(
                    text = stringResource(R.string.quick_sheet_edit_apps),
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldFocus
                )
            }
        }

        Text(stringResource(R.string.quick_sheet_duration_label), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { mins ->
                FilterChip(
                    selected = durationMinutes == mins && customInput.isEmpty(),
                    onClick = { durationMinutes = mins; customInput = "" },
                    label = { Text("${mins}m") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldContainer,
                        selectedLabelColor = EmeraldFocus
                    )
                )
            }
        }
        OutlinedTextField(
            value = customInput,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() }.take(3)
                customInput = filtered
                filtered.toIntOrNull()?.takeIf { it > 0 }?.let { durationMinutes = it }
            },
            label = { Text(stringResource(R.string.quick_sheet_custom_minutes)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.quick_sheet_pomodoro_toggle), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Switch(checked = isPomodoro, onCheckedChange = { isPomodoro = it })
        }
        if (isPomodoro) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.quick_sheet_pomodoro_keep_blocked),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = blockInBreak, onCheckedChange = { blockInBreak = it })
            }
        }

        Text(stringResource(R.string.quick_sheet_level_label), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProtectionLevel.entries.forEach { lvl ->
                val selected = level == lvl
                val color = when (lvl) {
                    ProtectionLevel.LIGHT -> EmeraldFocus
                    ProtectionLevel.STANDARD -> AmberPause
                    ProtectionLevel.HARD -> CoralHard
                }
                FilterChip(
                    selected = selected,
                    onClick = { level = lvl },
                    label = {
                        Text(
                            when (lvl) {
                                ProtectionLevel.LIGHT -> stringResource(R.string.level_light)
                                ProtectionLevel.STANDARD -> stringResource(R.string.level_standard)
                                ProtectionLevel.HARD -> stringResource(R.string.level_hard)
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = color.copy(alpha = 0.2f),
                        selectedLabelColor = color
                    )
                )
            }
        }

        if (level == ProtectionLevel.HARD) {
            Text(stringResource(R.string.quick_sheet_emergency_passes), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 2).forEach { count ->
                    FilterChip(
                        selected = emergencyPasses == count,
                        onClick = { emergencyPasses = count },
                        label = { Text("$count") }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.quick_sheet_dnd_toggle), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Switch(checked = enableDnd, onCheckedChange = { enableDnd = it })
        }

        Button(
            onClick = {
                onStart(durationMinutes, level, isPomodoro, 25, 5, blockInBreak, emergencyPasses, enableDnd)
            },
            enabled = targetCount > 0 && durationMinutes > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (level == ProtectionLevel.HARD) CoralHard else EmeraldFocus,
                contentColor = if (level == ProtectionLevel.HARD) TextPrimary else ObsidianBackground
            )
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_start_now), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(14.dp))
    }
}
