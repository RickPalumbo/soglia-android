package com.soglia.app.feature.analytics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.soglia.app.core.designsystem.CoralContainer
import com.soglia.app.core.designsystem.CoralHard
import com.soglia.app.core.designsystem.EmeraldContainer
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ExpressiveCard
import com.soglia.app.core.designsystem.IndigoContainer
import com.soglia.app.core.designsystem.IndigoDeep
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.ObsidianSurfaceHighest
import com.soglia.app.core.designsystem.StatusPill
import com.soglia.app.core.designsystem.TextPrimary
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.core.model.DailyUsagePoint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.analytics_title),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
        }

        if (!state.usageStatsGranted) {
            item {
                ExpressiveCard(containerColor = AmberContainer) {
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
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.action_open_settings))
                    }
                }
            }
        }

        state.snapshot?.let { snap ->
            // Focus Score Breakdown Card
            item {
                val breakdown = snap.focusScore
                ExpressiveCard(containerColor = EmeraldContainer.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.home_metric_focus_score),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            Text(
                                text = "${breakdown.score}/100",
                                style = MaterialTheme.typography.displaySmall,
                                color = EmeraldFocus
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.analytics_reclaimed_today),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "${snap.reclaimedMinutesToday} min",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(stringResource(R.string.analytics_breakdown_base, breakdown.baseScore), TextPrimary, ObsidianSurfaceHighest)
                        StatusPill(stringResource(R.string.analytics_breakdown_focus, breakdown.focusBonus), EmeraldFocus, EmeraldContainer)
                        StatusPill(stringResource(R.string.analytics_breakdown_streak, breakdown.streakBonus), AmberPause, AmberContainer)
                        StatusPill(stringResource(R.string.analytics_breakdown_penalty, breakdown.distractionPenalty), CoralHard, CoralContainer)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.analytics_score_formula_desc),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // 7-day native Compose Canvas bar chart
            item {
                ExpressiveCard {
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
                        StatusPill(
                            text = "${snap.totalScreenTimeMinutes} min oggi",
                            accentColor = IndigoDeep,
                            containerColor = IndigoContainer
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    WeeklyFocusCanvasChart(
                        points = snap.weeklyTrend,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        snap.weeklyTrend.forEach { pt ->
                            Text(
                                text = pt.dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Top apps header
            item {
                Text(
                    text = stringResource(R.string.analytics_top_apps_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )
            }

            if (snap.topApps.isEmpty()) {
                item {
                    ExpressiveCard {
                        Text(
                            text = stringResource(R.string.analytics_no_usage_data),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                val maxMin = snap.topApps.maxOf { it.usageMinutes }.coerceAtLeast(1)
                items(snap.topApps, key = { it.packageName }) { app ->
                    val progress by animateFloatAsState(
                        targetValue = app.usageMinutes / maxMin.toFloat(),
                        label = "app_bar_${app.packageName}"
                    )
                    ExpressiveCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (app.openCount > 0) {
                                    Text(
                                        text = stringResource(R.string.analytics_opens_fmt, app.openCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Text(
                                text = "${app.usageMinutes} min",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (app.isDistracting) CoralHard else EmeraldFocus
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = if (app.isDistracting) CoralHard else EmeraldFocus,
                            trackColor = ObsidianSurfaceHighest
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyFocusCanvasChart(
    points: List<DailyUsagePoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = points.maxOfOrNull { maxOf(it.focusedMinutes, it.distractingMinutes) }
        ?.coerceAtLeast(30) ?: 60

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = points.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.28f).coerceAtLeast(10f)
            val chartHeight = size.height - 16f

            // Subtle baseline
            drawLine(
                color = ObsidianSurfaceHighest,
                start = Offset(0f, chartHeight),
                end = Offset(size.width, chartHeight),
                strokeWidth = 2f
            )

            points.forEachIndexed { index, pt ->
                val centerX = slotWidth * index + slotWidth / 2f

                // Focused minutes bar (emerald)
                val focusH = (pt.focusedMinutes / maxVal.toFloat()) * (chartHeight - 10f)
                if (focusH > 2f) {
                    drawRoundRect(
                        color = EmeraldFocus,
                        topLeft = Offset(centerX - barWidth - 3f, chartHeight - focusH),
                        size = Size(barWidth, focusH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }

                // Distracting minutes bar (coral/amber)
                val distH = (pt.distractingMinutes / maxVal.toFloat()) * (chartHeight - 10f)
                if (distH > 2f) {
                    drawRoundRect(
                        color = CoralHard.copy(alpha = 0.85f),
                        topLeft = Offset(centerX + 3f, chartHeight - distH),
                        size = Size(barWidth, distH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
    }
}
