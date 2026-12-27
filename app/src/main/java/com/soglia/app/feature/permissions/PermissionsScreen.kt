package com.soglia.app.feature.permissions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.soglia.app.R
import com.soglia.app.core.designsystem.AmberContainer
import com.soglia.app.core.designsystem.AmberPause
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.IndigoContainer
import com.soglia.app.core.designsystem.IndigoDeep
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.StatusPill
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.core.util.PermissionChecker

@Composable
fun PermissionsScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    val context = LocalContext.current
    val checker = remember { PermissionChecker(context.applicationContext) }
    var snapshot by remember { mutableStateOf(checker.getSnapshot()) }
    var showDisclosure by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = checker.getSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            title = { Text(stringResource(R.string.disclosure_title)) },
            text = { Text(stringResource(R.string.disclosure_body)) },
            confirmButton = {
                Button(onClick = {
                    showDisclosure = false
                    runCatching { context.startActivity(checker.accessibilitySettingsIntent()) }
                }) {
                    Text(stringResource(R.string.disclosure_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val adminExplanation = stringResource(R.string.device_admin_description)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = contentPadding.calculateTopPadding() + 10.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.permissions_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
            }
        }

        // Android 13–16+ Restricted Settings Sideload Guide
        item {
            ExpressiveCard(
                containerColor = IndigoContainer.copy(alpha = 0.7f),
                borderColor = IndigoDeep.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = IndigoDeep)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.restricted_guide_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.restricted_guide_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { runCatching { context.startActivity(checker.appInfoIntent()) } },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.restricted_guide_open_app_info))
                }
            }
        }

        item {
            PermissionDetailCard(
                icon = Icons.Rounded.AccessibilityNew,
                title = stringResource(R.string.perm_accessibility_title),
                description = stringResource(R.string.perm_accessibility_desc),
                granted = snapshot.accessibilityEnabled,
                optional = false,
                onClick = { showDisclosure = true }
            )
        }
        item {
            PermissionDetailCard(
                icon = Icons.Rounded.BarChart,
                title = stringResource(R.string.perm_usage_title),
                description = stringResource(R.string.perm_usage_desc),
                granted = snapshot.usageStatsGranted,
                optional = false,
                onClick = { runCatching { context.startActivity(checker.usageAccessSettingsIntent()) } }
            )
        }
        item {
            PermissionDetailCard(
                icon = Icons.Rounded.Layers,
                title = stringResource(R.string.perm_overlay_title),
                description = stringResource(R.string.perm_overlay_desc),
                granted = snapshot.overlayGranted,
                optional = true,
                onClick = { runCatching { context.startActivity(checker.overlaySettingsIntent()) } }
            )
        }
        item {
            PermissionDetailCard(
                icon = Icons.Rounded.Notifications,
                title = stringResource(R.string.perm_notifications_title),
                description = stringResource(R.string.perm_notifications_desc),
                granted = snapshot.notificationsGranted,
                optional = true,
                onClick = { runCatching { context.startActivity(checker.notificationSettingsIntent()) } }
            )
        }
        item {
            PermissionDetailCard(
                icon = Icons.Rounded.BatteryChargingFull,
                title = stringResource(R.string.perm_battery_title),
                description = stringResource(R.string.perm_battery_desc),
                granted = snapshot.batteryUnrestricted,
                optional = true,
                onClick = { runCatching { context.startActivity(checker.batteryOptimizationIntent()) } }
            )
        }
        item {
            PermissionDetailCard(
                icon = Icons.Rounded.Alarm,
                title = stringResource(R.string.perm_exact_alarm_title),
                description = stringResource(R.string.perm_exact_alarm_desc),
                granted = snapshot.exactAlarmsAllowed,
                optional = true,
                onClick = { runCatching { context.startActivity(checker.exactAlarmSettingsIntent()) } }
            )
        }
        item {
            PermissionDetailCard(
                icon = Icons.Rounded.DoNotDisturbOn,
                title = stringResource(R.string.perm_dnd_title),
                description = stringResource(R.string.perm_dnd_desc),
                granted = snapshot.dndPolicyGranted,
                optional = true,
                onClick = { runCatching { context.startActivity(checker.dndSettingsIntent()) } }
            )
        }
        item {
            PermissionDetailCard(
                icon = Icons.Rounded.AdminPanelSettings,
                title = stringResource(R.string.perm_device_admin_title),
                description = stringResource(R.string.perm_device_admin_desc),
                granted = snapshot.deviceAdminActive,
                optional = true,
                onClick = { runCatching { context.startActivity(checker.deviceAdminIntent(adminExplanation)) } }
            )
        }
    }
}

@Composable
private fun PermissionDetailCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    optional: Boolean,
    onClick: () -> Unit
) {
    ExpressiveCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) EmeraldFocus else AmberPause,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.perm_status_ok),
                    tint = EmeraldFocus
                )
            } else {
                StatusPill(
                    text = if (optional) stringResource(R.string.perm_status_optional) else stringResource(R.string.perm_status_missing),
                    accentColor = AmberPause,
                    containerColor = AmberContainer
                )
            }
        }
    }
}
