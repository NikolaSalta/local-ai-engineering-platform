package com.localai.platform.ui.projection

import com.intellij.openapi.components.Service
import com.localai.platform.context.TaskType
import com.localai.platform.modelevolution.ModelEvolutionOption
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.state.TraceEvent

enum class NarrativeBlockTone {
    NEUTRAL,
    ACTIVE,
    SUCCESS,
    WARNING,
    ERROR,
}

data class PlanningProjection(
    val planningDepth: String,
    val recommendedPlan: String,
    val optionsDescription: String,
)

data class RequestContextProjection(
    val promptPreview: String,
    val selectedTarget: String,
    val requestedModel: String,
    val activeModel: String,
    val evidenceStatus: String,
    val routeSummary: String,
)

data class ProcessingStepItem(
    val id: String,
    val title: String,
    val summary: String,
    val details: String,
    val tone: NarrativeBlockTone = NarrativeBlockTone.NEUTRAL,
    val expandedByDefault: Boolean = true,
)

data class ProcessingViewportProjection(
    val headline: String,
    val liveStatus: String,
    val whatProcessing: String,
    val whereProcessing: String,
    val howProcessing: String,
    val items: List<ProcessingStepItem>,
)

data class AnswerViewportProjection(
    val title: String,
    val statusSummary: String,
    val body: String,
    val placeholder: String,
)

data class FinalVerdictProjection(
    val title: String,
    val verdict: String,
)

data class SecondarySurfaceProjection(
    val diagnostics: String,
    val ram: String,
    val artifacts: String,
)

data class NarrativeFeedProjection(
    val planning: PlanningProjection,
    val requestContext: RequestContextProjection,
    val processing: ProcessingViewportProjection,
    val answer: AnswerViewportProjection,
    val finalVerdict: FinalVerdictProjection,
    val secondarySurfaces: SecondarySurfaceProjection,
)

@Service(Service.Level.APP)
class NarrativeProjectionService {

    fun project(
        snapshot: ExecutionSnapshot,
        selectedPlanningDepth: String,
    ): NarrativeFeedProjection {
        val recommendedPlan = recommendedPlan(snapshot.taskType, snapshot.promptComplexity.name, selectedPlanningDepth)
        val optionsDescription = buildString {
            appendLine("Fast: quick interpretation and focused execution")
            appendLine("Balanced: planning plus execution with visible reasoning")
            appendLine("Deep: architecture-heavy path with wider evidence gathering")
            appendLine("Super-Deep: architecture/module/class/dependency planning before action")
        }

        val requestContext = RequestContextProjection(
            promptPreview = currentPromptPreview(snapshot),
            selectedTarget = snapshot.selectedTarget,
            requestedModel = snapshot.agentOutput.requestedModel,
            activeModel = snapshot.selectedModel,
            evidenceStatus = snapshot.evidenceStatus,
            routeSummary = snapshot.routeReason.ifBlank { "not-routed" },
        )

        val processing = ProcessingViewportProjection(
            headline = buildProcessingHeadline(snapshot),
            liveStatus = buildProcessingStatus(snapshot),
            whatProcessing = buildWhatProcessing(snapshot),
            whereProcessing = buildWhereProcessing(snapshot),
            howProcessing = buildHowProcessing(snapshot, selectedPlanningDepth, recommendedPlan),
            items = buildProcessingItems(snapshot, selectedPlanningDepth, recommendedPlan, optionsDescription),
        )

        val answer = AnswerViewportProjection(
            title = "Progressive Answer",
            statusSummary = buildAnswerStatus(snapshot),
            body = visibleAnswer(snapshot),
            placeholder = answerPlaceholder(snapshot),
        )

        return NarrativeFeedProjection(
            planning = PlanningProjection(
                planningDepth = selectedPlanningDepth,
                recommendedPlan = recommendedPlan,
                optionsDescription = optionsDescription,
            ),
            requestContext = requestContext,
            processing = processing,
            answer = answer,
            finalVerdict = FinalVerdictProjection(
                title = "Final Verdict",
                verdict = buildFinalVerdict(snapshot),
            ),
            secondarySurfaces = SecondarySurfaceProjection(
                diagnostics = diagnosticsText(snapshot),
                ram = ramText(snapshot),
                artifacts = artifactsText(snapshot),
            ),
        )
    }

