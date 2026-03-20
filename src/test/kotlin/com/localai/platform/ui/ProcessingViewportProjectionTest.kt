package com.localai.platform.ui

import com.localai.platform.context.TaskType
import com.localai.platform.state.AgentOutputSnapshot
import com.localai.platform.state.AgentRunSummary
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.state.TraceEvent
import com.localai.platform.ui.projection.NarrativeProjectionService
import kotlin.test.Test
import kotlin.test.assertTrue

class ProcessingViewportProjectionTest {

    @Test
    fun `processing projection explains what where and how`() {
        val projection = NarrativeProjectionService().project(
            snapshot = ExecutionSnapshot(
                taskType = TaskType.ARCHITECTURE_REVIEW,
                stage = "target-resolution",
                currentNodeId = "target-resolution",
                selectedTarget = "/repo/module",
                selectedModel = "qwen2.5-coder:7b",
                routeReason = "Focused on architecture review path",
                trace = listOf(
                    TraceEvent("target-resolution", "Resolved target module", "target-resolution"),
                ),
                agentOutput = AgentOutputSnapshot(
                    currentStatus = ExecutionStatus.RUNNING,
                    requestedModel = "Auto",
                    history = listOf(
                        AgentRunSummary(
                            runId = "run-1",
                            status = ExecutionStatus.RUNNING,
                            promptPreview = "Review the module architecture",
                        ),
                    ),
                ),
            ),
            selectedPlanningDepth = "Deep",
        )

        assertTrue(projection.processing.whatProcessing.contains("Review the module architecture"))
        assertTrue(projection.processing.whereProcessing.contains("/repo/module"))
        assertTrue(projection.processing.howProcessing.contains("Focused on architecture review path"))
        assertTrue(projection.processing.items.any { it.title == "Live Processing Trace" })
    }
}
