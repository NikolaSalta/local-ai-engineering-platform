package com.localai.platform.modelrouting

import com.intellij.openapi.components.Service
import com.localai.platform.context.TaskType
import com.localai.platform.llm.OllamaModelInfo
import com.localai.platform.memory.MemoryBudgetProvider
import com.localai.platform.memory.MemoryBudgetService

enum class RoutePhaseProfile {
    INTERPRETATION,
    SYNTHESIS,
    VALIDATION,
}

@Service(Service.Level.APP)
class ModelRoutingService(
    private val memoryBudgetService: MemoryBudgetProvider = MemoryBudgetService(),
) {

    fun route(
        taskType: TaskType,
        availableModels: List<OllamaModelInfo>,
        phaseProfile: RoutePhaseProfile = RoutePhaseProfile.SYNTHESIS,
        preferredRuntimeModel: String? = null,
    ): ModelRoute {
        val budgetMb = memoryBudgetService.configuredBudgetMb()
        val profile = preferredModelsFor(taskType, phaseProfile)
        val availableNames = availableModels.map { it.name }
        val orderedCandidates = buildList {
            preferredRuntimeModel?.takeIf { it in availableNames }?.let { add(it) }
            addAll(profile)
        }.distinct()

        val selected = orderedCandidates.firstOrNull { candidate ->
            candidate in availableNames && estimateMemoryMb(candidate) <= budgetMb
        } ?: availableNames.firstOrNull { estimateMemoryMb(it) <= budgetMb }
        ?: "unavailable"

        val fallbackUsed = selected !in orderedCandidates.take(1)
        val estimate = estimateMemoryMb(selected)
        val rationale = if (selected == "unavailable") {
            "No compatible local model matched the RAM budget for ${phaseProfile.name.lowercase()}"
        } else if (preferredRuntimeModel != null && selected == preferredRuntimeModel) {
            "Selected product model $selected for ${taskType.name.lowercase()} ${phaseProfile.name.lowercase()} within ${budgetMb}MB budget"
        } else {
            "Selected $selected for ${taskType.name.lowercase()} ${phaseProfile.name.lowercase()} within ${budgetMb}MB budget"
        }

        return ModelRoute(
            selectedModel = selected,
            fallbackUsed = fallbackUsed,
            estimatedMemoryMb = estimate,
            rationale = rationale,
        )
    }

    fun preferredModelsFor(
        taskType: TaskType,
        phaseProfile: RoutePhaseProfile = RoutePhaseProfile.SYNTHESIS,
    ): List<String> = when (phaseProfile) {
        RoutePhaseProfile.INTERPRETATION -> listOf("qwen3:1.7b", "deepseek-r1:1.5b", "glm-edge-4b:latest")
        RoutePhaseProfile.VALIDATION -> when (taskType) {
            TaskType.SECURITY_REVIEW,
            TaskType.ARCHITECTURE_REVIEW,
            TaskType.REPOSITORY_ANALYSIS,
            TaskType.PROJECT_OVERVIEW -> listOf("qwen2.5-coder:7b", "deepseek-coder:6.7b", "mistral:7b")
            TaskType.FEATURE_IMPLEMENTATION -> listOf("qwen2.5-coder:7b", "deepseek-coder:6.7b", "qwen3:1.7b")
            TaskType.QA_PLANNING -> listOf("deepseek-r1:8b", "mistral:7b", "qwen3:1.7b")
            TaskType.UNKNOWN -> listOf("qwen3:1.7b", "deepseek-r1:1.5b")
        }
        RoutePhaseProfile.SYNTHESIS -> when (taskType) {
            TaskType.SECURITY_REVIEW,
            TaskType.ARCHITECTURE_REVIEW,
            TaskType.REPOSITORY_ANALYSIS,
            TaskType.PROJECT_OVERVIEW -> listOf("qwen2.5-coder:7b", "deepseek-coder:6.7b", "qwen-coder-local:latest")
            TaskType.FEATURE_IMPLEMENTATION -> listOf("qwen2.5-coder:14b", "qwen-coder-local:latest", "qwen2.5-coder:7b")
            TaskType.QA_PLANNING -> listOf("deepseek-r1:8b", "qwen2.5:14b", "mistral:7b")
            TaskType.UNKNOWN -> listOf("qwen3:1.7b", "deepseek-r1:1.5b")
        }
    }

    fun estimateMemoryMb(modelName: String): Int = when {
        modelName.contains("20b", ignoreCase = true) -> 14_000
        modelName.contains("14b", ignoreCase = true) -> 10_000
        modelName.contains("1.8b", ignoreCase = true) -> 1_600
        modelName.contains("1.7b", ignoreCase = true) -> 1_500
        modelName.contains("1.5b", ignoreCase = true) -> 1_400
        modelName.contains("0.6b", ignoreCase = true) -> 800
        modelName.contains("8b", ignoreCase = true) -> 6_000
        modelName.contains("6.7b", ignoreCase = true) -> 5_200
        modelName.contains("7b", ignoreCase = true) -> 5_500
        modelName.contains("4b", ignoreCase = true) -> 3_500
        modelName.contains("3b", ignoreCase = true) -> 2_800
        modelName.contains("2b", ignoreCase = true) -> 2_000
        modelName == "unavailable" -> 0
        else -> 4_000
    }
}
