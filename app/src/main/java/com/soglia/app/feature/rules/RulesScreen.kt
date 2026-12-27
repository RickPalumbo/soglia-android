package com.soglia.app.feature.rules

import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.soglia.app.core.designsystem.CoralContainer
import com.soglia.app.core.designsystem.CoralHard
import com.soglia.app.core.designsystem.EmeraldContainer
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.ObsidianSurfaceElevated
import com.soglia.app.core.designsystem.StatusPill
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.core.model.AppGroupPreset
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.InstalledAppInfo
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.RuleType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: RulesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var appSearchQuery by remember { mutableStateOf("") }
    var allowedSearchQuery by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshInstalledApps()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val lockedToast = stringResource(R.string.rules_locked_toast)
    LaunchedEffect(state.lockedMessageFlag) {
        if (state.lockedMessageFlag) {
            Toast.makeText(context, lockedToast, Toast.LENGTH_SHORT).show()
            viewModel.clearLockedMessage()
        }
    }

    state.editingRule?.let { draft ->
        RuleEditorDialog(
            initial = draft,
            installedApps = state.installedApps,
            onDismiss = viewModel::dismissEditor,
            onSave = viewModel::saveRule
        )
    }

    val schedules = state.rules.filter { it.ruleType == RuleType.SCHEDULE }
    val limits = state.rules.filter { it.ruleType == RuleType.TIME_LIMIT || it.ruleType == RuleType.OPEN_LIMIT }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(
                text = stringResource(R.string.rules_title),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            if (state.hasActiveHardLock) {
                Spacer(Modifier.height(10.dp))
                ExpressiveCard(
                    containerColor = CoralContainer.copy(alpha = 0.7f),
                    borderColor = CoralHard.copy(alpha = 0.4f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = CoralHard)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.rules_hard_lock_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianBackground,
            contentColor = EmeraldFocus
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.rules_tab_apps), maxLines = 1) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.rules_tab_schedules), maxLines = 1) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(stringResource(R.string.rules_tab_limits), maxLines = 1) }
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text(stringResource(R.string.rules_tab_allowed), maxLines = 1) }
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    val sortedApps = state.installedApps
                        .filter {
                            appSearchQuery.isBlank() ||
                                it.appName.contains(appSearchQuery, ignoreCase = true)
                        }
                        .sortedWith(
                            compareByDescending<InstalledAppInfo> { it.packageName in state.distractingPackages }
                                .thenBy { it.suggestedGroup == AppGroupPreset.CUSTOM }
                                .thenBy { it.appName.lowercase() }
                        )

                    item {
                        ExpressiveCard {
                            Text(
                                text = stringResource(R.string.rules_distracting_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            StatusPill(
                                text = stringResource(R.string.rules_distracting_count_fmt, state.distractingPackages.size),
                                accentColor = if (state.distractingPackages.isEmpty()) AmberPause else EmeraldFocus,
                                containerColor = if (state.distractingPackages.isEmpty()) AmberContainer else EmeraldContainer
                            )
                        }
                    }

                    item {
                        Text(
                            text = stringResource(R.string.rules_distracting_presets),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                AppGroupPreset.SOCIAL to R.string.group_social,
                                AppGroupPreset.VIDEO to R.string.group_video,
                                AppGroupPreset.GAMES to R.string.group_games,
                                AppGroupPreset.MESSAGING to R.string.group_messaging
                            ).forEach { (group, labelRes) ->
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.selectGroupAsDistracting(group) },
                                    label = { Text("+ " + stringResource(labelRes)) }
                                )
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = appSearchQuery,
                            onValueChange = { appSearchQuery = it },
                            placeholder = { Text(stringResource(R.string.search_apps_placeholder)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (sortedApps.isEmpty()) {
                        item {
                            ExpressiveCard {
                                Text(
                                    text = stringResource(R.string.onboarding_no_apps_found),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        items(sortedApps, key = { "distract_${it.packageName}" }) { app ->
                            val selected = app.packageName in state.distractingPackages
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
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) CoralContainer.copy(alpha = 0.45f) else ObsidianSurfaceElevated)
                                    .clickable { viewModel.toggleDistractingPackage(app.packageName) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconAvatar(packageName = app.packageName, appName = app.appName, size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(groupLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Checkbox(
                                    checked = selected,
                                    onCheckedChange = { viewModel.toggleDistractingPackage(app.packageName) },
                                    colors = CheckboxDefaults.colors(checkedColor = CoralHard)
                                )
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Text(
                            text = stringResource(R.string.rules_presets_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    viewModel.openPresetSchedule("Studio", 14 * 60, 18 * 60, BlockRule.WEEKDAYS_MASK, ProtectionLevel.STANDARD)
                                },
                                label = { Text(stringResource(R.string.rules_preset_study)) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    viewModel.openPresetSchedule("Sonno", 23 * 60, 7 * 60 + 30, BlockRule.ALL_DAYS_MASK, ProtectionLevel.HARD)
                                },
                                label = { Text(stringResource(R.string.rules_preset_sleep)) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    viewModel.openPresetSchedule("Mattina Detox", 6 * 60 + 30, 9 * 60 + 30, BlockRule.ALL_DAYS_MASK, ProtectionLevel.LIGHT)
                                },
                                label = { Text(stringResource(R.string.rules_preset_morning)) }
                            )
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = { viewModel.openNewRuleEditor(RuleType.SCHEDULE) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.rules_add_schedule))
                        }
                    }

                    if (schedules.isEmpty()) {
                        item {
                            ExpressiveCard {
                                Text(
                                    text = stringResource(R.string.rules_empty_schedules),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        items(schedules, key = { it.id }) { rule ->
                            RuleCard(
                                rule = rule,
                                locked = !viewModel.canModifyRule(rule),
                                onEdit = { viewModel.editRule(rule) },
                                onToggle = { enabled -> viewModel.toggleRuleEnabled(rule, enabled) },
                                onDelete = { viewModel.deleteRule(rule) }
                            )
                        }
                    }
                }

                2 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.openNewRuleEditor(RuleType.TIME_LIMIT) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.rules_add_time_limit))
                            }
                            OutlinedButton(
                                onClick = { viewModel.openNewRuleEditor(RuleType.OPEN_LIMIT) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.rules_add_open_limit))
                            }
                        }
                    }

                    if (limits.isEmpty()) {
                        item {
                            ExpressiveCard {
                                Text(
                                    text = stringResource(R.string.rules_empty_limits),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        items(limits, key = { it.id }) { rule ->
                            RuleCard(
                                rule = rule,
                                locked = !viewModel.canModifyRule(rule),
                                onEdit = { viewModel.editRule(rule) },
                                onToggle = { enabled -> viewModel.toggleRuleEnabled(rule, enabled) },
                                onDelete = { viewModel.deleteRule(rule) }
                            )
                        }
                    }
                }

                else -> {
                    val filteredAllowed = state.installedApps.filter {
                        allowedSearchQuery.isBlank() ||
                            it.appName.contains(allowedSearchQuery, ignoreCase = true)
                    }
                    item {
                        ExpressiveCard {
                            Text(
                                text = stringResource(R.string.rules_always_allowed_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = allowedSearchQuery,
                            onValueChange = { allowedSearchQuery = it },
                            placeholder = { Text(stringResource(R.string.search_apps_placeholder)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(filteredAllowed, key = { it.packageName }) { app ->
                        val allowed = app.packageName in state.alwaysAllowedPackages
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
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (allowed) EmeraldContainer.copy(alpha = 0.5f) else ObsidianSurfaceElevated)
                                .clickable { viewModel.toggleAlwaysAllowed(app.packageName) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconAvatar(packageName = app.packageName, appName = app.appName, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(groupLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Checkbox(
                                checked = allowed,
                                onCheckedChange = { viewModel.toggleAlwaysAllowed(app.packageName) },
                                colors = CheckboxDefaults.colors(checkedColor = EmeraldFocus)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleCard(
    rule: BlockRule,
    locked: Boolean,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val accent = when (rule.protectionLevel) {
        ProtectionLevel.HARD -> CoralHard
        ProtectionLevel.STANDARD -> AmberPause
        ProtectionLevel.LIGHT -> EmeraldFocus
    }
    val container = when (rule.protectionLevel) {
        ProtectionLevel.HARD -> CoralContainer
        ProtectionLevel.STANDARD -> AmberContainer
        ProtectionLevel.LIGHT -> EmeraldContainer
    }
    val subtitle = when (rule.ruleType) {
        RuleType.SCHEDULE -> {
            val start = formatMinutesOfDay(rule.startMinutesOfDay)
            val end = formatMinutesOfDay(rule.endMinutesOfDay)
            val suffix = if (rule.isOvernight) " • +1g" else ""
            "$start – $end$suffix • ${rule.targetPackages.size} app"
        }
        RuleType.TIME_LIMIT -> stringResource(R.string.rules_time_limit_fmt, rule.dailyLimitMinutes) + " • ${rule.targetPackages.size} app"
        RuleType.OPEN_LIMIT -> stringResource(R.string.rules_open_limit_fmt, rule.dailyOpenLimit) + " • ${rule.targetPackages.size} app"
    }

    ExpressiveCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary
                    )
                    if (locked) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = CoralHard,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                StatusPill(
                    text = when (rule.protectionLevel) {
                        ProtectionLevel.LIGHT -> stringResource(R.string.level_light)
                        ProtectionLevel.STANDARD -> stringResource(R.string.level_standard)
                        ProtectionLevel.HARD -> stringResource(R.string.level_hard)
                    },
                    accentColor = accent,
                    containerColor = container
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Switch(checked = rule.enabled, onCheckedChange = onToggle)
                IconButton(onClick = onDelete, enabled = !locked) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = if (locked) TextSecondary.copy(alpha = 0.4f) else TextSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorDialog(
    initial: BlockRule,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (BlockRule) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var level by remember { mutableStateOf(initial.protectionLevel) }
    var startHour by remember { mutableIntStateOf(initial.startMinutesOfDay / 60) }
    var startMin by remember { mutableIntStateOf(initial.startMinutesOfDay % 60) }
    var endHour by remember { mutableIntStateOf(initial.endMinutesOfDay / 60) }
    var endMin by remember { mutableIntStateOf(initial.endMinutesOfDay % 60) }
    var daysMask by remember { mutableIntStateOf(initial.daysOfWeekMask) }
    var dailyLimit by remember { mutableStateOf(initial.dailyLimitMinutes.toString()) }
    var dailyOpens by remember { mutableStateOf(initial.dailyOpenLimit.toString()) }
    var selectedPackages by remember { mutableStateOf(initial.targetPackages) }
    var editorSearch by remember { mutableStateOf("") }

    val dayLabels = listOf(
        stringResource(R.string.day_mon),
        stringResource(R.string.day_tue),
        stringResource(R.string.day_wed),
        stringResource(R.string.day_thu),
        stringResource(R.string.day_fri),
        stringResource(R.string.day_sat),
        stringResource(R.string.day_sun)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rules_editor_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.rules_editor_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Protection Level
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProtectionLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = level == lvl,
                            onClick = { level = lvl },
                            label = {
                                Text(
                                    when (lvl) {
                                        ProtectionLevel.LIGHT -> stringResource(R.string.level_light)
                                        ProtectionLevel.STANDARD -> stringResource(R.string.level_standard)
                                        ProtectionLevel.HARD -> stringResource(R.string.level_hard)
                                    }
                                )
                            }
                        )
                    }
                }

                when (initial.ruleType) {
                    RuleType.SCHEDULE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimeStepperColumn(
                                label = stringResource(R.string.rules_editor_start_time),
                                hour = startHour,
                                minute = startMin,
                                onChange = { h, m -> startHour = h; startMin = m },
                                modifier = Modifier.weight(1f)
                            )
                            TimeStepperColumn(
                                label = stringResource(R.string.rules_editor_end_time),
                                hour = endHour,
                                minute = endMin,
                                onChange = { h, m -> endHour = h; endMin = m },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if ((startHour * 60 + startMin) > (endHour * 60 + endMin)) {
                            Text(
                                text = stringResource(R.string.rules_editor_overnight_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberPause
                            )
                        }
                        Text(stringResource(R.string.rules_editor_days), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            dayLabels.forEachIndexed { idx, label ->
                                val bit = 1 shl idx
                                val active = (daysMask and bit) != 0
                                FilterChip(
                                    selected = active,
                                    onClick = { daysMask = daysMask xor bit },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    RuleType.TIME_LIMIT -> {
                        OutlinedTextField(
                            value = dailyLimit,
                            onValueChange = { dailyLimit = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text(stringResource(R.string.rules_editor_daily_minutes)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    RuleType.OPEN_LIMIT -> {
                        OutlinedTextField(
                            value = dailyOpens,
                            onValueChange = { dailyOpens = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text(stringResource(R.string.rules_editor_daily_opens)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Group Preset quick-select
                Text(stringResource(R.string.rules_editor_group), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(AppGroupPreset.SOCIAL, AppGroupPreset.VIDEO, AppGroupPreset.GAMES, AppGroupPreset.MESSAGING).forEach { group ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val groupPkgs = installedApps.filter { it.suggestedGroup == group }.map { it.packageName }.toSet()
                                selectedPackages = selectedPackages + groupPkgs
                            },
                            label = {
                                Text(
                                    when (group) {
                                        AppGroupPreset.SOCIAL -> stringResource(R.string.group_social)
                                        AppGroupPreset.VIDEO -> stringResource(R.string.group_video)
                                        AppGroupPreset.GAMES -> stringResource(R.string.group_games)
                                        AppGroupPreset.MESSAGING -> stringResource(R.string.group_messaging)
                                        AppGroupPreset.CUSTOM -> stringResource(R.string.group_custom)
                                    }
                                )
                            }
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.rules_editor_select_apps, selectedPackages.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = editorSearch,
                    onValueChange = { editorSearch = it },
                    placeholder = { Text(stringResource(R.string.search_apps_placeholder)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                val filteredEditorApps = remember(installedApps, editorSearch, selectedPackages) {
                    installedApps
                        .filter {
                            editorSearch.isBlank() ||
                                it.appName.contains(editorSearch, ignoreCase = true)
                        }
                        .sortedWith(
                            compareByDescending<InstalledAppInfo> { it.packageName in selectedPackages }
                                .thenBy { it.appName.lowercase() }
                        )
                }
                filteredEditorApps.forEach { app ->
                    val checked = app.packageName in selectedPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedPackages = if (checked) selectedPackages - app.packageName else selectedPackages + app.packageName
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconAvatar(packageName = app.packageName, appName = app.appName, size = 30.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(app.appName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                selectedPackages = if (checked) selectedPackages - app.packageName else selectedPackages + app.packageName
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.ifBlank { "Regola" },
                            protectionLevel = level,
                            startMinutesOfDay = (startHour * 60 + startMin).coerceIn(0, 1439),
                            endMinutesOfDay = (endHour * 60 + endMin).coerceIn(0, 1439),
                            daysOfWeekMask = daysMask.takeIf { it != 0 } ?: BlockRule.ALL_DAYS_MASK,
                            dailyLimitMinutes = dailyLimit.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                            dailyOpenLimit = dailyOpens.toIntOrNull()?.coerceAtLeast(1) ?: 5,
                            targetPackages = selectedPackages
                        )
                    )
                },
                enabled = selectedPackages.isNotEmpty()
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

@Composable
private fun TimeStepperColumn(
    label: String,
    hour: Int,
    minute: Int,
    onChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurfaceElevated)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            text = String.format("%02d:%02d", hour, minute),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(onClick = { onChange((hour + 23) % 24, minute) }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("-1h") }
            TextButton(onClick = { onChange((hour + 1) % 24, minute) }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("+1h") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(
                onClick = {
                    val total = (hour * 60 + minute - 15 + 1440) % 1440
                    onChange(total / 60, total % 60)
                },
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) { Text("-15m") }
            TextButton(
                onClick = {
                    val total = (hour * 60 + minute + 15) % 1440
                    onChange(total / 60, total % 60)
                },
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) { Text("+15m") }
        }
    }
}

private fun formatMinutesOfDay(minutes: Int): String =
    String.format("%02d:%02d", (minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