    private fun buildProcessingItems(
        snapshot: ExecutionSnapshot,
        selectedPlanningDepth: String,
        recommendedPlan: String,
        optionsDescription: String,
    ): List<ProcessingStepItem> {
        return buildList {
            add(
                ProcessingStepItem(
                    id = "request-understanding",
                    title = "Request Understanding",
                    summary = "Task=${snapshot.taskType}, complexity=${snapshot.promptComplexity}, target=${snapshot.selectedTarget}",
                    details = buildString {
                        appendLine("Prompt preview: ${currentPromptPreview(snapshot)}")
                        appendLine("Primary task type: ${snapshot.taskType}")
                        appendLine("Prompt complexity: ${snapshot.promptComplexity}")
                        appendLine("Current stage: ${snapshot.stage}")
                    },
                    tone = toneForStatus(snapshot.agentOutput.currentStatus),
                ),
            )
            add(
                ProcessingStepItem(
                    id = "plan-selection",
                    title = "Planning and Routing",
                    summary = "Selected depth=$selectedPlanningDepth, recommended path=$recommendedPlan",
                    details = buildString {
                        appendLine("Selected planning depth: $selectedPlanningDepth")
                        appendLine("Recommended runtime path: $recommendedPlan")
                        appendLine("Route summary: ${snapshot.routeReason.ifBlank { "not-routed" }}")
                        appendLine()
                        append(optionsDescription)
                    },
                    tone = NarrativeBlockTone.ACTIVE,
                ),
            )
            add(
                ProcessingStepItem(
                    id = "architecture-view",
                    title = "Architecture and Execution Shape",
                    summary = architectureSummary(snapshot),
                    details = buildString {
                        appendLine("Current node: ${snapshot.currentNodeId}")
                        appendLine("Partitions: ${snapshot.partitionCount}")
                        appendLine("Reconciliation: ${snapshot.reconciliationStatus}")
                        appendLine("Workspace: ${snapshot.workspacePath}")
                        appendLine("Evidence: ${snapshot.evidenceStatus}")
                    },
                    tone = if (isCodeOrArchitectureTask(snapshot.taskType)) NarrativeBlockTone.ACTIVE else NarrativeBlockTone.NEUTRAL,
                ),
            )
            add(
                ProcessingStepItem(
                    id = "execution-trace",
                    title = "Live Processing Trace",
                    summary = "Stage=${snapshot.stage}, node=${snapshot.currentNodeId}, status=${snapshot.agentOutput.currentStatus}",
                    details = if (snapshot.trace.isEmpty()) {
                        "No execution trace yet."
                    } else {
                        snapshot.trace.joinToString(separator = "\n") { formatTraceEvent(it) }
                    },
                    tone = toneForStatus(snapshot.agentOutput.currentStatus),
                ),
            )
            add(
                ProcessingStepItem(
                    id = "validation-gate",
                    title = "Validation and Evidence Gate",
                    summary = "Evidence=${snapshot.evidenceStatus}, replacement=${snapshot.modelEvolution.replacementStatus}",
                    details = buildString {
                        appendLine("Evidence status: ${snapshot.evidenceStatus}")
                        appendLine("Dataset readiness: ${snapshot.modelEvolution.datasetReadiness}")
                        appendLine("Replacement status: ${snapshot.modelEvolution.replacementStatus}")
                        appendLine("Rollback status: ${snapshot.modelEvolution.rollbackStatus}")
                        appendLine("Export status: ${snapshot.modelEvolution.exportStatus}")
                    },
                    tone = if (snapshot.evidenceStatus == "sufficient") NarrativeBlockTone.SUCCESS else NarrativeBlockTone.WARNING,
                ),
            )
        }
    }

