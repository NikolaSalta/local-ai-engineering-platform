package com.localai.platform.ui

import com.localai.platform.context.PromptComplexity
import com.localai.platform.context.TaskType
import com.localai.platform.modelevolution.ModelEvolutionOption
import com.localai.platform.modelevolution.ModelEvolutionSnapshot
import com.localai.platform.state.AgentOutputSnapshot
import com.localai.platform.state.AgentRunSummary
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.state.TraceEvent
import com.localai.platform.ui.panels.ComposerPanel
import com.localai.platform.ui.panels.ControlBarPanel
import com.localai.platform.ui.panels.GlobalAiShellPanel
import java.awt.Component
import java.awt.Container
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JComponent
import javax.swing.JScrollPane
import javax.swing.JTextArea
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AgentUiPanelsTest {

    @Test
    fun `global ai shell exposes tabbed request answer execution context and diagnostics`() {
        val composerPanel = ComposerPanel(
            onSubmit = { _, _, _ -> },
            onRefreshModels = {},
        )
        val controlBarPanel = ControlBarPanel({}, {}, {}, {})
        controlBarPanel.update(ExecutionStatus.IDLE)
        val shellPanel = GlobalAiShellPanel(composerPanel, controlBarPanel)

        val buttonTexts = collectButtons(shellPanel).map { it.text }
        assertTrue("Start" in buttonTexts)
        assertNotNull(findComponentByName(shellPanel, "globalai-shell-panel"))
        assertNotNull(findComponentByName(shellPanel, "globalai-main-tabbed-pane"))
        assertNotNull(findComponentByName(shellPanel, "globalai-tab-request"))
        assertNotNull(findComponentByName(shellPanel, "globalai-tab-answer"))
        assertNotNull(findComponentByName(shellPanel, "globalai-tab-execution"))
        assertNotNull(findComponentByName(shellPanel, "globalai-tab-context"))
        assertNotNull(findComponentByName(shellPanel, "globalai-tab-diagnostics"))
        assertNotNull(findComponentByName(shellPanel, "globalai-request-reference-panel"))
        assertNotNull(findComponentByName(shellPanel, "globalai-live-processing-panel"))
        assertNotNull(findComponentByName(shellPanel, "globalai-progressive-answer-panel"))
        assertNotNull(findComponentByName(shellPanel, "globalai-final-verdict-panel"))
        assertNotNull(findComponentByName(shellPanel, "globalai-secondary-surfaces"))
        assertNotNull(findComponentByName(shellPanel, "collapsible-section-diagnostics"))
        assertNotNull(findComponentByName(shellPanel, "collapsible-section-ram"))
        assertNotNull(findComponentByName(shellPanel, "collapsible-section-artifacts"))
        assertNotNull(findComponentByName(shellPanel, "processing-step-request-understanding"))
        assertNotNull(findComponentByName(shellPanel, "processing-step-execution-trace"))
        val selector = findComponentByName(shellPanel, "agent-model-selector") as JComboBox<*>
        assertEquals("Auto", selector.selectedItem)
        assertTrue("Refresh Models" in buttonTexts)
    }

    @Test
    fun `global ai shell updates composer model state`() {
        val composerPanel = ComposerPanel(
            onSubmit = { _, _, _ -> },
            onRefreshModels = {},
        )
        val controlBarPanel = ControlBarPanel({}, {}, {}, {})
        val shellPanel = GlobalAiShellPanel(composerPanel, controlBarPanel)

        shellPanel.renderSnapshot(
            ExecutionSnapshot(
                agentOutput = AgentOutputSnapshot(
                    availableModels = listOf("Auto", "qwen3:1.7b"),
                    requestedModel = "Auto",
                    refreshInProgress = true,
                    discoveredModelsCount = 1,
                    lastModelsRefreshAt = "10:15:30",
                ),
            ),
        )

        val refreshButton = findComponentByName(shellPanel, "agent-refresh-models-button") as JButton
        val modelsStatusLabel = findComponentByName(shellPanel, "agent-models-status-label") as javax.swing.JLabel
        val lastRefreshLabel = findComponentByName(shellPanel, "agent-models-last-refresh-label") as javax.swing.JLabel

        assertTrue(!refreshButton.isEnabled)
        assertEquals("Refreshing...", refreshButton.text)
        assertEquals("Models: 1 discovered", modelsStatusLabel.text)
        assertEquals("Last refresh: 10:15:30", lastRefreshLabel.text)
    }

    @Test
    fun `global ai shell renders request processing and answer separately`() {
        val composerPanel = ComposerPanel(
            onSubmit = { _, _, _ -> },
            onRefreshModels = {},
        )
        val controlBarPanel = ControlBarPanel({}, {}, {}, {})
        val shellPanel = GlobalAiShellPanel(composerPanel, controlBarPanel)

        shellPanel.renderSnapshot(
            ExecutionSnapshot(
                stage = "execution-planning",
                promptComplexity = PromptComplexity.MULTI_STAGE,
                partitionCount = 5,
                currentNodeId = "partition-P2",
                reconciliationStatus = "pending",
                taskType = TaskType.ARCHITECTURE_REVIEW,
                selectedTarget = "/repo",
                selectedModel = "qwen2.5-coder:7b",
                evidenceStatus = "sufficient",
                routeReason = "Selected qwen2.5-coder:7b for architecture review",
                trace = listOf(
                    TraceEvent("prompt-recognized", "Primary archetype detected", "prompt-recognition"),
                    TraceEvent("execution-graph-built", "Graph nodes: 14", "execution-planning"),
                ),
                agentOutput = AgentOutputSnapshot(
                    currentStatus = ExecutionStatus.RUNNING,
                    history = listOf(
                        AgentRunSummary(
                            runId = "run-1",
                            status = ExecutionStatus.RUNNING,
                            promptPreview = "Explain repository structure",
                        ),
                    ),
                ),
            ),
        )

        val requestReference = findComponentByName(shellPanel, "globalai-request-reference-panel") as JTextArea
        val processingStatus = findComponentByName(shellPanel, "globalai-live-processing-status") as JTextArea
        val processingMap = findComponentByName(shellPanel, "globalai-live-processing-map") as JTextArea
        val traceStep = findComponentByName(shellPanel, "processing-step-execution-trace-content") as JTextArea
        val answer = findComponentByName(shellPanel, "globalai-progressive-answer-content") as JTextArea

        assertTrue(requestReference.text.contains("Explain repository structure"))
        assertTrue(processingStatus.text.contains("Stage: execution-planning"))
        assertTrue(processingMap.text.contains("Selected target: /repo"))
        assertTrue(processingMap.text.contains("Route reason: Selected qwen2.5-coder:7b for architecture review"))
        assertTrue(traceStep.text.contains("[prompt-recognized | prompt-recognition] Primary archetype detected"))
        assertTrue(answer.text.contains("Stage: execution-planning"))
        assertTrue(answer.text.contains("Recent trace:"))
    }

    @Test
    fun `global ai shell renders progressive answer and final verdict for completed run`() {
        val composerPanel = ComposerPanel(
            onSubmit = { _, _, _ -> },
            onRefreshModels = {},
        )
        val controlBarPanel = ControlBarPanel({}, {}, {}, {})
        val shellPanel = GlobalAiShellPanel(composerPanel, controlBarPanel)

        shellPanel.renderSnapshot(
            ExecutionSnapshot(
                selectedTarget = "/repo/service",
                selectedModel = "qwen2.5-coder:7b",
                evidenceStatus = "sufficient",
                modelEvolution = ModelEvolutionSnapshot(
                    selectedBaseModel = "qwen2.5-coder:7b",
                    productAlias = "globalai-default",
                    activeRuntimeReference = "qwen2.5-coder:7b",
                    recommendedOption = ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY,
                    datasetReadiness = "curated-candidates-ready",
                    replacementStatus = "shadow-validated",
                ),
                agentOutput = AgentOutputSnapshot(
                    currentStatus = ExecutionStatus.COMPLETED,
                    lastCompletedResponse = "Narrative final result",
                    history = listOf(
                        AgentRunSummary(
                            runId = "run-2",
                            status = ExecutionStatus.COMPLETED,
                            promptPreview = "Generate final architecture summary",
                        ),
                    ),
                ),
            ),
        )

        val modelEvolutionPanel = findComponentByName(shellPanel, "globalai-model-evolution-bridge") as JTextArea
        val answer = findComponentByName(shellPanel, "globalai-progressive-answer-content") as JTextArea
        val verdict = findComponentByName(shellPanel, "globalai-final-verdict-content") as JTextArea

        assertTrue(modelEvolutionPanel.text.contains("Base model: qwen2.5-coder:7b"))
        assertTrue(modelEvolutionPanel.text.contains("Replacement: shadow-validated"))
        assertTrue(answer.text.contains("Narrative final result"))
        assertTrue(verdict.text.contains("The run completed and the final result is ready"))
    }

    @Test
    fun `composer keeps large input usable in global ai shell`() {
        var submittedPrompt = ""
        val composerPanel = ComposerPanel(
            onSubmit = { prompt, _, _ -> submittedPrompt = prompt },
            onRefreshModels = {},
        )
        val controlBarPanel = ControlBarPanel({}, {}, {}, {})
        val shellPanel = GlobalAiShellPanel(composerPanel, controlBarPanel)

        val inputComponent = findComponentByName(shellPanel, "agent-input-component")
        when (inputComponent) {
            is JScrollPane -> ((inputComponent.viewport.view) as JTextArea).text = "Very long prompt line 1\nline 2\nline 3"
            is com.intellij.ui.EditorTextField -> inputComponent.text = "Very long prompt line 1\nline 2\nline 3"
        }
        collectButtons(shellPanel).first { it.text == "Start" }.doClick()

        assertEquals("Very long prompt line 1\nline 2\nline 3", submittedPrompt)
        when (inputComponent) {
            is JScrollPane -> assertTrue((((inputComponent.viewport.view) as JTextArea).text).contains("line 2"))
            is com.intellij.ui.EditorTextField -> assertTrue(inputComponent.text.contains("line 2"))
        }
    }

    private fun collectButtons(component: Component): List<JButton> {
        val result = mutableListOf<JButton>()
        if (component is JButton) {
            result += component
        }
        if (component is Container) {
            component.components.forEach { child ->
                result += collectButtons(child)
            }
        }
        return result
    }

    private fun findComponentByName(component: Component, name: String): Component? {
        if ((component as? JComponent)?.name == name) {
            return component
        }
        if (component is Container) {
            component.components.forEach { child ->
                val found = findComponentByName(child, name)
                if (found != null) return found
            }
        }
        return null
    }
}
