package com.localai.platform.state

import com.localai.platform.context.PromptComplexity
import com.localai.platform.context.TaskType
import com.localai.platform.modelevolution.ModelEvolutionSnapshot

enum class ExecutionStatus {
    IDLE,
    RUNNING,
    STREAMING,
    PAUSED,
    STOPPED,
    COMPLETED,
    FAILED,
}

data class TraceEvent(
    val stage: String,
    val detail: String,
    val nodeId: String? = null,
)

data class MemorySnapshot(
    val budgetMb: Int,
    val activeModelEstimateMb: Int,
    val recommendedAction: String,
)

data class AgentRunSummary(
    val runId: String,
    val status: ExecutionStatus,
    val promptPreview: String,
    val responsePreview: String = "",
    val selectedModel: String = "unresolved",
    val selectedTarget: String = "unresolved",
)

data class AgentOutputSnapshot(
    val currentRunId: String? = null,
    val currentStatus: ExecutionStatus = ExecutionStatus.IDLE,
    val currentResponse: String = "",
    val lastCompletedResponse: String = "",
    val currentError: String? = null,
    val availableModels: List<String> = listOf("Auto"),
    val requestedModel: String = "Auto",
    val refreshInProgress: Boolean = false,
    val discoveredModelsCount: Int = 0,
    val lastModelsRefreshAt: String? = null,
    val history: List<AgentRunSummary> = emptyList(),
)

data class ExecutionSnapshot(
    val status: ExecutionStatus = ExecutionStatus.IDLE,
    val taskType: TaskType = TaskType.UNKNOWN,
    val stage: String = "idle",
    val promptComplexity: PromptComplexity = PromptComplexity.SIMPLE,
    val partitionCount: Int = 0,
    val currentNodeId: String = "not-started",
    val reconciliationStatus: String = "not-started",
    val selectedTarget: String = "unresolved",
    val selectedModel: String = "unresolved",
    val workspacePath: String = "not-created",
    val evidenceStatus: String = "not-started",
    val routeReason: String = "",
    val memorySnapshot: MemorySnapshot = MemorySnapshot(4096, 0, "No active model"),
    val trace: List<TraceEvent> = emptyList(),
    val agentOutput: AgentOutputSnapshot = AgentOutputSnapshot(),
    val modelEvolution: ModelEvolutionSnapshot = ModelEvolutionSnapshot(),
)
