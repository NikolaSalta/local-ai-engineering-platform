package com.localai.platform.ui.panels

import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBUI
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.ui.projection.AnswerViewportProjection
import com.localai.platform.ui.projection.FinalVerdictProjection
import com.localai.platform.ui.projection.NarrativeProjectionService
import com.localai.platform.ui.projection.ProcessingStepItem
import com.localai.platform.ui.projection.ProcessingViewportProjection
import com.localai.platform.ui.projection.formatEvolutionOptionLabel
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.GridLayout
import javax.swing.BoxLayout
import javax.swing.DefaultComboBoxModel
import javax.swing.JComboBox
import javax.swing.JPanel
import javax.swing.JTabbedPane
import javax.swing.JToggleButton
import javax.swing.SwingUtilities

class GlobalAiShellPanel(
    private val composerPanel: ComposerPanel,
    private val controlBarPanel: ControlBarPanel,
    private val projectionService: NarrativeProjectionService = NarrativeProjectionService(),
) : JPanel(BorderLayout()) {

    private val planningDepthSelector = JComboBox(DefaultComboBoxModel(arrayOf("Balanced", "Deep", "Super-Deep")))
    private val modeBadge = JBLabel("Mode: GlobalAI Narrative")
    private val taskBadge = JBLabel("Task: UNKNOWN")
    private val modelBadge = JBLabel("Model: unresolved")
    private val evidenceBadge = JBLabel("Evidence: not-started")
    private val routeBadge = JBLabel("Route: not-routed")
    private val requestReferencePanel = JBTextArea()
    private val modelEvolutionBridgePanel = JBTextArea()
    private val processingViewportPanel = LiveProcessingViewportPanel()
    private val progressiveAnswerPanel = ProgressiveAnswerPanel()
    private val diagnosticsDrawer = CollapsibleTextSectionPanel("Diagnostics")
    private val ramDrawer = CollapsibleTextSectionPanel("RAM")
    private val artifactsDrawer = CollapsibleTextSectionPanel("Artifacts")
    private val diagnosticsSurfacesPanel = JPanel().apply {
        layout = BoxLayout(this, BoxLayout.Y_AXIS)
        name = "globalai-secondary-surfaces"
        add(diagnosticsDrawer)
        add(ramDrawer)
        add(artifactsDrawer)
    }

    private val mainTabbedPane = JTabbedPane().apply {
        name = "globalai-main-tabbed-pane"
        tabPlacement = JTabbedPane.TOP
    }

    private var previousAgentStatus: ExecutionStatus = ExecutionStatus.IDLE

    init {
        name = "globalai-shell-panel"
        border = JBUI.Borders.empty(8)
        planningDepthSelector.name = "globalai-planning-depth-selector"

        requestReferencePanel.name = "globalai-request-reference-panel"
        requestReferencePanel.isEditable = false
        requestReferencePanel.lineWrap = true
        requestReferencePanel.wrapStyleWord = true
        requestReferencePanel.rows = 6
        requestReferencePanel.text = "No active request yet."

        modelEvolutionBridgePanel.name = "globalai-model-evolution-bridge"
        modelEvolutionBridgePanel.isEditable = false
        modelEvolutionBridgePanel.lineWrap = true
        modelEvolutionBridgePanel.wrapStyleWord = true
        modelEvolutionBridgePanel.rows = 6
        modelEvolutionBridgePanel.text = "Model evolution bridge is waiting for discovery."

        val headerPanel = JPanel(BorderLayout(0, 8)).apply {
            name = "globalai-header-panel"
            add(
                JPanel(GridLayout(3, 2, 8, 6)).apply {
                    add(modeBadge)
                    add(taskBadge)
                    add(modelBadge)
                    add(evidenceBadge)
                    add(routeBadge)
                    add(
                        JPanel(BorderLayout(8, 0)).apply {
                            add(JBLabel("Planning depth"), BorderLayout.WEST)
                            add(planningDepthSelector, BorderLayout.CENTER)
                        },
                    )
                },
                BorderLayout.CENTER,
            )
        }

        val requestTab = JPanel(BorderLayout(0, 8)).apply {
            name = "globalai-tab-request"
            add(headerPanel, BorderLayout.NORTH)
            add(
                JPanel(BorderLayout()).apply {
                    name = "globalai-composer-container"
                    add(composerPanel, BorderLayout.CENTER)
                },
                BorderLayout.CENTER,
            )
        }

        val answerTab = JPanel(BorderLayout()).apply {
            name = "globalai-tab-answer"
            add(progressiveAnswerPanel, BorderLayout.CENTER)
        }

        val executionTab = JPanel(BorderLayout()).apply {
            name = "globalai-tab-execution"
            add(JBScrollPane(processingViewportPanel).apply { border = JBUI.Borders.empty() }, BorderLayout.CENTER)
        }

        val contextTab = JPanel(BorderLayout(0, 8)).apply {
            name = "globalai-tab-context"
            add(
                JPanel(GridLayout(1, 2, 8, 0)).apply {
                    add(
                        JPanel(BorderLayout(0, 6)).apply {
                            name = "globalai-request-reference-container"
                            add(JBLabel("Текущий запрос"), BorderLayout.NORTH)
                            add(JBScrollPane(requestReferencePanel), BorderLayout.CENTER)
                        },
                    )
                    add(
                        JPanel(BorderLayout(0, 6)).apply {
                            name = "globalai-model-evolution-panel"
                            add(JBLabel("Model evolution"), BorderLayout.NORTH)
                            add(JBScrollPane(modelEvolutionBridgePanel), BorderLayout.CENTER)
                        },
                    )
                },
                BorderLayout.CENTER,
            )
        }

        val diagnosticsTab = JPanel(BorderLayout()).apply {
            name = "globalai-tab-diagnostics"
            add(
                JBScrollPane(diagnosticsSurfacesPanel).apply {
                    name = "globalai-diagnostics-scroll"
                    border = JBUI.Borders.empty()
                },
                BorderLayout.CENTER,
            )
        }

        mainTabbedPane.addTab("Запрос", requestTab)
        mainTabbedPane.addTab("Ответ", answerTab)
        mainTabbedPane.addTab("Выполнение", executionTab)
        mainTabbedPane.addTab("Контекст", contextTab)
        mainTabbedPane.addTab("Диагностика", diagnosticsTab)

        add(mainTabbedPane, BorderLayout.CENTER)
        add(controlBarPanel, BorderLayout.SOUTH)

        renderSnapshot(ExecutionSnapshot())
    }

    fun renderSnapshot(snapshot: ExecutionSnapshot) {
        composerPanel.updateModelOptions(
            availableModels = snapshot.agentOutput.availableModels,
            requestedModel = snapshot.agentOutput.requestedModel,
            refreshInProgress = snapshot.agentOutput.refreshInProgress,
            discoveredModelsCount = snapshot.agentOutput.discoveredModelsCount,
            lastModelsRefreshAt = snapshot.agentOutput.lastModelsRefreshAt,
        )

        val projection = projectionService.project(
            snapshot = snapshot,
            selectedPlanningDepth = planningDepthSelector.selectedItem?.toString() ?: "Balanced",
        )

        taskBadge.text = "Task: ${snapshot.taskType}"
        modelBadge.text = "Model: ${snapshot.selectedModel}"
        evidenceBadge.text = "Evidence: ${snapshot.evidenceStatus}"
        routeBadge.text = "Route: ${snapshot.routeReason.ifBlank { "not-routed" }}"

        requestReferencePanel.text = buildString {
            appendLine("Prompt preview: ${projection.requestContext.promptPreview}")
            appendLine("Selected target: ${projection.requestContext.selectedTarget}")
            appendLine("Requested model: ${projection.requestContext.requestedModel}")
            appendLine("Active model: ${projection.requestContext.activeModel}")
            appendLine("Evidence: ${projection.requestContext.evidenceStatus}")
            appendLine("Route summary: ${projection.requestContext.routeSummary}")
        }

        modelEvolutionBridgePanel.text = buildString {
            appendLine("Base model: ${snapshot.modelEvolution.selectedBaseModel}")
            appendLine("Product alias: ${snapshot.modelEvolution.productAlias}")
            appendLine("Active runtime: ${snapshot.modelEvolution.activeRuntimeReference}")
            appendLine("Recommended path: ${formatEvolutionOptionLabel(snapshot.modelEvolution.recommendedOption)}")
            appendLine("Dataset readiness: ${snapshot.modelEvolution.datasetReadiness}")
            appendLine("Replacement: ${snapshot.modelEvolution.replacementStatus}")
        }

        processingViewportPanel.update(projection.processing)
        progressiveAnswerPanel.update(
            snapshot = snapshot,
            answerProjection = projection.answer,
            finalVerdictProjection = projection.finalVerdict,
        )
        diagnosticsDrawer.update(projection.secondarySurfaces.diagnostics)
        ramDrawer.update(projection.secondarySurfaces.ram)
        artifactsDrawer.update(projection.secondarySurfaces.artifacts)

        val st = snapshot.agentOutput.currentStatus
        if ((st == ExecutionStatus.STREAMING || st == ExecutionStatus.COMPLETED) &&
            previousAgentStatus != ExecutionStatus.STREAMING &&
            previousAgentStatus != ExecutionStatus.COMPLETED
        ) {
            SwingUtilities.invokeLater {
                mainTabbedPane.selectedIndex = TAB_ANSWER
            }
        }
        previousAgentStatus = st
    }

    private companion object {
        private const val TAB_ANSWER = 1
    }
}

