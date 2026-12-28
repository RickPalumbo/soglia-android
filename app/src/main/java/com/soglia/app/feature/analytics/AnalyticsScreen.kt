package com.soglia.app.feature.analytics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.soglia.app.core.designsystem.AppIconAvatar
import com.soglia.app.core.designsystem.CoralContainer
import com.soglia.app.core.designsystem.CoralHard
import com.soglia.app.core.designsystem.CyanWater
import com.soglia.app.core.designsystem.EmeraldContainer
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.IndigoContainer
import com.soglia.app.core.designsystem.IndigoDeep
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.ObsidianOutlineSubtle
import com.soglia.app.core.designsystem.ObsidianSurfaceElevated
import com.soglia.app.core.designsystem.ObsidianSurfaceHighest
import com.soglia.app.core.designsystem.SogliaMotion
import com.soglia.app.core.designsystem.StatusPill
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.core.designsystem.formatMinutesHuman
import com.soglia.app.core.model.AppUsageSummary
import com.soglia.app.core.model.DailyUsagePoint
import com.soglia.app.core.model.FocusScoreBreakdown
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class ChartMode { BARS, SCORE }

@Composable
fun AnalyticsScreen(
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh(force = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val score = state.snapshot?.focusScore?.score ?: 50
    val (auroraPrimary, auroraSecondary) = when {
        score >= 75 -> EmeraldFocus to CyanWater
        score >= 50 -> IndigoDeep to EmeraldFocus
        else -> AmberPause to CoralHard
    }

    AmbientAuroraBackground(
        primaryGlow = auroraPrimary,
        secondaryGlow = auroraSecondary,
        intensity = 0.16f,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = contentPadding.calculateTopPadding() + 14.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with refresh action
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.analytics_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.analytics_subtitle_local),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ObsidianSurfaceElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, ObsidianOutlineSubtle)
                    ) {
                        IconButton(onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.refresh(force = true)
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.analytics_refresh_cd),
                                tint = TextPrimary
                            )
                        }
                    }
                }
            }

            if (!state.usageStatsGranted) {
                item {
                    ExpressiveCard(
                        containerColor = AmberContainer.copy(alpha = 0.85f),
                        borderColor = AmberPause.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = stringResource(R.string.analytics_usage_missing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                runCatching { context.startActivity(viewModel.permissionChecker.usageAccessSettingsIntent()) }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberPause,
                                contentColor = ObsidianBackground
                            )
                        ) {
                            Text(stringResource(R.string.action_open_settings))
                        }
                    }
                }
            }

            state.snapshot?.let { snap ->
                // 1. Radial Focus Score Gauge Hero
                item {
                    FocusScoreGaugeCard(
                        breakdown = snap.focusScore,
                        accentColor = auroraPrimary,
                        secondaryColor = auroraSecondary
                    )
                }

                // 2. 2x2 Bento KPI Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BentoKpiCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.PhoneAndroid,
                                label = stringResource(R.string.analytics_screen_time_today),
                                value = formatMinutesHuman(snap.totalScreenTimeMinutes),
                                subtitle = null,
                                accent = IndigoDeep
                            )
                            BentoKpiCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Bolt,
                                label = stringResource(R.string.analytics_kpi_focus_today),
                                value = formatMinutesHuman(snap.focusedMinutesToday),
                                subtitle = null,
                                accent = EmeraldFocus
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BentoKpiCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Shield,
                                label = stringResource(R.string.analytics_reclaimed_today),
                                value = formatMinutesHuman(snap.reclaimedMinutesToday),
                                subtitle = if (snap.blockedAttemptsToday > 0) {
                                    stringResource(R.string.analytics_kpi_blocks_fmt, snap.blockedAttemptsToday)
                                } else null,
                                accent = CyanWater
                            )
                            BentoKpiCard(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.LocalFireDepartment,
                                label = stringResource(R.string.analytics_kpi_streak),
                                value = stringResource(R.string.home_metric_days_fmt, snap.streakDays),
                                subtitle = null,
                                accent = AmberPause
                            )
                        }
                    }
                }

                // 3. Attention Balance Multi-Segment Capsule
                item {
                    val usefulMinutes = (snap.totalScreenTimeMinutes - snap.distractingMinutesToday).coerceAtLeast(0)
                    AttentionBalanceCard(
                        focusMinutes = snap.focusedMinutesToday,
                        usefulMinutes = usefulMinutes,
                        distractingMinutes = snap.distractingMinutesToday
                    )
                }

                // 4. Interactive 7-Day Trend Chart (Bars vs Bezier Score Curve)
                item {
                    InteractiveWeeklyChartCard(points = snap.weeklyTrend)
                }

                // 5. Redesigned Top Apps Card with Filter Chips & Real App Icons
                item {
                    TopAppsCard(
                        apps = snap.topApps,
                        totalScreenMinutes = snap.totalScreenTimeMinutes
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusScoreGaugeCard(
    breakdown: FocusScoreBreakdown,
    accentColor: Color,
    secondaryColor: Color
) {
    var showFormula by remember { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = (breakdown.score / 100f).coerceIn(0f, 1f),
        animationSpec = SogliaMotion.spatialSpring(),
        label = "score_gauge_progress"
    )
    val animatedScore by animateIntAsState(
        targetValue = breakdown.score,
        animationSpec = SogliaMotion.spatialSpring(),
        label = "score_gauge_value"
    )

    val (tierLabel, tierColor, tierContainer) = when {
        breakdown.score >= 75 -> Triple(stringResource(R.string.analytics_score_tier_excellent), EmeraldFocus, EmeraldContainer)
        breakdown.score >= 50 -> Triple(stringResource(R.string.analytics_score_tier_good), IndigoDeep, IndigoContainer)
        breakdown.score >= 30 -> Triple(stringResource(R.string.analytics_score_tier_growing), AmberPause, AmberContainer)
        else -> Triple(stringResource(R.string.analytics_score_tier_distracted), CoralHard, CoralContainer)
    }

    ExpressiveCard(
        containerColor = ObsidianSurfaceElevated.copy(alpha = 0.88f),
        borderColor = accentColor.copy(alpha = 0.28f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(216.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val diameter = size.minDimension
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = diameter * 0.41f
                    val strokePx = 14.dp.toPx()
                    val startAngle = 150f
                    val sweepTotal = 240f

                    // Subtle outer radial tick marks
                    val tickCount = 24
                    for (i in 0..tickCount) {
                        val deg = startAngle + (sweepTotal / tickCount) * i
                        val rad = deg * (PI / 180.0)
                        val inner = radius + strokePx * 0.85f
                        val outer = inner + if (i % 6 == 0) 7.dp.toPx() else 3.5.dp.toPx()
                        drawLine(
                            color = ObsidianOutlineSubtle.copy(alpha = if (i % 6 == 0) 0.9f else 0.55f),
                            start = Offset(
                                center.x + (inner * cos(rad)).toFloat(),
                                center.y + (inner * sin(rad)).toFloat()
                            ),
                            end = Offset(
                                center.x + (outer * cos(rad)).toFloat(),
                                center.y + (outer * sin(rad)).toFloat()
                            ),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    val topLeft = Offset(center.x - radius, center.y - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)

                    // Background track arc
                    drawArc(
                        color = ObsidianSurfaceHighest,
                        startAngle = startAngle,
                        sweepAngle = sweepTotal,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Gradient active arc
                    val activeSweep = (sweepTotal * animatedProgress).coerceAtLeast(3f)
                    drawArc(
                        brush = Brush.sweepGradient(
                            colorStops = arrayOf(
                                0.0f to secondaryColor,
                                0.5f to accentColor,
                                1.0f to secondaryColor
                            ),
                            center = center
                        ),
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Glowing endpoint orb
                    val endRad = (startAngle + activeSweep) * (PI / 180.0)
                    val tip = Offset(
                        center.x + (radius * cos(endRad)).toFloat(),
                        center.y + (radius * sin(endRad)).toFloat()
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = 0.35f),
                        radius = 12.dp.toPx(),
                        center = tip
                    )
                    drawCircle(
                        color = TextPrimary,
                        radius = 4.5.dp.toPx(),
                        center = tip
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_metric_focus_score),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "$animatedScore",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = TextPrimary
                        )
                        Text(
                            text = "/100",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(bottom = 5.dp, start = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    StatusPill(
                        text = tierLabel,
                        accentColor = tierColor,
                        containerColor = tierContainer
                    )
                }
            }

            // Compact score breakdown strip
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(stringResource(R.string.analytics_breakdown_base, breakdown.baseScore), TextPrimary, ObsidianSurfaceHighest)
                StatusPill(stringResource(R.string.analytics_breakdown_focus, breakdown.focusBonus), EmeraldFocus, EmeraldContainer)
                StatusPill(stringResource(R.string.analytics_breakdown_streak, breakdown.streakBonus), AmberPause, AmberContainer)
                StatusPill(stringResource(R.string.analytics_breakdown_penalty, breakdown.distractionPenalty), CoralHard, CoralContainer)
            }

            Spacer(Modifier.height(10.dp))

            // Collapsible transparent formula toggle
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { showFormula = !showFormula }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(15.dp))
                Text(
                    text = stringResource(R.string.analytics_score_formula_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Icon(
                    imageVector = if (showFormula) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = showFormula) {
                Text(
                    text = stringResource(R.string.analytics_score_formula_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun BentoKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    ExpressiveCard(
        modifier = modifier,
        containerColor = ObsidianSurfaceElevated.copy(alpha = 0.88f),
        borderColor = accent.copy(alpha = 0.18f)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AttentionBalanceCard(
    focusMinutes: Int,
    usefulMinutes: Int,
    distractingMinutes: Int
) {
    val total = (focusMinutes + usefulMinutes + distractingMinutes).coerceAtLeast(1)
    val focusPct = (focusMinutes * 100f / total).toInt()
    val usefulPct = (usefulMinutes * 100f / total).toInt()
    val distPct = (distractingMinutes * 100f / total).toInt()

    val animFocus by animateFloatAsState(
        targetValue = focusMinutes / total.toFloat(),
        animationSpec = SogliaMotion.spatialSpring(),
        label = "bal_focus"
    )
    val animUseful by animateFloatAsState(
        targetValue = usefulMinutes / total.toFloat(),
        animationSpec = SogliaMotion.spatialSpring(),
        label = "bal_useful"
    )
    val animDist by animateFloatAsState(
        targetValue = distractingMinutes / total.toFloat(),
        animationSpec = SogliaMotion.spatialSpring(),
        label = "bal_dist"
    )

    ExpressiveCard(containerColor = ObsidianSurfaceElevated.copy(alpha = 0.88f)) {
        Text(
            text = stringResource(R.string.analytics_balance_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(50))
                .background(ObsidianSurfaceHighest),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (animFocus > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(animFocus)
                        .height(14.dp)
                        .background(EmeraldFocus)
                )
            }
            if (animUseful > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(animUseful)
                        .height(14.dp)
                        .background(IndigoDeep)
                )
            }
            if (animDist > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(animDist)
                        .height(14.dp)
                        .background(CoralHard)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LegendItem(stringResource(R.string.analytics_balance_focus), "$focusPct%", EmeraldFocus)
            LegendItem(stringResource(R.string.analytics_balance_useful), "$usefulPct%", IndigoDeep)
            LegendItem(stringResource(R.string.analytics_balance_distracting), "$distPct%", CoralHard)
        }
    }
}

@Composable
private fun LegendItem(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label $value",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun InteractiveWeeklyChartCard(points: List<DailyUsagePoint>) {
    val haptics = LocalHapticFeedback.current
    var mode by remember { mutableStateOf(ChartMode.BARS) }
    var selectedIdx by remember(points.size) { mutableIntStateOf((points.size - 1).coerceAtLeast(0)) }
    val selected = points.getOrNull(selectedIdx)
    val todayLabel = stringResource(R.string.analytics_chart_today)

    ExpressiveCard(containerColor = ObsidianSurfaceElevated.copy(alpha = 0.88f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.analytics_weekly_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ObsidianSurfaceHighest)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ModePill(
                    text = stringResource(R.string.analytics_chart_mode_bars),
                    selected = mode == ChartMode.BARS,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        mode = ChartMode.BARS
                    }
                )
                ModePill(
                    text = stringResource(R.string.analytics_chart_mode_score),
                    selected = mode == ChartMode.SCORE,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        mode = ChartMode.SCORE
                    }
                )
            }
        }

        // Animated selected-day callout
        selected?.let { pt ->
            val dayName = if (selectedIdx == points.lastIndex) todayLabel else pt.dayLabel
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                targetState = selectedIdx to mode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "day_callout"
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianSurfaceHighest.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(
                                R.string.analytics_chart_selected_fmt,
                                formatMinutesHuman(pt.focusedMinutes),
                                formatMinutesHuman(pt.distractingMinutes),
                                pt.focusScore
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        AnimatedContent(
            targetState = mode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "chart_canvas_switch"
        ) { currentMode ->
            when (currentMode) {
                ChartMode.BARS -> WeeklyGradientBarsCanvas(
                    points = points,
                    selectedIndex = selectedIdx,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                )
                ChartMode.SCORE -> WeeklyScoreCurveCanvas(
                    points = points,
                    selectedIndex = selectedIdx,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Interactive day labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == selectedIdx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) EmeraldContainer else Color.Transparent)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIdx = idx
                        }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pt.dayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) EmeraldFocus else TextSecondary
                    )
                }
            }
        }

        if (mode == ChartMode.BARS) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
            ) {
                LegendItem(stringResource(R.string.analytics_balance_focus), "", EmeraldFocus)
                LegendItem(stringResource(R.string.analytics_balance_distracting), "", CoralHard)
            }
        }
    }
}

@Composable
private fun ModePill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) EmeraldFocus else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) ObsidianBackground else TextSecondary
        )
    }
}

