package com.soglia.app.feature.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.soglia.app.R
import com.soglia.app.core.designsystem.EmeraldContainer
import com.soglia.app.core.designsystem.EmeraldFocus
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.ObsidianSurface
import com.soglia.app.core.designsystem.TextSecondary
import com.soglia.app.feature.analytics.AnalyticsScreen
import com.soglia.app.feature.braindump.BrainDumpScreen
import com.soglia.app.feature.home.HomeScreen
import com.soglia.app.feature.onboarding.OnboardingScreen
import com.soglia.app.feature.permissions.PermissionsScreen
import com.soglia.app.feature.rules.RulesScreen
import com.soglia.app.feature.settings.SettingsScreen
import com.soglia.app.feature.wellness.WellnessScreen
import kotlinx.serialization.Serializable

@Serializable data object OnboardingKey : NavKey
@Serializable data object HomeKey : NavKey
@Serializable data object RulesKey : NavKey
@Serializable data object AnalyticsKey : NavKey
@Serializable data object BrainDumpKey : NavKey
@Serializable data object SettingsKey : NavKey
@Serializable data object PermissionsKey : NavKey
@Serializable data object WellnessKey : NavKey

private data class BottomTab(
    val key: NavKey,
    val labelRes: Int,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(HomeKey, R.string.nav_home, Icons.Rounded.Home),
    BottomTab(RulesKey, R.string.nav_rules, Icons.Rounded.Shield),
    BottomTab(AnalyticsKey, R.string.nav_analytics, Icons.Rounded.BarChart),
    BottomTab(BrainDumpKey, R.string.nav_brain_dump, Icons.Rounded.EditNote),
    BottomTab(SettingsKey, R.string.nav_settings, Icons.Rounded.Tune)
)

@Composable
fun SogliaRootNav(onboardingComplete: Boolean) {
    val startKey: NavKey = if (onboardingComplete) HomeKey else OnboardingKey
    val backStack = rememberNavBackStack(startKey)
    val currentKey = backStack.lastOrNull()
    val showBottomBar = currentKey != OnboardingKey && currentKey != PermissionsKey && currentKey != WellnessKey

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBackground,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = ObsidianSurface) {
                    bottomTabs.forEach { tab ->
                        val selected = currentKey == tab.key
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentKey != tab.key) {
                                    backStack.clear()
                                    backStack.add(tab.key)
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = EmeraldFocus,
                                selectedTextColor = EmeraldFocus,
                                indicatorColor = EmeraldContainer,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeLastOrNull()
                }
            },
            entryProvider = entryProvider {
                entry<OnboardingKey> {
                    OnboardingScreen(
                        onFinished = {
                            backStack.clear()
                            backStack.add(HomeKey)
                        }
                    )
                }
                entry<HomeKey> {
                    HomeScreen(
                        contentPadding = innerPadding,
                        onOpenPermissions = { backStack.add(PermissionsKey) },
                        onOpenBrainDump = {
                            backStack.clear()
                            backStack.add(BrainDumpKey)
                        },
                        onOpenAnalytics = {
                            backStack.clear()
                            backStack.add(AnalyticsKey)
                        },
                        onOpenRules = {
                            backStack.clear()
                            backStack.add(RulesKey)
                        },
                        onOpenWellness = { backStack.add(WellnessKey) }
                    )
                }
                entry<RulesKey> {
                    RulesScreen(contentPadding = innerPadding)
                }
                entry<AnalyticsKey> {
                    AnalyticsScreen(contentPadding = innerPadding)
                }
                entry<BrainDumpKey> {
                    BrainDumpScreen(contentPadding = innerPadding)
                }
                entry<SettingsKey> {
                    SettingsScreen(
                        contentPadding = innerPadding,
                        onOpenPermissions = { backStack.add(PermissionsKey) },
                        onOpenWellness = { backStack.add(WellnessKey) }
                    )
                }
                entry<PermissionsKey> {
                    PermissionsScreen(
                        contentPadding = innerPadding,
                        onBack = { backStack.removeLastOrNull() }
                    )
                }
                entry<WellnessKey> {
                    WellnessScreen(
                        contentPadding = innerPadding,
                        onBack = { backStack.removeLastOrNull() }
                    )
                }
            }
        )
    }
}
