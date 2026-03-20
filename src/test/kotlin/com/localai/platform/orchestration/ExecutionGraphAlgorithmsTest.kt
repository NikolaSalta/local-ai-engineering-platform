package com.localai.platform.orchestration

import com.intellij.openapi.project.Project
import com.localai.platform.context.ExecutionNode
import com.localai.platform.context.ExecutionNodeKind
import com.localai.platform.evidence.EvidenceItem
import com.localai.platform.evidence.EvidenceStatus
import com.localai.platform.pipeline.PromptAnalysisService
import com.localai.platform.state.AgentOutputSnapshot
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExecutionGraphAlgorithmsTest {

    @Test
    fun `topological levels keep dependent nodes after prerequisites`() {
        val levels = topologicalLevels(
            listOf(
                ExecutionNode(
                    nodeId = "partition-P1",
                    label = "Architecture",
                    kind = ExecutionNodeKind.PARTITION,
                ),
                ExecutionNode(
                    nodeId = "partition-P2",
                    label = "Security",
                    kind = ExecutionNodeKind.PARTITION,
                    dependsOn = listOf("partition-P1"),
                    canRunInParallel = true,
                ),
                ExecutionNode(
                    nodeId = "partition-P3",
                    label = "Docs",
                    kind = ExecutionNodeKind.PARTITION,
                    canRunInParallel = true,
                ),
            ),
        )

        assertEquals(listOf("partition-P1", "partition-P3"), levels.first().map { it.nodeId })
        assertEquals(listOf("partition-P2"), levels.last().map { it.nodeId })
    }

    @Test
    fun `structured synthesis prompt keeps only preview and evidence summaries`() {
        val rawPrompt = "UNSAFE_SECRET_MARKER should never appear in the synthesis payload"
        val promptPreview = "Safe prompt preview only"
        val analysis = PromptAnalysisService().analyze(
            "Analyze architecture, review security and validate docs for this plugin project.",
        )
        val orchestrator = LocalAiOrchestratorService(mock<Project>())

        val synthesisPrompt = orchestrator.buildSynthesisPrompt(
            analysis = analysis,
            routeSummary = "Interpretation: deterministic local parser; Synthesis: qwen2.5-coder:7b",
            branchSummaries = listOf("Repository architecture analysis", "Security review"),
            evidence = EvidenceStatus(
                items = listOf(
                    EvidenceItem("target clarity", true, "Resolved target"),
                    EvidenceItem("prompt partitions reconciled", true, "Reconciled 2 branches"),
                ),
            ),
            promptPreview = promptPreview,
        )

        assertTrue(synthesisPrompt.contains(promptPreview))
        assertTrue(synthesisPrompt.contains("Security review"))
        assertFalse(synthesisPrompt.contains(rawPrompt))
        assertFalse(synthesisPrompt.contains("UNSAFE_SECRET_MARKER"))
    }

    @Test
    fun `model refresh merge preserves completed response while updating model list`() {
        val snapshot = ExecutionSnapshot(
            status = ExecutionStatus.COMPLETED,
            stage = "completed",
            selectedModel = "qwen-coder-local:latest",
            agentOutput = AgentOutputSnapshot(
                currentStatus = ExecutionStatus.COMPLETED,
                currentResponse = "Full agent response",
                lastCompletedResponse = "Full agent response",
                requestedModel = "Auto",
            ),
        )

        val merged = mergeModelRefreshSnapshot(
            snapshot = snapshot,
            models = listOf("Auto", "qwen-coder-local:latest", "qwen3:1.7b"),
            discoveredModelsCount = 2,
            lastRefreshAt = "12:00:00",
        )

        assertEquals(ExecutionStatus.COMPLETED, merged.status)
        assertEquals("Full agent response", merged.agentOutput.currentResponse)
        assertEquals("Full agent response", merged.agentOutput.lastCompletedResponse)
        assertEquals(listOf("Auto", "qwen-coder-local:latest", "qwen3:1.7b"), merged.agentOutput.availableModels)
        assertEquals("12:00:00", merged.agentOutput.lastModelsRefreshAt)
    }
}
