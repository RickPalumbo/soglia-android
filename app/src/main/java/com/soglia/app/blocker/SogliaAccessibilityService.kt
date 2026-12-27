package com.soglia.app.blocker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.soglia.app.core.model.BlockDecision
import com.soglia.app.core.model.BlockReasonKind
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.util.NotificationHelper
import com.soglia.app.core.util.SystemWhitelistProvider
import com.soglia.app.data.repository.FocusRepository
import com.soglia.app.domain.engine.BlockingStateMachine
import com.soglia.app.domain.engine.ModularContentFilter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Low-battery, event-driven foreground & PiP/split-screen interceptor.
 * Listens to TYPE_WINDOW_STATE_CHANGED and TYPE_WINDOWS_CHANGED by default.
 * Dynamically opts in to TYPE_WINDOW_CONTENT_CHANGED only when modular content
 * filters (Shorts/Reels/Domains) or Hard Mode Settings Guard are active.
 */
@AndroidEntryPoint
class SogliaAccessibilityService : AccessibilityService() {

    @Inject lateinit var blockingStateMachine: BlockingStateMachine
    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var systemWhitelistProvider: SystemWhitelistProvider
    @Inject lateinit var fallbackOverlayController: FallbackOverlayController
    @Inject lateinit var notificationHelper: NotificationHelper

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var lastContentCheckMs: Long = 0L

    @Volatile
    private var cachedBlockShorts = false

    @Volatile
    private var cachedBlockReels = false

    @Volatile
    private var cachedBlockDomains = false

    @Volatile
    private var cachedBlockedDomains: Set<String> = emptySet()

    @Volatile
    private var cachedSettingsGuard = true

    @Volatile
    private var cachedHardModeActive = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        notificationHelper.cancelAccessibilityDisabledAlert()

