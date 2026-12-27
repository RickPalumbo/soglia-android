package com.soglia.app.domain.usecase

import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.UnlockSource
import com.soglia.app.data.repository.FocusRepository
import javax.inject.Inject

class StartQuickSessionUseCase @Inject constructor(
    private val focusRepository: FocusRepository
) {
    suspend operator fun invoke(
        label: String,
        durationMinutes: Int,
        targetPackages: Set<String>,
        protectionLevel: ProtectionLevel,
        isPomodoro: Boolean = false,
        pomodoroWorkMinutes: Int = 25,
        pomodoroBreakMinutes: Int = 5,
        blockDuringPomodoroBreak: Boolean = true,
        emergencyPassesTotal: Int = 0,
        enableDnd: Boolean = false
    ): Result<ActiveSession> {
        if (targetPackages.isEmpty()) {
            return Result.failure(IllegalArgumentException("No target packages selected"))
        }
        val safeMinutes = durationMinutes.coerceIn(1, 720)
        val safePasses = if (protectionLevel == ProtectionLevel.HARD) emergencyPassesTotal.coerceIn(0, 2) else 0
        return Result.success(
            focusRepository.startSession(
                label = label,
                durationMinutes = safeMinutes,
                targetPackages = targetPackages,
                protectionLevel = protectionLevel,
                isPomodoro = isPomodoro,
                pomodoroWorkMinutes = pomodoroWorkMinutes.coerceIn(5, 90),
                pomodoroBreakMinutes = pomodoroBreakMinutes.coerceIn(1, 30),
                blockDuringPomodoroBreak = blockDuringPomodoroBreak,
                emergencyPassesTotal = safePasses,
                enableDnd = enableDnd
            )
        )
    }
}

class RequestTempUnlockUseCase @Inject constructor(
    private val focusRepository: FocusRepository
) {
    suspend operator fun invoke(packageName: String, source: UnlockSource): Boolean {
        return focusRepository.grantTempUnlock(packageName, source)
    }
}

class ConsumeEmergencyPassUseCase @Inject constructor(
    private val focusRepository: FocusRepository
) {
    suspend operator fun invoke(sessionId: Long, packageName: String): Boolean {
        return focusRepository.consumeEmergencyPass(sessionId, packageName)
    }
}

class SaveRuleUseCase @Inject constructor(
    private val focusRepository: FocusRepository
) {
    suspend operator fun invoke(rule: BlockRule): Result<Long> = focusRepository.saveRule(rule)
}

class DeleteRuleUseCase @Inject constructor(
    private val focusRepository: FocusRepository
) {
    suspend operator fun invoke(rule: BlockRule): Result<Unit> = focusRepository.deleteRule(rule)
}
