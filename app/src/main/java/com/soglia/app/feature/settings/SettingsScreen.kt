package com.soglia.app.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soglia.app.R
import com.soglia.app.core.designsystem.CyanWater
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.ObsidianSurfaceHighest
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.data.system.GrayscaleController

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onOpenPermissions: () -> Unit,
    onOpenWellness: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var domainInput by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val adminExplanation = stringResource(R.string.device_admin_description)
    val copiedToast = stringResource(R.string.action_copied)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
        }

        item {
            ExpressiveCard(onClick = onOpenWellness) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = CyanWater)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.wellness_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }

        item {
            ExpressiveCard(onClick = onOpenPermissions) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldFocus)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.settings_open_permissions),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }

        item { SectionHeader(stringResource(R.string.settings_section_resistance)) }

        item {
            ToggleSettingCard(
                title = stringResource(R.string.settings_guard_title),
                description = stringResource(R.string.settings_guard_desc),
                checked = state.settings.hardModeSettingsGuard,
                onCheckedChange = viewModel::setHardModeSettingsGuard
            )
        }
        item {
            ExpressiveCard(onClick = {
                runCatching { context.startActivity(viewModel.permissionChecker.deviceAdminIntent(adminExplanation)) }
            }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_device_admin_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(stringResource(R.string.settings_device_admin_desc), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (state.permissions.deviceAdminActive) stringResource(R.string.perm_status_ok) else stringResource(R.string.action_enable),
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldFocus
                    )
                }
            }
        }
        item {
            ToggleSettingCard(
                title = stringResource(R.string.settings_dnd_title),
                description = stringResource(R.string.settings_dnd_desc),
                checked = state.settings.enableDndByDefault,
                onCheckedChange = { enabled ->
                    if (enabled && !state.permissions.dndPolicyGranted) {
                        runCatching { context.startActivity(viewModel.permissionChecker.dndSettingsIntent()) }
                    }
                    viewModel.setEnableDndByDefault(enabled)
                }
            )
        }

        item { SectionHeader(stringResource(R.string.settings_section_modular)) }

        item {
            ToggleSettingCard(
                title = stringResource(R.string.settings_shorts_title),
                description = stringResource(R.string.settings_shorts_desc),
                checked = state.settings.blockYoutubeShorts,
                onCheckedChange = viewModel::setBlockYoutubeShorts
            )
        }
        item {
            ToggleSettingCard(
                title = stringResource(R.string.settings_reels_title),
                description = stringResource(R.string.settings_reels_desc),
                checked = state.settings.blockInstagramReels,
                onCheckedChange = viewModel::setBlockInstagramReels
            )
        }
        item {
            ExpressiveCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_domains_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(stringResource(R.string.settings_domains_desc), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Switch(
                        checked = state.settings.blockBrowserDomains,
                        onCheckedChange = viewModel::setBlockBrowserDomains
                    )
                }
                if (state.settings.blockBrowserDomains) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = domainInput,
                            onValueChange = { domainInput = it },
                            placeholder = { Text(stringResource(R.string.settings_domain_placeholder)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            viewModel.addBlockedDomain(domainInput)
                            domainInput = ""
                        }) {
                            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add), tint = EmeraldFocus)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.settings.blockedDomains.sorted().forEach { domain ->
                            InputChip(
                                selected = false,
                                onClick = { viewModel.removeBlockedDomain(domain) },
                                label = { Text(domain) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) }
                            )
                        }
                    }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.settings_section_general)) }

        item {
            ExpressiveCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_reset_hour_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = stringResource(R.string.settings_reset_hour_fmt, state.settings.dailyResetHour),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Row {
                        TextButton(onClick = { viewModel.setDailyResetHour((state.settings.dailyResetHour + 23) % 24) }) {
                            Text("-1h")
                        }
                        TextButton(onClick = { viewModel.setDailyResetHour((state.settings.dailyResetHour + 1) % 24) }) {
                            Text("+1h")
                        }
                    }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.settings_section_grayscale)) }

        item {
            ExpressiveCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_grayscale_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = if (state.permissions.writeSecureSettingsGranted) {
                                stringResource(R.string.settings_grayscale_granted)
                            } else {
                                stringResource(R.string.settings_grayscale_missing)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.settings.enableGrayscaleInFocus,
                        enabled = state.permissions.writeSecureSettingsGranted,
                        onCheckedChange = viewModel::setEnableGrayscaleInFocus
                    )
                }
                if (!state.permissions.writeSecureSettingsGranted) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = GrayscaleController.ADB_GRANT_COMMAND,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = EmeraldFocus,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSurfaceHighest, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("adb", GrayscaleController.ADB_GRANT_COMMAND))
                        Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_copy))
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.settings_privacy_footer),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = TextSecondary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
    )
}

@Composable
private fun ToggleSettingCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ExpressiveCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