private class LiveProcessingViewportPanel : JPanel(BorderLayout(0, 8)) {
    private val headlineLabel = JBLabel("Live processing viewport")
    private val statusArea = JBTextArea()
    private val processingMapArea = JBTextArea()
    private val stepsContainer = JPanel()

    init {
        name = "globalai-live-processing-panel"
        minimumSize = Dimension(JBUI.scale(200), JBUI.scale(120))
        statusArea.name = "globalai-live-processing-status"
        statusArea.isEditable = false
        statusArea.lineWrap = true
        statusArea.wrapStyleWord = true
        statusArea.rows = 4

        processingMapArea.name = "globalai-live-processing-map"
        processingMapArea.isEditable = false
        processingMapArea.lineWrap = true
        processingMapArea.wrapStyleWord = true
        processingMapArea.rows = 8

        stepsContainer.layout = BoxLayout(stepsContainer, BoxLayout.Y_AXIS)
        stepsContainer.name = "globalai-live-processing-steps"

        add(
            JPanel(BorderLayout(0, 6)).apply {
                add(JBLabel("Live processing"), BorderLayout.NORTH)
                add(headlineLabel, BorderLayout.CENTER)
                add(JBScrollPane(statusArea), BorderLayout.SOUTH)
            },
            BorderLayout.NORTH,
        )
        add(
            JPanel(BorderLayout(0, 8)).apply {
                add(JBScrollPane(processingMapArea), BorderLayout.NORTH)
                add(JBScrollPane(stepsContainer), BorderLayout.CENTER)
            },
            BorderLayout.CENTER,
        )
    }