    private fun buildProcessingHeadline(snapshot: ExecutionSnapshot): String = when (snapshot.agentOutput.currentStatus) {
        ExecutionStatus.RUNNING -> "The system is currently interpreting, planning, or executing your request."
        ExecutionStatus.STREAMING -> "The system already finished processing and is now streaming the final answer."
        ExecutionStatus.PAUSED -> "The processing pipeline is paused."
        ExecutionStatus.FAILED -> "The processing pipeline failed before a trustworthy final answer."
        ExecutionStatus.STOPPED -> "The processing pipeline was stopped."
        ExecutionStatus.COMPLETED -> "The processing pipeline is complete and the final answer is ready."
        else -> "Submit a request to start the live processing viewport."
    }

    private fun buildProcessingStatus(snapshot: ExecutionSnapshot): String = buildString {
        appendLine("Status: ${snapshot.agentOutput.currentStatus}")
        appendLine("Stage: ${snapshot.stage}")
        appendLine("Current node: ${snapshot.currentNodeId}")
        appendLine("Progress summary: ${runningProgressMessage(snapshot)}")
    }

    private fun buildWhatProcessing(snapshot: ExecutionSnapshot): String = buildString {
        appendLine("Prompt preview:")
        appendLine(currentPromptPreview(snapshot))
        appendLine()
        appendLine("Task type: ${snapshot.taskType}")
        appendLine("Prompt complexity: ${snapshot.promptComplexity}")
    }

    private fun buildWhereProcessing(snapshot: ExecutionSnapshot): String = buildString {
        appendLine("Selected target: ${snapshot.selectedTarget}")
        appendLine("Workspace: ${snapshot.workspacePath}")
        appendLine("Current execution node: ${snapshot.currentNodeId}")
        appendLine("Partitions discovered: ${snapshot.partitionCount}")
    }

    private fun buildHowProcessing(
        snapshot: ExecutionSnapshot,
        selectedPlanningDepth: String,
        recommendedPlan: String,
    ): String = buildString {
        appendLine("Planning depth: $selectedPlanningDepth")
        appendLine("Recommended plan: $recommendedPlan")
        appendLine("Requested model: ${snapshot.agentOutput.requestedModel}")
        appendLine("Active model: ${snapshot.selectedModel}")
        appendLine("Route reason: ${snapshot.routeReason.ifBlank { "not-routed" }}")
        appendLine("Evidence: ${snapshot.evidenceStatus}")
    }

    private fun visibleAnswer(snapshot: ExecutionSnapshot): String {
        val streamed = snapshot.agentOutput.currentResponse.trim()
        if (streamed.isNotBlank()) {
            return snapshot.agentOutput.currentResponse
        }
        if (snapshot.agentOutput.currentStatus == ExecutionStatus.COMPLETED) {
            val last = snapshot.agentOutput.lastCompletedResponse.trim()
            if (last.isNotBlank()) {
                return snapshot.agentOutput.lastCompletedResponse
            }
            val historyPreview = snapshot.agentOutput.history.firstOrNull()?.responsePreview?.trim()
            if (!historyPreview.isNullOrBlank()) {
                return historyPreview
            }
        }
        if (snapshot.agentOutput.currentStatus == ExecutionStatus.RUNNING ||
            snapshot.agentOutput.currentStatus == ExecutionStatus.PAUSED
        ) {
            return buildLiveProgressAnswerBody(snapshot)
        }
        return ""
    }

    /**
     * Fills the answer viewport during long non-streaming phases so the UI updates visibly
     * (stage + recent trace), not only after Ollama streaming starts.
     */
    private fun buildLiveProgressAnswerBody(snapshot: ExecutionSnapshot): String = buildString {
        appendLine(runningProgressMessage(snapshot))
        appendLine("Stage: ${snapshot.stage} · Node: ${snapshot.currentNodeId}")
        if (snapshot.trace.isNotEmpty()) {
            appendLine()
            appendLine("Recent trace:")
            snapshot.trace.takeLast(10).forEach { e ->
                appendLine("• ${e.stage}: ${e.detail}")
            }
        }
    }.trim()