@Composable
private fun WeeklyGradientBarsCanvas(
    points: List<DailyUsagePoint>,
    selectedIndex: Int,
    modifier: Modifier = Modifier
) {
    val maxVal = points.maxOfOrNull { maxOf(it.focusedMinutes, it.distractingMinutes) }
        ?.coerceAtLeast(30) ?: 60

    Canvas(modifier = modifier) {
        val count = points.size.coerceAtLeast(1)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.28f).coerceIn(10f, 28f)
        val chartHeight = size.height - 12f
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        // Subtle dashed horizontal grid lines
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = chartHeight * (1f - frac)
            drawLine(
                color = ObsidianOutlineSubtle,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.2f,
                pathEffect = dash
            )
        }
        drawLine(
            color = ObsidianSurfaceHighest,
            start = Offset(0f, chartHeight),
            end = Offset(size.width, chartHeight),
            strokeWidth = 2f
        )

        points.forEachIndexed { idx, pt ->
            val centerX = slotWidth * idx + slotWidth / 2f
            val alpha = if (idx == selectedIndex) 1f else 0.48f

            if (idx == selectedIndex) {
                drawRoundRect(
                    color = EmeraldFocus.copy(alpha = 0.08f),
                    topLeft = Offset(slotWidth * idx + 4f, 0f),
                    size = Size(slotWidth - 8f, chartHeight),
                    cornerRadius = CornerRadius(14f, 14f)
                )
            }

            val focusH = (pt.focusedMinutes / maxVal.toFloat()) * (chartHeight - 10f)
            if (focusH > 2f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(EmeraldFocus.copy(alpha = alpha), CyanWater.copy(alpha = alpha * 0.8f)),
                        startY = chartHeight - focusH,
                        endY = chartHeight
                    ),
                    topLeft = Offset(centerX - barWidth - 3f, chartHeight - focusH),
                    size = Size(barWidth, focusH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }

            val distH = (pt.distractingMinutes / maxVal.toFloat()) * (chartHeight - 10f)
            if (distH > 2f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(CoralHard.copy(alpha = alpha), AmberPause.copy(alpha = alpha * 0.78f)),
                        startY = chartHeight - distH,
                        endY = chartHeight
                    ),
                    topLeft = Offset(centerX + 3f, chartHeight - distH),
                    size = Size(barWidth, distH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

@Composable
private fun WeeklyScoreCurveCanvas(
    points: List<DailyUsagePoint>,
    selectedIndex: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas
        val count = points.size
        val slotWidth = size.width / count
        val chartHeight = size.height - 16f
        val topPad = 14f
        val usableH = (chartHeight - topPad).coerceAtLeast(10f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = chartHeight - usableH * frac
            drawLine(
                color = ObsidianOutlineSubtle,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.2f,
                pathEffect = dash
            )
        }

        val coords = points.mapIndexed { idx, pt ->
            val x = slotWidth * idx + slotWidth / 2f
            val y = chartHeight - (pt.focusScore.coerceIn(0, 100) / 100f) * usableH
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val curr = coords[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, chartHeight)
            lineTo(coords.first().x, chartHeight)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    EmeraldFocus.copy(alpha = 0.28f),
                    IndigoDeep.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                startY = topPad,
                endY = chartHeight
            )
        )

        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(listOf(CyanWater, EmeraldFocus, IndigoDeep)),
            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
        )

        coords.forEachIndexed { idx, pt ->
            val isSel = idx == selectedIndex
            if (isSel) {
                drawCircle(
                    color = EmeraldFocus.copy(alpha = 0.30f),
                    radius = 11.dp.toPx(),
                    center = pt
                )
            }
            drawCircle(
                color = if (isSel) TextPrimary else EmeraldFocus,
                radius = if (isSel) 5.dp.toPx() else 3.5.dp.toPx(),
                center = pt
            )
        }
    }
}

