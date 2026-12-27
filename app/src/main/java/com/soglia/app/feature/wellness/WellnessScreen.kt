package com.soglia.app.feature.wellness

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soglia.app.R
import com.soglia.app.core.designsystem.AmbientAuroraBackground
import com.soglia.app.core.designsystem.AmberContainer
import com.soglia.app.core.designsystem.AmberPause
import com.soglia.app.core.designsystem.CyanContainer
import com.soglia.app.core.designsystem.CyanWater
import com.soglia.app.core.designsystem.EmeraldContainer
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.IndigoContainer
import com.soglia.app.core.designsystem.IndigoDeep
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.StatusPill
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.core.model.WellnessReminder
import com.soglia.app.core.model.WellnessReminderIcon

@Composable
fun WellnessScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: WellnessViewModel = hiltViewModel()
) {
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        CreateReminderDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, message, icon, interval, focusOnly ->
                viewModel.createReminder(title, message, icon, interval, focusOnly)
                showCreateDialog = false
            }
        )
    }

    AmbientAuroraBackground(
        primaryGlow = CyanWater,
        secondaryGlow = EmeraldFocus,
        intensity = 0.14f,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = contentPadding.calculateTopPadding() + 10.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.wellness_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.wellness_quiet_hours_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanWater
                        )
                    }
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.wellness_add_cta),
                            tint = CyanWater
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.wellness_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            items(reminders, key = { it.id }) { reminder ->
                WellnessReminderCard(
                    reminder = reminder,
                    onToggle = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.toggleEnabled(reminder, enabled)
                    },
                    onIntervalSelect = { mins -> viewModel.updateInterval(reminder, mins) },
                    onToggleFocusOnly = { onlyFocus -> viewModel.toggleOnlyDuringFocus(reminder, onlyFocus) },
                    onMarkDone = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.markCompleted(reminder)
                    },
                    onDelete = { viewModel.deleteReminder(reminder) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WellnessReminderCard(
    reminder: WellnessReminder,
    onToggle: (Boolean) -> Unit,
    onIntervalSelect: (Int) -> Unit,
    onToggleFocusOnly: (Boolean) -> Unit,
    onMarkDone: () -> Unit,
    onDelete: () -> Unit
) {
    val (iconVec, accent, container) = wellnessVisuals(reminder.icon)
    val intervalOptions = listOf(15, 20, 30, 45, 60, 90)

    ExpressiveCard(
        borderColor = if (reminder.enabled) accent.copy(alpha = 0.4f) else ObsidianBackground.copy(alpha = 0f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(iconVec, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )
                Text(
                    text = reminder.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Switch(checked = reminder.enabled, onCheckedChange = onToggle)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = stringResource(R.string.wellness_completed_today_fmt, reminder.completedTodayCount),
                accentColor = accent,
                containerColor = container
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onMarkDone,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = ObsidianBackground
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.wellness_mark_done), style = MaterialTheme.typography.labelMedium)
                }
                if (reminder.icon == WellnessReminderIcon.CUSTOM) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = TextSecondary
                        )
                    }
                }
            }
        }

        if (reminder.enabled) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.wellness_interval_label),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                intervalOptions.forEach { mins ->
                    FilterChip(
                        selected = reminder.intervalMinutes == mins,
                        onClick = { onIntervalSelect(mins) },
                        label = { Text("${mins}m") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = container,
                            selectedLabelColor = accent
                        )
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.wellness_only_during_focus),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Switch(checked = reminder.onlyDuringFocus, onCheckedChange = onToggleFocusOnly)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateReminderDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, WellnessReminderIcon, Int, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf(WellnessReminderIcon.CUSTOM) }
    var interval by remember { mutableIntStateOf(45) }
    var onlyDuringFocus by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wellness_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.wellness_dialog_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.wellness_dialog_message)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WellnessReminderIcon.entries.forEach { ic ->
                        FilterChip(
                            selected = icon == ic,
                            onClick = { icon = ic },
                            label = {
                                Text(
                                    when (ic) {
                                        WellnessReminderIcon.WATER -> stringResource(R.string.wellness_icon_water)
                                        WellnessReminderIcon.EYES -> stringResource(R.string.wellness_icon_eyes)
                                        WellnessReminderIcon.POSTURE -> stringResource(R.string.wellness_icon_posture)
                                        WellnessReminderIcon.BREATHE -> stringResource(R.string.wellness_icon_breathe)
                                        WellnessReminderIcon.CUSTOM -> stringResource(R.string.wellness_icon_custom)
                                    }
                                )
                            }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(20, 30, 45, 60, 90).forEach { mins ->
                        FilterChip(
                            selected = interval == mins,
                            onClick = { interval = mins },
                            label = { Text("${mins}m") }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.wellness_only_during_focus), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = onlyDuringFocus, onCheckedChange = { onlyDuringFocus = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, message, icon, interval, onlyDuringFocus) },
                enabled = title.isNotBlank()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

fun wellnessVisuals(icon: WellnessReminderIcon): Triple<ImageVector, Color, Color> = when (icon) {
    WellnessReminderIcon.WATER -> Triple(Icons.Rounded.WaterDrop, CyanWater, CyanContainer)
    WellnessReminderIcon.EYES -> Triple(Icons.Rounded.RemoveRedEye, IndigoDeep, IndigoContainer)
    WellnessReminderIcon.POSTURE -> Triple(Icons.Rounded.AccessibilityNew, AmberPause, AmberContainer)
    WellnessReminderIcon.BREATHE -> Triple(Icons.Rounded.SelfImprovement, EmeraldFocus, EmeraldContainer)
    WellnessReminderIcon.CUSTOM -> Triple(Icons.Rounded.NotificationsActive, EmeraldFocus, EmeraldContainer)
}
