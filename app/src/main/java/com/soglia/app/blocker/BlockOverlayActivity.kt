package com.soglia.app.blocker

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.soglia.app.R
import com.soglia.app.core.designsystem.AmbientAuroraBackground
import com.soglia.app.core.designsystem.AmberContainer
import com.soglia.app.core.designsystem.AmberPause
import com.soglia.app.core.designsystem.BreathingRing
import com.soglia.app.core.designsystem.CoralContainer
import com.soglia.app.core.designsystem.CoralHard
import com.soglia.app.core.designsystem.EmeraldContainer
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.ObsidianOutline
import com.soglia.app.core.designsystem.ObsidianSurfaceElevated
import com.soglia.app.core.designsystem.SogliaTheme
import com.soglia.app.core.designsystem.StatusPill
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.core.designsystem.formatDurationCompact
import com.soglia.app.core.model.BlockReasonKind
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.UnlockSource
import com.soglia.app.core.util.InstalledAppsProvider
import com.soglia.app.data.repository.BrainDumpRepository
import com.soglia.app.domain.engine.BlockingStateMachine
import com.soglia.app.domain.usecase.ConsumeEmergencyPassUseCase
import com.soglia.app.domain.usecase.RequestTempUnlockUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * Calm, utility-first blocking screen:
 * - Blocked app icon & remaining time
 * - Breathing ring animation
 * - Primary "Torna al focus" CTA returning to Home
 * - 1-line Brain Dump capture directly on screen
 * - Friction flow tailored to LIGHT / STANDARD / HARD protection levels
 */
@AndroidEntryPoint
class BlockOverlayActivity : ComponentActivity() {