@Composable
private fun TopAppsCard(
    apps: List<AppUsageSummary>,
    totalScreenMinutes: Int
) {
    var distractingOnly by remember { mutableStateOf(false) }
    val filtered = remember(apps, distractingOnly) {
        if (distractingOnly) apps.filter { it.isDistracting } else apps
    }
    val maxMin = filtered.maxOfOrNull { it.usageMinutes }?.coerceAtLeast(1) ?: 1

    ExpressiveCard(containerColor = ObsidianSurfaceElevated.copy(alpha = 0.88f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.analytics_top_apps_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(18.dp))
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !distractingOnly,
                onClick = { distractingOnly = false },
                label = { Text(stringResource(R.string.analytics_filter_all)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = EmeraldContainer,
                    selectedLabelColor = EmeraldFocus
                )
            )
            FilterChip(
                selected = distractingOnly,
                onClick = { distractingOnly = true },
                label = { Text(stringResource(R.string.analytics_filter_distracting)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CoralContainer,
                    selectedLabelColor = CoralHard
                )
            )
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Text(
                text = if (distractingOnly) {
                    stringResource(R.string.analytics_empty_distracting_usage)
                } else {
                    stringResource(R.string.analytics_no_usage_data)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            filtered.forEachIndexed { idx, app ->
                val pctOfTotal = if (totalScreenMinutes > 0) {
                    ((app.usageMinutes * 100f) / totalScreenMinutes).toInt().coerceIn(0, 100)
                } else 0
                val barFraction by animateFloatAsState(
                    targetValue = (app.usageMinutes / maxMin.toFloat()).coerceIn(0.03f, 1f),
                    animationSpec = SogliaMotion.spatialSpring(),
                    label = "top_app_bar_${app.packageName}"
                )
                val barBrush = if (app.isDistracting) {
                    Brush.horizontalGradient(listOf(CoralHard, AmberPause))
                } else {
                    Brush.horizontalGradient(listOf(EmeraldFocus, CyanWater))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 9.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextSecondary,
                            modifier = Modifier.width(20.dp)
                        )
                        AppIconAvatar(
                            packageName = app.packageName,
                            appName = app.appName,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildString {
                                append("$pctOfTotal%")
                                if (app.openCount > 0) {
                                    append(" • ")
                                    append(stringResource(R.string.analytics_opens_fmt, app.openCount))
                                }
                            }
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = formatMinutesHuman(app.usageMinutes),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (app.isDistracting) CoralHard else EmeraldFocus
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 70.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(ObsidianSurfaceHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(barFraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(barBrush)
                        )
                    }
                }
                if (idx < filtered.lastIndex) {
                    HorizontalDivider(color = ObsidianOutlineSubtle.copy(alpha = 0.7f))
                }
            }
        }
    }
}
