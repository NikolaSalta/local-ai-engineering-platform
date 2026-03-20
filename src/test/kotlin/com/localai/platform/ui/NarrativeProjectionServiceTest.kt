package com.localai.platform.ui

import com.localai.platform.context.PromptComplexity
import com.localai.platform.context.TaskType
import com.localai.platform.state.AgentOutputSnapshot
import com.localai.platform.state.AgentRunSummary
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.state.TraceEvent
import com.localai.platform.ui.projection.NarrativeProjectionService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NarrativeProjectionServiceTest {

    @Test
    fun `projection creates separated request processing and answer projections`() {
        val service = NarrativeProjectionService()

        val projection = service.project(
            snapshot = ExecutionSnapshot(
                taskType = TaskType.FEATURE_IMPLEMENTATION,
                stage = "execution-planning",
                promptComplexity = PromptComplexity.MULTI_STAGE,
                partitionCount = 4,
                currentNodeId = "partition-P2",
                evidenceStatus = "sufficient",
                selectedTarget = "/repo/service",
                selectedModel = "qwen2.5-coder:7b",
                routeReason = "Selected qwen2.5-coder:7b for feature implementation",
                trace = listOf(
                    TraceEvent("prompt-recognized", "Feature prompt detected", "prompt-recognition"),
                ),
                agentOutput = AgentOutputSnapshot(
                    currentStatus = ExecutionStatus.RUNNING,
                    history = listOf(
                        AgentRunSummary(
                            runId = "run-1",
                            status = ExecutionStatus.RUNNING,
                            promptPreview = "Implement service layer",
                        ),
                    ),
                ),
            ),
            selectedPlanningDepth = "Super-Deep",
        )

        assertEquals("Super-Deep", projection.planning.planningDepth)
        assertTrue(projection.requestContext.promptPreview.contains("Implement service layer"))
        assertTrue(projection.processing.headline.contains("interpreting") || projection.processing.headline.contains("processing"))
        assertTrue(projection.processing.items.any { it.id == "execution-trace" })
        assertTrue(projection.answer.body.contains("Stage:") && projection.answer.body.contains("execution-planning"))
        assertTrue(projection.secondarySurfaces.diagnostics.contains("Task type: FEATURE_IMPLEMENTATION"))
    }

    @Test
    fun `projection surfaces final answer and verdict for completed runs`() {
        val service = NarrativeProjectionService()

        val projection = service.project(
            snapshot = ExecutionSnapshot(
                taskType = TaskType.REPOSITORY_ANALYSIS,
                evidenceStatus = "sufficient",
                selectedTarget = "/repo",
                selectedModel = "qwen2.5-coder:7b",
                agentOutput = AgentOutputSnapshot(
                    currentStatus = ExecutionStatus.COMPLETED,
                    lastCompletedResponse = "Completed final answer",
                ),
            ),
            selectedPlanningDepth = "Balanced",
        )

        assertTrue(projection.answer.body.contains("Completed final answer"))
        assertTrue(projection.finalVerdict.verdict.contains("completed"))
    }
}