    @Inject lateinit var installedAppsProvider: InstalledAppsProvider
    @Inject lateinit var brainDumpRepository: BrainDumpRepository
    @Inject lateinit var requestTempUnlockUseCase: RequestTempUnlockUseCase
    @Inject lateinit var consumeEmergencyPassUseCase: ConsumeEmergencyPassUseCase
    @Inject lateinit var fallbackOverlayController: FallbackOverlayController
    @Inject lateinit var blockingStateMachine: BlockingStateMachine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        fallbackOverlayController.hide()
        renderIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        fallbackOverlayController.hide()
        renderIntent(intent)
    }

    private fun renderIntent(intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val level = runCatching {
            ProtectionLevel.valueOf(intent.getStringExtra(EXTRA_PROTECTION_LEVEL) ?: ProtectionLevel.STANDARD.name)
        }.getOrDefault(ProtectionLevel.STANDARD)
        val sourceId = intent.getLongExtra(EXTRA_SOURCE_ID, 0L)
        val sourceLabel = intent.getStringExtra(EXTRA_SOURCE_LABEL).orEmpty()
        val isSession = intent.getBooleanExtra(EXTRA_IS_SESSION, false)
        val blockUntilMs = intent.getLongExtra(EXTRA_BLOCK_UNTIL_MS, System.currentTimeMillis() + 60_000L)
        val passesTotal = intent.getIntExtra(EXTRA_PASSES_TOTAL, 0)
        val passesUsed = intent.getIntExtra(EXTRA_PASSES_USED, 0)
        val reasonKind = runCatching {
            BlockReasonKind.valueOf(intent.getStringExtra(EXTRA_REASON_KIND) ?: BlockReasonKind.RULE.name)
        }.getOrDefault(BlockReasonKind.RULE)
        val filterLabel = intent.getStringExtra(EXTRA_FILTER_LABEL)

        val appName = if (pkg.isNotBlank()) installedAppsProvider.getAppLabel(pkg) else getString(R.string.app_name)
        val appBitmap = rememberAppBitmap(pkg)

        setContent {
            SogliaTheme {
                BackHandler { goHome() }

                BlockOverlayScreen(
                    appName = appName,
                    appBitmap = appBitmap,
                    level = level,
                    sourceLabel = sourceLabel,
                    isSession = isSession,
                    blockUntilMs = blockUntilMs,
                    passesRemaining = (passesTotal - passesUsed).coerceAtLeast(0),
                    reasonKind = reasonKind,
                    filterLabel = filterLabel,
                    onReturnHome = { goHome() },
                    onSaveBrainDump = { text, reason ->
                        lifecycleScope.launch {
                            brainDumpRepository.addNote(
                                content = text,
                                sourcePackage = pkg.ifBlank { null },
                                reasonTag = reason
                            )
                            Toast.makeText(
                                this@BlockOverlayActivity,
                                getString(R.string.block_brain_dump_saved),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onUnlock = { source ->
                        lifecycleScope.launch {
                            val ok = if (source == UnlockSource.EMERGENCY_PASS && isSession) {
                                consumeEmergencyPassUseCase(sourceId, pkg)
                            } else {
                                requestTempUnlockUseCase(pkg, source)
                            }
                            if (ok) {
                                blockingStateMachine.clearOverlayCooldown()
                                finishAndReopenPackage(pkg)
                            }
                        }
                    }
                )
            }
        }
    }

    private fun rememberAppBitmap(pkg: String): Bitmap? {
        if (pkg.isBlank()) return null
        val drawable = installedAppsProvider.getAppIcon(pkg) ?: return null
        return runCatching {
            val w = drawable.intrinsicWidth.coerceAtLeast(96)
            val h = drawable.intrinsicHeight.coerceAtLeast(96)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(home) }
        finish()
    }

    private fun finishAndReopenPackage(pkg: String) {
        if (pkg.isNotBlank()) {
            val launch = packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                runCatching { startActivity(launch) }
            }
        }
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_PROTECTION_LEVEL = "extra_protection_level"
        const val EXTRA_SOURCE_ID = "extra_source_id"
        const val EXTRA_SOURCE_LABEL = "extra_source_label"
        const val EXTRA_IS_SESSION = "extra_is_session"
        const val EXTRA_BLOCK_UNTIL_MS = "extra_block_until_ms"
        const val EXTRA_PASSES_TOTAL = "extra_passes_total"
        const val EXTRA_PASSES_USED = "extra_passes_used"
        const val EXTRA_REASON_KIND = "extra_reason_kind"
        const val EXTRA_FILTER_LABEL = "extra_filter_label"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockOverlayScreen(
    appName: String,
    appBitmap: Bitmap?,
    level: ProtectionLevel,
    sourceLabel: String,
    isSession: Boolean,
    blockUntilMs: Long,
    passesRemaining: Int,
    reasonKind: BlockReasonKind,
    filterLabel: String?,
    onReturnHome: () -> Unit,
    onSaveBrainDump: (String, String?) -> Unit,
    onUnlock: (UnlockSource) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var remainingMs by remember(blockUntilMs) {
        mutableLongStateOf((blockUntilMs - System.currentTimeMillis()).coerceAtLeast(0L))
    }
    var thoughtText by remember { mutableStateOf("") }
    var selectedReason by remember { mutableStateOf<String?>(null) }

    // Live countdown tick while the overlay is visible
    LaunchedEffect(blockUntilMs) {
        while (remainingMs > 0L) {
            delay(1000L)
            remainingMs = (blockUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)
        }
    }

    val accentColor = when {
        reasonKind == BlockReasonKind.SETTINGS_GUARD || level == ProtectionLevel.HARD -> CoralHard
        level == ProtectionLevel.STANDARD -> AmberPause
        else -> EmeraldFocus
    }
    val containerTint = when {
        reasonKind == BlockReasonKind.SETTINGS_GUARD || level == ProtectionLevel.HARD -> CoralContainer
        level == ProtectionLevel.STANDARD -> AmberContainer
        else -> EmeraldContainer
    }

    val title = when (reasonKind) {
        BlockReasonKind.SETTINGS_GUARD -> stringResource(R.string.block_title_settings_guard)
        BlockReasonKind.CONTENT_FILTER -> stringResource(R.string.block_title_content_filter)
        BlockReasonKind.RULE -> if (level == ProtectionLevel.HARD) {
            stringResource(R.string.block_title_hard)
        } else {
            stringResource(R.string.block_title_default)
        }
    }

    val endTimeFormatted = remember(blockUntilMs) {
        runCatching {
            Instant.ofEpochMilli(blockUntilMs)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .format(DateTimeFormatter.ofPattern("HH:mm"))
        }.getOrDefault("--:--")
    }

    val reasonOptions = listOf(
        stringResource(R.string.block_reason_study),
        stringResource(R.string.block_reason_urgent),
        stringResource(R.string.block_reason_habit),
        stringResource(R.string.block_reason_boredom)
    )

    // Light friction state (8s breathing)
    var lightWaitLeft by remember { mutableIntStateOf(8) }
    LaunchedEffect(level, reasonKind) {
        if (level == ProtectionLevel.LIGHT && reasonKind == BlockReasonKind.RULE) {
            while (lightWaitLeft > 0) {
                delay(1000L)
                lightWaitLeft--
            }
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // Standard friction state (30s wait + phrase OR 5s hold)
    var standardWaitLeft by remember { mutableIntStateOf(30) }
    var phraseInput by remember { mutableStateOf("") }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    val targetPhrase = stringResource(R.string.block_standard_phrase_target)

    LaunchedEffect(level, reasonKind) {
        if (level == ProtectionLevel.STANDARD && reasonKind == BlockReasonKind.RULE) {
            while (standardWaitLeft > 0) {
                delay(1000L)
                standardWaitLeft--
            }
        }
    }

    // Hard Mode emergency pass state (20s wait)
    var emergencyFlowStarted by remember { mutableStateOf(false) }
    var emergencyWaitLeft by remember { mutableIntStateOf(20) }
    LaunchedEffect(emergencyFlowStarted) {
        if (emergencyFlowStarted) {
            while (emergencyWaitLeft > 0) {
                delay(1000L)
                emergencyWaitLeft--
            }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    AmbientAuroraBackground(
        primaryGlow = accentColor,
        secondaryGlow = if (level == ProtectionLevel.HARD) com.soglia.app.core.designsystem.IndigoDeep else EmeraldFocus,
        intensity = 0.22f,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top badge
            StatusPill(
                text = when (reasonKind) {
                    BlockReasonKind.SETTINGS_GUARD -> "Hard Mode Guard"
                    BlockReasonKind.CONTENT_FILTER -> filterLabel ?: sourceLabel
                    BlockReasonKind.RULE -> sourceLabel.ifBlank {
                        when (level) {
                            ProtectionLevel.LIGHT -> stringResource(R.string.level_light)
                            ProtectionLevel.STANDARD -> stringResource(R.string.level_standard)
                            ProtectionLevel.HARD -> stringResource(R.string.level_hard)
                        }
                    }
                },
                accentColor = accentColor,
                containerColor = containerTint
            )

            Spacer(Modifier.height(24.dp))

            // Breathing ring containing blocked app icon
            BreathingRing(accentColor = accentColor, size = 180.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (appBitmap != null && reasonKind != BlockReasonKind.SETTINGS_GUARD) {
                        Image(
                            bitmap = appBitmap.asImageBitmap(),
                            contentDescription = appName,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(containerTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (reasonKind) {
                                    BlockReasonKind.SETTINGS_GUARD -> Icons.Rounded.Shield
                                    BlockReasonKind.RULE -> if (level == ProtectionLevel.HARD) Icons.Rounded.Lock else Icons.Rounded.Spa
                                    BlockReasonKind.CONTENT_FILTER -> Icons.Rounded.Spa
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (reasonKind == BlockReasonKind.RULE) formatDurationCompact(remainingMs) else appName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = when (reasonKind) {
                    BlockReasonKind.SETTINGS_GUARD -> stringResource(R.string.block_subtitle_settings_guard)
                    BlockReasonKind.CONTENT_FILTER -> filterLabel?.let { "$appName • $it" } ?: appName
                    BlockReasonKind.RULE -> "$appName • " + stringResource(R.string.block_subtitle_until, endTimeFormatted)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))

            // Primary CTA: Return to Focus / Home
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onReturnHome()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldFocus,
                    contentColor = ObsidianBackground
                )
            ) {
                Text(
                    text = stringResource(R.string.block_return_home),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(Modifier.height(18.dp))

            // 1-line Brain Dump capture
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurfaceElevated
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = thoughtText,
                        onValueChange = { thoughtText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.block_brain_dump_placeholder),
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldFocus,
                            unfocusedBorderColor = ObsidianOutline.copy(alpha = 0f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    IconButton(
                        onClick = {
                            if (thoughtText.isNotBlank()) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSaveBrainDump(thoughtText, selectedReason)
                                thoughtText = ""
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.action_save),
                            tint = if (thoughtText.isNotBlank()) EmeraldFocus else TextSecondary
                        )
                    }
                }
            }

            // Protection-level-specific friction panel (only for RULE blocks)
            if (reasonKind == BlockReasonKind.RULE) {
                Spacer(Modifier.height(22.dp))
                when (level) {
                    ProtectionLevel.LIGHT -> {
                        Text(
                            text = stringResource(R.string.block_reason_prompt),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            reasonOptions.forEach { reason ->
                                FilterChip(
                                    selected = selectedReason == reason,
                                    onClick = { selectedReason = reason },
                                    label = { Text(reason) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldContainer,
                                        selectedLabelColor = EmeraldFocus
                                    )
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { onUnlock(UnlockSource.LIGHT_PAUSE) },
                            enabled = lightWaitLeft == 0 && selectedReason != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = if (lightWaitLeft > 0) {
                                    stringResource(R.string.block_light_wait_fmt, lightWaitLeft)
                                } else {
                                    stringResource(R.string.block_light_unlock_cta)
                                }
                            )
                        }
                    }

                    ProtectionLevel.STANDARD -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = ObsidianSurfaceElevated
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.block_standard_wait_fmt, standardWaitLeft),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberPause
                                )
                                Spacer(Modifier.height(10.dp))
                                if (standardWaitLeft == 0) {
                                    Text(
                                        text = "${stringResource(R.string.block_standard_phrase_prompt)} \"$targetPhrase\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = phraseInput,
                                        onValueChange = { phraseInput = it },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = { onUnlock(UnlockSource.STANDARD_FRICTION) },
                                        enabled = phraseInput.trim().equals(targetPhrase, ignoreCase = true),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text(stringResource(R.string.block_standard_unlock_cta))
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    // Alternative 5-second long-press unlock
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(AmberContainer)
                                            .pointerInput(Unit) {
                                                detectTapGestures(
                                                    onPress = {
                                                        val job = scope.launch {
                                                            val steps = 50
                                                            for (i in 1..steps) {
                                                                delay(100L)
                                                                holdProgress = i / steps.toFloat()
                                                            }
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            onUnlock(UnlockSource.STANDARD_FRICTION)
                                                        }
                                                        tryAwaitRelease()
                                                        job.cancel()
                                                        holdProgress = 0f
                                                    }
                                                )
                                            }
                                            .padding(vertical = 12.dp, horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = stringResource(R.string.block_standard_hold_cta),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = AmberPause
                                            )
                                            if (holdProgress > 0f) {
                                                Spacer(Modifier.height(6.dp))
                                                LinearProgressIndicator(
                                                    progress = { holdProgress },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    color = AmberPause
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ProtectionLevel.HARD -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = CoralContainer.copy(alpha = 0.65f)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (!isSession || passesRemaining <= 0) {
                                    Text(
                                        text = stringResource(R.string.block_hard_no_passes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                } else if (!emergencyFlowStarted) {
                                    TextButton(onClick = { emergencyFlowStarted = true }) {
                                        Text(
                                            text = stringResource(R.string.block_hard_emergency_cta, passesRemaining),
                                            color = CoralHard
                                        )
                                    }
                                } else if (emergencyWaitLeft > 0) {
                                    Text(
                                        text = stringResource(R.string.block_hard_emergency_wait_fmt, emergencyWaitLeft),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CoralHard
                                    )
                                } else {
                                    Button(
                                        onClick = { onUnlock(UnlockSource.EMERGENCY_PASS) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CoralHard,
                                            contentColor = TextPrimary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(stringResource(R.string.block_hard_emergency_confirm))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