    fun update(projection: ProcessingViewportProjection) {
        headlineLabel.text = projection.headline
        statusArea.text = projection.liveStatus
        processingMapArea.text = buildString {
            appendLine("What is being processed")
            appendLine(projection.whatProcessing)
            appendLine()
            appendLine("Where it is being processed")
            appendLine(projection.whereProcessing)
            appendLine()
            appendLine("How it is being processed")
            append(projection.howProcessing)
        }

        stepsContainer.removeAll()
        projection.items.forEach { item ->
            stepsContainer.add(
                CollapsibleTextSectionPanel(item.title, item.expandedByDefault).apply {
                    rename("processing-step-${item.id}")
                    update(
                        buildString {
                            appendLine(item.summary)
                            appendLine()
                            append(item.details)
                        },
                    )
                },
            )
        }
        revalidate()
        repaint()
    }
}

private class ProgressiveAnswerPanel : JPanel(BorderLayout(0, 8)) {
    private val statusLabel = JBLabel("The answer viewport is waiting for execution.")
    private val answerArea = JBTextArea()
    private val answerScrollPane = JBScrollPane(answerArea)
    private val finalVerdictArea = JBTextArea()
    private val finalVerdictScrollPane = JBScrollPane(finalVerdictArea)
    private var followAnswerBottom = true
    private var programmaticAnswerScroll = false