        // Observe settings & active sessions to dynamically tune eventTypes for minimal battery draw
        serviceScope.launch {
            combine(
                focusRepository.settingsFlow,
                focusRepository.activeSessionsFlow
            ) { settings, sessions ->
                val hardActive = sessions.any { it.protectionLevel == ProtectionLevel.HARD }
                Triple(settings, hardActive, sessions.isNotEmpty())
            }.collect { (settings, hardSessionActive, _) ->
                cachedBlockShorts = settings.blockYoutubeShorts
                cachedBlockReels = settings.blockInstagramReels
                cachedBlockDomains = settings.blockBrowserDomains
                cachedBlockedDomains = settings.blockedDomains
                cachedSettingsGuard = settings.hardModeSettingsGuard
                cachedHardModeActive = hardSessionActive || focusRepository.hasActiveHardMode()
                applyDynamicEventTypes()
            }
        }
    }

    private fun applyDynamicEventTypes() {
        val info = serviceInfo ?: return
        val needsContentEvents = cachedBlockShorts ||
            cachedBlockReels ||
            cachedBlockDomains ||
            (cachedSettingsGuard && cachedHardModeActive)

        val desiredTypes = if (needsContentEvents) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        } else {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED
        }

        if (info.eventTypes != desiredTypes) {
            info.eventTypes = desiredTypes
            info.flags = AccessibilityServiceInfo.DEFAULT or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            info.notificationTimeout = 150L
            runCatching { serviceInfo = info }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val eventType = event.eventType

        // 1. Check all visible windows (including PiP and split-screen) on window transitions
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            val eventPkg = event.packageName?.toString().orEmpty()
            val candidatePackages = collectVisiblePackages(eventPkg)

            serviceScope.launch {
                for (pkg in candidatePackages) {
                    if (systemWhitelistProvider.isSystemProtected(pkg)) continue

                    val decision = blockingStateMachine.evaluatePackage(
                        packageName = pkg,
                        recordOpenIfAllowedOrAttempt = (pkg == eventPkg)
                    )
                    if (decision is BlockDecision.Blocked) {
                        enforceBlock(decision, collapsePip = pkg != eventPkg)
                        return@launch
                    }
                }
            }
        }

        // 2. Defensive, throttled modular inspection (never allowed to crash core blocker)
        val shouldInspectContent = cachedBlockShorts ||
            cachedBlockReels ||
            cachedBlockDomains ||
            (cachedSettingsGuard && cachedHardModeActive)

        if (!shouldInspectContent) return

        val now = System.currentTimeMillis()
        if (now - lastContentCheckMs < CONTENT_THROTTLE_MS) return
        lastContentCheckMs = now

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        runCatching { inspectContentDefensively(pkg) }
    }

    private fun collectVisiblePackages(eventPkg: String): List<String> {
        val result = linkedSetOf<String>()
        if (eventPkg.isNotBlank()) result.add(eventPkg)
        runCatching {
            val openWindows = windows ?: return@runCatching
            for (window in openWindows) {
                if (window.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val root = window.root ?: continue
                val pkg = root.packageName?.toString()
                if (!pkg.isNullOrBlank()) result.add(pkg)
            }
        }
        return result.toList()
    }

    private fun inspectContentDefensively(pkg: String) {
        val root = rootInActiveWindow ?: return

        // Hard Mode Settings Guard (blocks App Info / Accessibility / Date & Time, never calls/emergency)
        if (cachedSettingsGuard && cachedHardModeActive && pkg in ModularContentFilter.SETTINGS_PACKAGES) {
            val texts = collectVisibleTexts(root, maxNodes = 60, maxDepth = 8)
            if (ModularContentFilter.isProtectedSettingsScreen(texts, ownAppName = "soglia")) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                val guardDecision = BlockDecision.Blocked(
                    packageName = pkg,
                    protectionLevel = ProtectionLevel.HARD,
                    sourceId = -1L,
                    sourceLabel = "Hard Mode",
                    isSession = false,
                    blockUntilEpochMs = System.currentTimeMillis() + 60_000L,
                    remainingMs = 60_000L,
                    reasonKind = BlockReasonKind.SETTINGS_GUARD
                )
                enforceBlock(guardDecision, collapsePip = false)
                return
            }
        }

        // YouTube Shorts modular filter
        if (cachedBlockShorts && pkg == ModularContentFilter.YOUTUBE_PACKAGE) {
            if (matchesNodePredicate(root, maxNodes = 100, maxDepth = 10) { node ->
                    ModularContentFilter.isYoutubeShortsIndicator(
                        viewId = node.viewIdResourceName,
                        contentDesc = node.contentDescription?.toString()
                    )
                }
            ) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                dispatchFilterOverlay(pkg, "YouTube Shorts")
                return
            }
        }

        // Instagram Reels modular filter
        if (cachedBlockReels && pkg == ModularContentFilter.INSTAGRAM_PACKAGE) {
            if (matchesNodePredicate(root, maxNodes = 100, maxDepth = 10) { node ->
                    ModularContentFilter.isInstagramReelsIndicator(
                        viewId = node.viewIdResourceName,
                        contentDesc = node.contentDescription?.toString()
                    )
                }
            ) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                dispatchFilterOverlay(pkg, "Instagram Reels")
                return
            }
        }

        // Browser domain blocking
        if (cachedBlockDomains && pkg in ModularContentFilter.SUPPORTED_BROWSERS && cachedBlockedDomains.isNotEmpty()) {
            val urlBarIds = ModularContentFilter.BROWSER_URL_BAR_IDS[pkg].orEmpty()
            for (barId in urlBarIds) {
                val matches = runCatching { root.findAccessibilityNodeInfosByViewId(barId) }.getOrNull()
                val rawUrl = matches?.firstOrNull()?.text?.toString()
                if (!rawUrl.isNullOrBlank()) {
                    val hit = ModularContentFilter.findBlockedDomain(rawUrl, cachedBlockedDomains)
                    if (hit != null) {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        dispatchFilterOverlay(pkg, hit)
                        return
                    }
                }
            }
        }
    }

    private fun collectVisibleTexts(
        root: AccessibilityNodeInfo,
        maxNodes: Int,
        maxDepth: Int
    ): List<String> {
        val out = mutableListOf<String>()
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty() && visited < maxNodes) {
            val (node, depth) = stack.removeLast()
            visited++
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let { out += it }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out += it }
            if (depth >= maxDepth) continue
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                stack.addLast(child to (depth + 1))
            }
        }
        return out
    }

    private fun matchesNodePredicate(
        root: AccessibilityNodeInfo,
        maxNodes: Int,
        maxDepth: Int,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty() && visited < maxNodes) {
            val (node, depth) = stack.removeLast()
            visited++
            if (predicate(node)) return true
            if (depth >= maxDepth) continue
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                stack.addLast(child to (depth + 1))
            }
        }
        return false
    }

    private fun dispatchFilterOverlay(pkg: String, filterLabel: String) {
        val decision = BlockDecision.Blocked(
            packageName = pkg,
            protectionLevel = ProtectionLevel.LIGHT,
            sourceId = -2L,
            sourceLabel = filterLabel,
            isSession = false,
            blockUntilEpochMs = System.currentTimeMillis() + 60_000L,
            remainingMs = 60_000L,
            reasonKind = BlockReasonKind.CONTENT_FILTER,
            filterLabel = filterLabel
        )
        enforceBlock(decision, collapsePip = false)
    }

    private fun enforceBlock(decision: BlockDecision.Blocked, collapsePip: Boolean) {
        if (!blockingStateMachine.shouldDispatchOverlayNow(decision.packageName)) return

        // Brief cover prevents visual flash & masks floating PiP player
        fallbackOverlayController.showBriefMask(durationMs = 850L)
        if (collapsePip) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }

        val intent = Intent(this, BlockOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(BlockOverlayActivity.EXTRA_PACKAGE_NAME, decision.packageName)
            putExtra(BlockOverlayActivity.EXTRA_PROTECTION_LEVEL, decision.protectionLevel.name)
            putExtra(BlockOverlayActivity.EXTRA_SOURCE_ID, decision.sourceId)
            putExtra(BlockOverlayActivity.EXTRA_SOURCE_LABEL, decision.sourceLabel)
            putExtra(BlockOverlayActivity.EXTRA_IS_SESSION, decision.isSession)
            putExtra(BlockOverlayActivity.EXTRA_BLOCK_UNTIL_MS, decision.blockUntilEpochMs)
            putExtra(BlockOverlayActivity.EXTRA_PASSES_TOTAL, decision.emergencyPassesTotal)
            putExtra(BlockOverlayActivity.EXTRA_PASSES_USED, decision.emergencyPassesUsed)
            putExtra(BlockOverlayActivity.EXTRA_REASON_KIND, decision.reasonKind.name)
            putExtra(BlockOverlayActivity.EXTRA_FILTER_LABEL, decision.filterLabel)
        }
        runCatching { startActivity(intent) }
    }

    override fun onInterrupt() {
        notifyIfSessionActive()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isRunning = false
        notifyIfSessionActive()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isRunning = false
        serviceScope.cancel()
        fallbackOverlayController.hide()
        super.onDestroy()
    }

    private fun notifyIfSessionActive() {
        serviceScope.launch {
            runCatching {
                if (focusRepository.getActiveSessionsSnapshot().isNotEmpty()) {
                    notificationHelper.showAccessibilityDisabledAlert()
                }
            }
        }
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        private const val CONTENT_THROTTLE_MS = 350L
    }
}
