package com.localai.platform.ui

import com.localai.platform.context.TaskType
import com.localai.platform.state.AgentOutputSnapshot
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.ui.projection.NarrativeProjectionService
import kotlin.test.Test
import kotlin.test.assertTrue

class PlanningFirstLifecycleTest {

    @Test
    fun `running lifecycle keeps answer viewport secondary until synthesis`() {
        val projection = NarrativeProjectionService().project(
            snapshot = ExecutionSnapshot(
                taskType = TaskType.REPOSITORY_ANALYSIS,
                stage = "execution-planning",
                selectedTarget = "/repo",
                selectedModel = "qwen2.5-coder:7b",
                agentOutput = AgentOutputSnapshot(
                    currentStatus = ExecutionStatus.RUNNING,
                ),
            ),
            selectedPlanningDepth = "Super-Deep",
        )

        assertTrue(projection.processing.liveStatus.contains("execution-planning"))
        assertTrue(projection.answer.body.contains("Stage:"))
        assertTrue(projection.answer.body.contains("execution-planning"))
        assertTrue(projection.finalVerdict.verdict.contains("provisional"))
    }

    @Test
    fun `streaming lifecycle fills answer viewport while processing remains visible`() {
        val projection = NarrativeProjectionService().project(
            snapshot = ExecutionSnapshot(
                taskType = TaskType.REPOSITORY_ANALYSIS,
                stage = "response-stream",
                selectedTarget = "/repo",
                selectedModel = "qwen2.5-coder:7b",
                agentOutput = AgentOutputSnapshot(
                    currentStatus = ExecutionStatus.STREAMING,
                    currentResponse = "streamed chunk",
                ),
            ),
            selectedPlanningDepth = "Balanced",
        )

        assertTrue(projection.processing.headline.contains("streaming"))
        assertTrue(projection.answer.body.contains("streamed chunk"))
        assertTrue(projection.answer.statusSummary.contains("streamed output"))
    }
}
