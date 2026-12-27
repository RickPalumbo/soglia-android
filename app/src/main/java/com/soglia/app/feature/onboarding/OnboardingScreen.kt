package com.soglia.app.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soglia.app.R
import com.soglia.app.core.designsystem.AmberContainer
import com.soglia.app.core.designsystem.AmberPause
import com.soglia.app.core.designsystem.AppIconAvatar
import com.soglia.app.core.designsystem.BreathingRing
import com.soglia.app.core.model.AppGroupPreset
import com.soglia.app.core.designsystem.EmeraldContainer
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.ObsidianSurfaceElevated
import com.soglia.app.core.designsystem.StatusPill
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (state.showDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.setDisclosureVisible(false) },
            title = { Text(stringResource(R.string.disclosure_title)) },
            text = { Text(stringResource(R.string.disclosure_body)) },
            confirmButton = {
                Button(onClick = {
                    viewModel.setDisclosureVisible(false)
                    runCatching { context.startActivity(viewModel.permissionChecker.accessibilitySettingsIntent()) }
                }) {
                    Text(stringResource(R.string.disclosure_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setDisclosureVisible(false) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .safeDrawingPadding()
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = EmeraldFocus
            )
            Text(
                text = stringResource(R.string.onboarding_step_indicator, state.step + 1),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }

        Spacer(Modifier.height(16.dp))

        // Progress dots
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (idx <= state.step) EmeraldFocus else ObsidianSurfaceElevated)
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        AnimatedContent(
            targetState = state.step,
            modifier = Modifier.weight(1f),
            label = "onboarding_step"
        ) { step ->
            when (step) {
                0 -> OnboardingValueStep()
                1 -> OnboardingAppsStep(
                    state = state,
                    onToggle = viewModel::togglePackage
                )
                else -> OnboardingPermissionsStep(
                    state = state,
                    onRequestAccessibility = { viewModel.setDisclosureVisible(true) },
                    onRequestUsage = {
                        runCatching { context.startActivity(viewModel.permissionChecker.usageAccessSettingsIntent()) }
                    },
                    onRequestOverlay = {
                        runCatching { context.startActivity(viewModel.permissionChecker.overlaySettingsIntent()) }
                    }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.step > 0) {
                OutlinedButton(
                    onClick = viewModel::prevStep,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.action_back))
                }
            }
            Button(
                onClick = {
                    if (state.step < 2) viewModel.nextStep()
                    else viewModel.completeOnboarding(onFinished)
                },
                modifier = Modifier
                    .weight(if (state.step > 0) 1.6f else 1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldFocus,
                    contentColor = ObsidianBackground
                )
            ) {
                Text(
                    text = if (state.step < 2) stringResource(R.string.action_continue)
                    else stringResource(R.string.onboarding_finish),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingValueStep() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BreathingRing(accentColor = EmeraldFocus, size = 190.dp) {
            Icon(
                imageVector = Icons.Rounded.Spa,
                contentDescription = null,
                tint = EmeraldFocus,
                modifier = Modifier.size(54.dp)
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            text = stringResource(R.string.onboarding_title_1),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.onboarding_body_1),
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary
        )
        Spacer(Modifier.height(22.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill(stringResource(R.string.onboarding_pill_local), EmeraldFocus, EmeraldContainer)
            StatusPill(stringResource(R.string.onboarding_pill_battery), EmeraldFocus, EmeraldContainer)
            StatusPill(stringResource(R.string.onboarding_pill_hard), AmberPause, AmberContainer)
        }
    }
}

@Composable
private fun OnboardingAppsStep(
    state: OnboardingUiState,
    onToggle: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredApps = remember(state.apps, searchQuery) {
        if (searchQuery.isBlank()) state.apps
        else state.apps.filter { it.appName.contains(searchQuery, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.onboarding_title_2),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.onboarding_body_2),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(10.dp))
        StatusPill(
            text = stringResource(R.string.onboarding_selected_count, state.selectedPackages.size),
            accentColor = EmeraldFocus,
            containerColor = EmeraldContainer
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.search_apps_placeholder)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        if (filteredApps.isEmpty()) {
            Text(
                text = stringResource(R.string.onboarding_no_apps_found),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val checked = app.packageName in state.selectedPackages
                    val groupLabel = when (app.suggestedGroup) {
                        AppGroupPreset.SOCIAL -> stringResource(R.string.group_social)
                        AppGroupPreset.VIDEO -> stringResource(R.string.group_video)
                        AppGroupPreset.GAMES -> stringResource(R.string.group_games)
                        AppGroupPreset.MESSAGING -> stringResource(R.string.group_messaging)
                        AppGroupPreset.CUSTOM -> stringResource(R.string.group_custom)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (checked) EmeraldContainer.copy(alpha = 0.5f) else ObsidianSurfaceElevated)
                            .clickable { onToggle(app.packageName) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconAvatar(packageName = app.packageName, appName = app.appName, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = groupLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggle(app.packageName) },
                            colors = CheckboxDefaults.colors(checkedColor = EmeraldFocus)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPermissionsStep(
    state: OnboardingUiState,
    onRequestAccessibility: () -> Unit,
    onRequestUsage: () -> Unit,
    onRequestOverlay: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.onboarding_title_3),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Text(
            text = stringResource(R.string.onboarding_body_3),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(6.dp))

        WizardPermissionRow(
            icon = Icons.Rounded.AccessibilityNew,
            title = stringResource(R.string.perm_accessibility_title),
            description = stringResource(R.string.perm_accessibility_desc),
            granted = state.permissions.accessibilityEnabled,
            onClick = onRequestAccessibility
        )
        WizardPermissionRow(
            icon = Icons.Rounded.BarChart,
            title = stringResource(R.string.perm_usage_title),
            description = stringResource(R.string.perm_usage_desc),
            granted = state.permissions.usageStatsGranted,
            onClick = onRequestUsage
        )
        WizardPermissionRow(
            icon = Icons.Rounded.Layers,
            title = stringResource(R.string.perm_overlay_title),
            description = stringResource(R.string.perm_overlay_desc),
            granted = state.permissions.overlayGranted,
            onClick = onRequestOverlay
        )
    }
}

@Composable
private fun WizardPermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    granted: Boolean,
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
            Spacer(Modifier.width(14.dp))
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
            Spacer(Modifier.width(10.dp))
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.perm_status_ok),
                    tint = EmeraldFocus
                )
            } else {
                StatusPill(
                    text = stringResource(R.string.action_enable),
                    accentColor = AmberPause,
                    containerColor = AmberContainer
                )
            }
        }
    }
}