    private fun buildAnswerStatus(snapshot: ExecutionSnapshot): String {
        return when (snapshot.agentOutput.currentStatus) {
            ExecutionStatus.STREAMING -> "The answer viewport is receiving streamed output."
            ExecutionStatus.COMPLETED -> "The answer viewport contains the completed final answer."
            ExecutionStatus.RUNNING -> "The answer viewport will fill after processing reaches synthesis."
            ExecutionStatus.PAUSED -> "Answer streaming is paused."
            ExecutionStatus.FAILED -> snapshot.agentOutput.currentError ?: "Execution failed before answer delivery."
            ExecutionStatus.STOPPED -> "Execution stopped before final answer."
            else -> "The answer viewport is waiting for execution."
        }
    }

    private fun answerPlaceholder(snapshot: ExecutionSnapshot): String {
        return when (snapshot.agentOutput.currentStatus) {
            ExecutionStatus.RUNNING -> "The system is still processing your request. Watch the live processing viewport above."
            ExecutionStatus.STREAMING -> "The answer is streaming now."
            ExecutionStatus.PAUSED -> "Execution paused before answer delivery."
            ExecutionStatus.FAILED -> snapshot.agentOutput.currentError ?: "Execution failed."
            ExecutionStatus.STOPPED -> "Execution stopped."
            ExecutionStatus.COMPLETED -> "Execution completed, but the model returned an empty response."
            else -> "No final answer yet."
        }
    }

    private fun buildFinalVerdict(snapshot: ExecutionSnapshot): String = buildString {
        appendLine("Status: ${snapshot.agentOutput.currentStatus}")
        appendLine("Evidence: ${snapshot.evidenceStatus}")
        appendLine("Model: ${snapshot.selectedModel}")
        appendLine("Target: ${snapshot.selectedTarget}")
        appendLine(
            when (snapshot.agentOutput.currentStatus) {
                ExecutionStatus.COMPLETED -> "The run completed and the final result is ready."
                ExecutionStatus.STREAMING -> "The run is streaming the final answer after processing."
                ExecutionStatus.RUNNING -> "The run is still processing and the verdict is provisional."
                ExecutionStatus.PAUSED -> "The run is paused and can be resumed."
                ExecutionStatus.FAILED -> "The run failed and should not be treated as a final verdict."
                ExecutionStatus.STOPPED -> "The run was interrupted before final verdict."
                else -> "The run has not started yet."
            },
        )
    }

    private fun currentPromptPreview(snapshot: ExecutionSnapshot): String {
        return snapshot.agentOutput.history.firstOrNull()?.promptPreview ?: "No request submitted yet."
    }

    private fun recommendedPlan(taskType: TaskType, complexity: String, selectedPlanningDepth: String): String {
        if (selectedPlanningDepth == "Super-Deep") {
            return "Super-Deep planning-first narrative"
        }
        return when (taskType) {
            TaskType.FEATURE_IMPLEMENTATION -> "Deep architecture-first implementation plan"
            TaskType.ARCHITECTURE_REVIEW,
            TaskType.REPOSITORY_ANALYSIS,
            TaskType.PROJECT_OVERVIEW -> "Balanced narrative analysis with architecture view"
            TaskType.SECURITY_REVIEW,
            TaskType.QA_PLANNING -> "Deep review and validation path"
            TaskType.UNKNOWN -> "Balanced planning-first runtime for $complexity prompts"
        }
    }

    private fun architectureSummary(snapshot: ExecutionSnapshot): String {
        return if (isCodeOrArchitectureTask(snapshot.taskType)) {
            "Architecture-first path is active for ${snapshot.taskType}"
        } else {
            "Architecture block stays available as contextual support"
        }
    }