    init {
        name = "globalai-progressive-answer-panel"
        minimumSize = Dimension(JBUI.scale(200), JBUI.scale(100))
        answerArea.name = "globalai-progressive-answer-content"
        answerArea.isEditable = false
        answerArea.lineWrap = true
        answerArea.wrapStyleWord = true
        answerArea.rows = 12

        finalVerdictArea.name = "globalai-final-verdict-content"
        finalVerdictArea.isEditable = false
        finalVerdictArea.lineWrap = true
        finalVerdictArea.wrapStyleWord = true
        finalVerdictArea.rows = 5

        answerScrollPane.name = "globalai-progressive-answer-scroll-pane"
        finalVerdictScrollPane.name = "globalai-final-verdict-scroll-pane"

        answerScrollPane.verticalScrollBar.addAdjustmentListener {
            if (programmaticAnswerScroll) {
                programmaticAnswerScroll = false
                return@addAdjustmentListener
            }
            followAnswerBottom = isAnswerScrollBarNearBottom(answerScrollPane.verticalScrollBar)
        }

        add(
            JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                border = JBUI.Borders.emptyBottom(4)
                add(JBLabel("Ответ модели"))
                add(statusLabel)
            },
            BorderLayout.NORTH,
        )
        add(answerScrollPane, BorderLayout.CENTER)
        add(
            JPanel(BorderLayout(0, 6)).apply {
                name = "globalai-final-verdict-panel"
                add(JBLabel("Final verdict"), BorderLayout.NORTH)
                add(finalVerdictScrollPane, BorderLayout.CENTER)
            },
            BorderLayout.SOUTH,
        )
    }

    fun update(
        snapshot: ExecutionSnapshot,
        answerProjection: AnswerViewportProjection,
        finalVerdictProjection: FinalVerdictProjection,
    ) {
        statusLabel.text = answerProjection.statusSummary
        val visibleBody = answerProjection.body.ifBlank { answerProjection.placeholder }
        val shouldScroll = shouldAutoScrollAnswerViewport(snapshot, answerProjection.body, followAnswerBottom)
        answerArea.text = visibleBody
        when (snapshot.agentOutput.currentStatus) {
            ExecutionStatus.COMPLETED,
            ExecutionStatus.FAILED,
            ExecutionStatus.STOPPED,
            -> scrollAnswerToTop()
            else -> if (shouldScroll) {
                scrollAnswerToBottom()
            }
        }
        finalVerdictArea.text = finalVerdictProjection.verdict
    }

    private fun scrollAnswerToBottom() {
        SwingUtilities.invokeLater {
            val verticalScrollBar = answerScrollPane.verticalScrollBar
            programmaticAnswerScroll = true
            answerArea.caretPosition = answerArea.document.length
            verticalScrollBar.value = verticalScrollBar.maximum
        }
    }

    private fun scrollAnswerToTop() {
        SwingUtilities.invokeLater {
            programmaticAnswerScroll = true
            answerScrollPane.verticalScrollBar.value = 0
            answerArea.caretPosition = 0
        }
    }
}

class CollapsibleTextSectionPanel(
    title: String,
    expandedByDefault: Boolean = true,
) : JPanel(BorderLayout()) {
    private val toggleButton = JToggleButton()
    private val contentArea = JBTextArea()
    private val scrollPane = JBScrollPane(contentArea)

    var titleText: String = title
        set(value) {
            field = value
            updateToggleText()
        }

    init {
        name = "collapsible-section-${title.lowercase().replace(' ', '-')}"
        border = JBUI.Borders.emptyBottom(8)
        contentArea.isEditable = false
        contentArea.lineWrap = true
        contentArea.wrapStyleWord = true
        contentArea.rows = 5
        contentArea.name = "${name}-content"
        toggleButton.isSelected = expandedByDefault
        updateToggleText()
        toggleButton.addActionListener { updateExpandedState() }
        add(toggleButton, BorderLayout.NORTH)
        add(scrollPane, BorderLayout.CENTER)
        updateExpandedState()
    }

    fun update(text: String) {
        contentArea.text = text
    }

    fun rename(baseName: String) {
        name = baseName
        contentArea.name = "${baseName}-content"
    }

    private fun updateToggleText() {
        toggleButton.text = if (toggleButton.isSelected) "Hide $titleText" else "Show $titleText"
    }

    private fun updateExpandedState() {
        scrollPane.isVisible = toggleButton.isSelected
        updateToggleText()
        revalidate()
        repaint()
    }
}

private fun shouldAutoScrollAnswerViewport(
    snapshot: ExecutionSnapshot,
    visibleResponse: String,
    followAnswerBottom: Boolean,
): Boolean {
    if (!followAnswerBottom || visibleResponse.isBlank()) {
        return false
    }
    val status = snapshot.agentOutput.currentStatus
    return status == com.localai.platform.state.ExecutionStatus.STREAMING ||
        status == com.localai.platform.state.ExecutionStatus.RUNNING
}

private fun isAnswerScrollBarNearBottom(
    scrollBar: javax.swing.JScrollBar,
    threshold: Int = AUTO_SCROLL_BOTTOM_THRESHOLD,
): Boolean {
    val distanceToBottom = scrollBar.maximum - (scrollBar.value + scrollBar.visibleAmount)
    return distanceToBottom <= threshold
}

private const val AUTO_SCROLL_BOTTOM_THRESHOLD = 4