    private fun diagnosticsText(snapshot: ExecutionSnapshot): String {
        return buildString {
            appendLine("Task type: ${snapshot.taskType}")
            appendLine("Stage: ${snapshot.stage}")
            appendLine("Prompt complexity: ${snapshot.promptComplexity}")
            appendLine("Partitions: ${snapshot.partitionCount}")
            appendLine("Current node: ${snapshot.currentNodeId}")
            appendLine("Reconciliation: ${snapshot.reconciliationStatus}")
            appendLine("Selected target: ${snapshot.selectedTarget}")
            appendLine("Selected model: ${snapshot.selectedModel}")
            appendLine("Requested model: ${snapshot.agentOutput.requestedModel}")
            appendLine("Route: ${snapshot.routeReason.ifBlank { "not-routed" }}")
            snapshot.agentOutput.currentError?.let { appendLine("Error: $it") }
        }
    }

    private fun ramText(snapshot: ExecutionSnapshot): String {
        return buildString {
            appendLine("Budget: ${snapshot.memorySnapshot.budgetMb} MB")
            appendLine("Active model estimate: ${snapshot.memorySnapshot.activeModelEstimateMb} MB")
            appendLine("Recommendation: ${snapshot.memorySnapshot.recommendedAction}")
        }
    }

    private fun artifactsText(snapshot: ExecutionSnapshot): String {
        return buildString {
            appendLine("Workspace: ${snapshot.workspacePath}")
            appendLine("Registry root: ${snapshot.modelEvolution.registryRoot}")
            appendLine("Dataset export: ${snapshot.modelEvolution.datasetExportRoot}")
            appendLine("Export status: ${snapshot.modelEvolution.exportStatus}")
        }
    }

    private fun toneForStatus(status: ExecutionStatus): NarrativeBlockTone = when (status) {
        ExecutionStatus.COMPLETED -> NarrativeBlockTone.SUCCESS
        ExecutionStatus.FAILED -> NarrativeBlockTone.ERROR
        ExecutionStatus.PAUSED,
        ExecutionStatus.STOPPED -> NarrativeBlockTone.WARNING
        ExecutionStatus.RUNNING,
        ExecutionStatus.STREAMING -> NarrativeBlockTone.ACTIVE
        else -> NarrativeBlockTone.NEUTRAL
    }

    private fun isCodeOrArchitectureTask(taskType: TaskType): Boolean {
        return taskType == TaskType.FEATURE_IMPLEMENTATION ||
            taskType == TaskType.ARCHITECTURE_REVIEW ||
            taskType == TaskType.REPOSITORY_ANALYSIS ||
            taskType == TaskType.PROJECT_OVERVIEW
    }
}

private fun runningProgressMessage(snapshot: ExecutionSnapshot): String = when (snapshot.stage) {
    "prompt-recognition" -> "Recognizing prompt structure and intent..."
    "target-resolution" -> "Resolving target and repository scope..."
    "execution-planning" -> "Building execution graph..."
    "workspace-preparation" -> "Preparing analytical workspace..."
    "partition-graph-ready" -> "Execution graph is ready. Starting partition analysis..."
    "partition-level-execution",
    "partition-level-complete" -> "Running local partition analysis and collecting evidence..."
    "reconciliation",
    "reconciliation-complete" -> "Reconciling branch results before model generation..."
    "ready-for-generation" -> "Local analysis complete. Preparing model generation..."
    "final-synthesis-started" -> "Final synthesis prompt is prepared."
    "response-stream" -> "Streaming the final answer."
    else -> "Agent run is in progress..."
}

private fun formatTraceEvent(event: TraceEvent): String {
    return if (event.nodeId.isNullOrBlank()) {
        "[${event.stage}] ${event.detail}"
    } else {
        "[${event.stage} | ${event.nodeId}] ${event.detail}"
    }
}

fun formatEvolutionOptionLabel(option: ModelEvolutionOption): String = when (option) {
    ModelEvolutionOption.PROMPT_CONTEXT_OPTIMIZATION -> "Option A"
    ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY -> "Option B"
    ModelEvolutionOption.LIGHTWEIGHT_ADAPTATION -> "Option C"
    ModelEvolutionOption.PRODUCT_DERIVATIVE -> "Option D"
    ModelEvolutionOption.HYBRID_RUNTIME -> "Option E"
}
