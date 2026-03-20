package com.localai.platform.ui.panels

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.fileTypes.FileTypes
import com.intellij.openapi.project.Project
import com.intellij.ui.OnePixelSplitter
import com.intellij.ui.EditorTextField
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import com.intellij.util.ui.JBUI
import com.localai.platform.modelevolution.ModelEvolutionOption
import com.localai.platform.settings.PluginSettingsState
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.GridLayout
import javax.swing.DefaultComboBoxModel
import javax.swing.DefaultListModel
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JComponent
import javax.swing.JScrollBar
import javax.swing.JTabbedPane
import javax.swing.JPanel
import javax.swing.SwingUtilities

data class AgentUiLayoutState(
    val outputSplitterProportion: Float = DEFAULT_OUTPUT_SPLITTER_PROPORTION,
    val centerSplitterProportion: Float = DEFAULT_CENTER_SPLITTER_PROPORTION,
)

interface AgentUiLayoutPersistence {
    fun load(): AgentUiLayoutState
    fun save(state: AgentUiLayoutState)
}

private object DefaultAgentUiLayoutPersistence : AgentUiLayoutPersistence {
    override fun load(): AgentUiLayoutState {
        val application = ApplicationManager.getApplication() ?: return AgentUiLayoutState()
        val settingsState = application.getService(PluginSettingsState::class.java)?.state ?: return AgentUiLayoutState()
        return AgentUiLayoutState(
            outputSplitterProportion = settingsState.agentOutputSplitterProportion,
            centerSplitterProportion = settingsState.agentCenterSplitterProportion,
        )
    }

    override fun save(state: AgentUiLayoutState) {
        val application = ApplicationManager.getApplication() ?: return
        val settingsState = application.getService(PluginSettingsState::class.java)?.state ?: return
        settingsState.agentOutputSplitterProportion = state.outputSplitterProportion
        settingsState.agentCenterSplitterProportion = state.centerSplitterProportion
    }
}

private interface PromptInputSurface {
    val component: JComponent
    var text: String
}

private class EditorPromptInputSurface(project: Project?) : PromptInputSurface {
    private val editorField = EditorTextField(
        EditorFactory.getInstance().createDocument(""),
        project,
        FileTypes.PLAIN_TEXT,
        false,
        false,
    )

    init {
        editorField.toolTipText = "Paste a function, prompt, or engineering request here"
        editorField.name = "agent-input-editor"
        editorField.preferredSize = Dimension(JBUI.scale(600), JBUI.scale(120))
        editorField.addSettingsProvider { editor ->
            editor.settings.isUseSoftWraps = true
            editor.settings.isLineMarkerAreaShown = false
            editor.settings.isIndentGuidesShown = false
            editor.settings.isLineNumbersShown = false
            editor.settings.isFoldingOutlineShown = false
            editor.settings.additionalColumnsCount = 2
            editor.settings.additionalLinesCount = 2
        }
    }

    override val component: JComponent = editorField.apply {
        name = "agent-input-component"
    }

    override var text: String
        get() = editorField.text
        set(value) {
            editorField.text = value
        }
}

private class TextAreaPromptInputSurface : PromptInputSurface {
    private val textArea = JBTextArea()
    private val scrollPane = JBScrollPane(textArea)

    init {
        textArea.rows = 10
        textArea.columns = 0
        textArea.lineWrap = true
        textArea.wrapStyleWord = true
        textArea.toolTipText = "Paste a function, prompt, or engineering request here"
        textArea.name = "agent-input-textarea"
        scrollPane.name = "agent-input-component"
        scrollPane.preferredSize = Dimension(JBUI.scale(600), JBUI.scale(120))
    }

    override val component: JComponent = scrollPane

    override var text: String
        get() = textArea.text
        set(value) {
            textArea.text = value
        }
}

private fun createPromptInputSurface(project: Project?): PromptInputSurface {
    return try {
        if (ApplicationManager.getApplication() != null) {
            EditorPromptInputSurface(project)
        } else {
            TextAreaPromptInputSurface()
        }
    } catch (_: Throwable) {
        TextAreaPromptInputSurface()
    }
}

class ComposerPanel(
    project: Project? = null,
    private val onSubmit: (String, String?, String) -> Unit,
    private val onRefreshModels: () -> Unit,
) : JPanel(BorderLayout()) {

    private val promptInput = createPromptInputSurface(project)
    private val targetField = JBTextField()
    private val modelSelector = JComboBox(DefaultComboBoxModel(arrayOf("Auto")))
    private val refreshButton = JButton("Refresh Models")
    private val modelsStatusLabel = JBLabel("Models: 0 discovered")
    private val lastRefreshLabel = JBLabel("Last refresh: never")

    init {
        border = JBUI.Borders.emptyBottom(8)
        modelSelector.name = "agent-model-selector"
        refreshButton.name = "agent-refresh-models-button"
        modelsStatusLabel.name = "agent-models-status-label"
        lastRefreshLabel.name = "agent-models-last-refresh-label"
        name = "globalai-composer-panel"

        val submitButton = JButton("Start")
        submitButton.name = "globalai-start-button"
        refreshButton.addActionListener { onRefreshModels() }
        submitButton.addActionListener {
            onSubmit(
                promptInput.text,
                targetField.text.takeIf { it.isNotBlank() },
                modelSelector.selectedItem?.toString() ?: "Auto",
            )
        }
        add(
            FormBuilder.createFormBuilder()
                .addComponent(JBLabel("Paste a request and start the GlobalAI planning-first runtime."))
                .addLabeledComponent(JBLabel("GlobalAI request"), promptInput.component, true)
                .addLabeledComponent(JBLabel("Explicit target path (optional)"), targetField, true)
                .addLabeledComponent(JBLabel("Model"), modelSelector, true)
                .addComponent(refreshButton)
                .addComponent(modelsStatusLabel)
                .addComponent(lastRefreshLabel)
                .addComponent(submitButton)
                .panel,
            BorderLayout.CENTER,
        )
    }

    fun updateModelOptions(
        availableModels: List<String>,
        requestedModel: String,
        refreshInProgress: Boolean,
        discoveredModelsCount: Int,
        lastModelsRefreshAt: String?,
    ) {
        val model = modelSelector.model as DefaultComboBoxModel<String>
        val normalizedOptions = if (availableModels.isEmpty()) listOf("Auto") else availableModels.distinct()
        model.removeAllElements()
        normalizedOptions.forEach(model::addElement)
        modelSelector.selectedItem = requestedModel.takeIf { it in normalizedOptions } ?: "Auto"
        refreshButton.isEnabled = !refreshInProgress
        refreshButton.text = if (refreshInProgress) "Refreshing..." else "Refresh Models"
        modelsStatusLabel.text = "Models: $discoveredModelsCount discovered"
        lastRefreshLabel.text = "Last refresh: ${lastModelsRefreshAt ?: "never"}"
    }
}

class AgentTabPanel(
    private val composerPanel: ComposerPanel,
    private val controlBarPanel: ControlBarPanel,
    private val layoutPersistence: AgentUiLayoutPersistence = DefaultAgentUiLayoutPersistence,
) : JPanel(BorderLayout()) {

    private var layoutState = layoutPersistence.load()
    private val statusPanel = JBTextArea()
    private val statusScrollPane = JBScrollPane(statusPanel)
    private val modelEvolutionPanel = JBTextArea()
    private val modelEvolutionScrollPane = JBScrollPane(modelEvolutionPanel)
    private val answerPanel = JBTextArea()
    private val answerScrollPane = JBScrollPane(answerPanel)
    private val diagnosticsPanel = JBTextArea()
    private val diagnosticsScrollPane = JBScrollPane(diagnosticsPanel)
    private val streamIndicator = JBLabel("Stream: Idle")
    private val activeModelBadge = JBLabel("Active model: unresolved")
    private val historyModel = DefaultListModel<String>()
    private val historyList = JBList(historyModel)
    private val historyScrollPane = JBScrollPane(historyList)
    private val outputSurface = OnePixelSplitter(false, layoutState.outputSplitterProportion)
    private val centerSurface = OnePixelSplitter(true, layoutState.centerSplitterProportion)
    private val topLevelSurface = OnePixelSplitter(true, DEFAULT_TOP_LEVEL_SPLITTER_PROPORTION)
    private var followAnswerBottom = true
    private var programmaticAnswerScroll = false

    init {
        border = JBUI.Borders.empty(8)

        statusPanel.isEditable = false
        statusPanel.rows = 6
        statusPanel.lineWrap = true
        statusPanel.wrapStyleWord = true
        statusPanel.name = "agent-status-panel"
        statusScrollPane.name = "agent-status-scroll-pane"
        statusScrollPane.preferredSize = Dimension(JBUI.scale(600), JBUI.scale(96))
        statusScrollPane.minimumSize = Dimension(JBUI.scale(320), JBUI.scale(72))

        answerPanel.isEditable = false
        answerPanel.lineWrap = true
        answerPanel.wrapStyleWord = true
        answerPanel.name = "agent-final-answer-panel"
        answerScrollPane.name = "agent-final-answer-scroll-pane"

        diagnosticsPanel.isEditable = false
        diagnosticsPanel.lineWrap = true
        diagnosticsPanel.wrapStyleWord = true
        diagnosticsPanel.name = "agent-diagnostics-panel"
        diagnosticsScrollPane.name = "agent-diagnostics-scroll-pane"

        modelEvolutionPanel.isEditable = false
        modelEvolutionPanel.lineWrap = true
        modelEvolutionPanel.wrapStyleWord = true
        modelEvolutionPanel.rows = 7
        modelEvolutionPanel.name = "agent-model-evolution-panel"
        modelEvolutionScrollPane.name = "agent-model-evolution-scroll-pane"
        modelEvolutionScrollPane.preferredSize = Dimension(JBUI.scale(600), JBUI.scale(120))

        historyList.name = "agent-history-list"
        historyScrollPane.name = "agent-history-scroll-pane"
        streamIndicator.name = "agent-stream-indicator"
        activeModelBadge.name = "agent-active-model-badge"

        outputSurface.name = "agent-output-splitter"
        centerSurface.name = "agent-center-splitter"
        topLevelSurface.name = "agent-top-level-splitter"
        answerScrollPane.verticalScrollBar.addAdjustmentListener {
            if (programmaticAnswerScroll) {
                programmaticAnswerScroll = false
                return@addAdjustmentListener
            }
            followAnswerBottom = isScrollBarNearBottom(answerScrollPane.verticalScrollBar)
        }
        bindSplitterPersistence(
            splitter = outputSurface,
            onChanged = { proportion ->
                layoutState = layoutState.copy(outputSplitterProportion = proportion)
                layoutPersistence.save(layoutState)
            },
        )
        bindSplitterPersistence(
            splitter = centerSurface,
            onChanged = { proportion ->
                layoutState = layoutState.copy(centerSplitterProportion = proportion)
                layoutPersistence.save(layoutState)
            },
        )

        statusPanel.text = buildString {
            appendLine("Mode: Agent")
            appendLine("Status: Idle")
            appendLine("Paste your function or engineering request, then press Start Agent.")
        }
        answerPanel.text = "No agent answer yet."
        diagnosticsPanel.text = "No diagnostics yet."
        modelEvolutionPanel.text = "Model evolution block is waiting for local model discovery."

        add(JBLabel("Agent"), BorderLayout.NORTH)
        outputSurface.apply {
            firstComponent = JPanel(BorderLayout(0, 8)).apply {
                add(JBLabel("Final answer"), BorderLayout.NORTH)
                add(answerScrollPane, BorderLayout.CENTER)
            }
            secondComponent = JPanel(BorderLayout(0, 8)).apply {
                add(JBLabel("Diagnostics"), BorderLayout.NORTH)
                add(diagnosticsScrollPane, BorderLayout.CENTER)
            }
        }
        val historySurface = JPanel(BorderLayout(0, 8)).apply {
            add(JBLabel("Run history"), BorderLayout.NORTH)
            add(historyScrollPane, BorderLayout.CENTER)
        }
        centerSurface.apply {
            firstComponent = outputSurface
            secondComponent = historySurface
        }
        val statusFooter = JPanel(BorderLayout(0, 8)).apply {
            name = "agent-status-footer"
            add(
                JPanel(GridLayout(1, 2, 8, 0)).apply {
                    add(streamIndicator)
                    add(activeModelBadge)
                },
                BorderLayout.NORTH,
            )
            add(statusScrollPane, BorderLayout.CENTER)
            add(controlBarPanel, BorderLayout.SOUTH)
        }
        val responseWorkspace = JPanel(BorderLayout(0, 8)).apply {
            name = "agent-response-workspace"
            add(
                JPanel(BorderLayout(0, 8)).apply {
                    add(JBLabel("Model evolution"), BorderLayout.NORTH)
                    add(modelEvolutionScrollPane, BorderLayout.CENTER)
                },
                BorderLayout.NORTH,
            )
            add(centerSurface, BorderLayout.CENTER)
            add(statusFooter, BorderLayout.SOUTH)
            minimumSize = Dimension(JBUI.scale(320), JBUI.scale(280))
        }
        val composerWorkspace = JPanel(BorderLayout()).apply {
            name = "agent-composer-workspace"
            add(composerPanel, BorderLayout.CENTER)
            minimumSize = Dimension(JBUI.scale(320), JBUI.scale(220))
        }
        topLevelSurface.apply {
            firstComponent = composerWorkspace
            secondComponent = responseWorkspace
        }

        add(
            JPanel(BorderLayout()).apply {
                add(topLevelSurface, BorderLayout.CENTER)
            },
            BorderLayout.CENTER,
        )
        SwingUtilities.invokeLater {
            outputSurface.proportion = layoutState.outputSplitterProportion
            centerSurface.proportion = layoutState.centerSplitterProportion
            topLevelSurface.proportion = DEFAULT_TOP_LEVEL_SPLITTER_PROPORTION
        }
    }

    fun update(snapshot: ExecutionSnapshot) {
        composerPanel.updateModelOptions(
            availableModels = snapshot.agentOutput.availableModels,
            requestedModel = snapshot.agentOutput.requestedModel,
            refreshInProgress = snapshot.agentOutput.refreshInProgress,
            discoveredModelsCount = snapshot.agentOutput.discoveredModelsCount,
            lastModelsRefreshAt = snapshot.agentOutput.lastModelsRefreshAt,
        )
        statusPanel.text = buildString {
            appendLine("Mode: Agent")
            appendLine("Status: ${snapshot.agentOutput.currentStatus}")
            appendLine("Task type: ${snapshot.taskType}")
            appendLine("Current stage: ${snapshot.stage}")
            appendLine("Prompt complexity: ${snapshot.promptComplexity}")
            appendLine("Partitions: ${snapshot.partitionCount}")
            appendLine("Current node: ${snapshot.currentNodeId}")
            appendLine("Reconciliation: ${snapshot.reconciliationStatus}")
            appendLine("Selected target: ${snapshot.selectedTarget}")
            appendLine("Selected model: ${snapshot.selectedModel}")
            appendLine("Requested model: ${snapshot.agentOutput.requestedModel}")
            appendLine("Evidence: ${snapshot.evidenceStatus}")
        }
        streamIndicator.text = if (snapshot.agentOutput.currentStatus == ExecutionStatus.STREAMING) {
            "Stream: Active"
        } else {
            "Stream: Idle"
        }
        activeModelBadge.text = "Active model: ${snapshot.selectedModel.takeIf { it.isNotBlank() && it != "unresolved" } ?: "unresolved"}"
        val visibleResponse = snapshot.agentOutput.currentResponse.ifBlank {
            if (snapshot.agentOutput.currentStatus == ExecutionStatus.COMPLETED) {
                snapshot.agentOutput.lastCompletedResponse
            } else {
                ""
            }
        }
        val renderedAnswer = visibleResponse.ifBlank {
            when (snapshot.agentOutput.currentStatus) {
                ExecutionStatus.RUNNING -> runningProgressMessage(snapshot)
                ExecutionStatus.STREAMING -> "Streaming output..."
                ExecutionStatus.PAUSED -> "Execution is paused."
                ExecutionStatus.STOPPED -> "Execution stopped."
                ExecutionStatus.FAILED -> snapshot.agentOutput.currentError ?: "Execution failed."
                ExecutionStatus.COMPLETED -> "Execution completed, but the model returned an empty response."
                else -> "No agent answer yet."
            }
        }
        val shouldAutoScroll = shouldAutoScrollAnswer(
            snapshot = snapshot,
            visibleResponse = visibleResponse,
            followAnswerBottom = followAnswerBottom,
        )
        answerPanel.text = renderedAnswer
        if (shouldAutoScroll) {
            scrollAnswerToBottom()
        }
        diagnosticsPanel.text = buildString {
            appendLine("Task type: ${snapshot.taskType}")
            appendLine("Stage: ${snapshot.stage}")
            appendLine("Prompt complexity: ${snapshot.promptComplexity}")
            appendLine("Partitions: ${snapshot.partitionCount}")
            appendLine("Current node: ${snapshot.currentNodeId}")
            appendLine("Reconciliation: ${snapshot.reconciliationStatus}")
            appendLine("Selected model: ${snapshot.selectedModel}")
            appendLine("Requested model: ${snapshot.agentOutput.requestedModel}")
            appendLine("Target: ${snapshot.selectedTarget}")
            appendLine("Evidence: ${snapshot.evidenceStatus}")
            appendLine("Route: ${snapshot.routeReason.ifBlank { "not-routed" }}")
            snapshot.agentOutput.currentError?.let { appendLine("Error: $it") }
            if (snapshot.trace.isNotEmpty()) {
                appendLine()
                appendLine("Recent trace:")
                snapshot.trace.takeLast(6).forEach { appendLine(formatTraceEvent(it.stage, it.nodeId, it.detail)) }
            }
        }
        modelEvolutionPanel.text = buildString {
            appendLine("Feature enabled: ${snapshot.modelEvolution.featureEnabled}")
            appendLine("Selected base model: ${snapshot.modelEvolution.selectedBaseModel}")
            appendLine("Base rationale: ${snapshot.modelEvolution.selectedBaseRationale}")
            appendLine("Product alias: ${snapshot.modelEvolution.productAlias}")
            appendLine("Active runtime: ${snapshot.modelEvolution.activeRuntimeReference}")
            appendLine("Fallback runtime: ${snapshot.modelEvolution.fallbackRuntimeReference}")
            appendLine("Version: ${snapshot.modelEvolution.currentVersion}")
            appendLine("Recommended path: ${formatEvolutionOption(snapshot.modelEvolution.recommendedOption)}")
            appendLine("First step: ${snapshot.modelEvolution.recommendedFirstPath}")
            appendLine("Dataset readiness: ${snapshot.modelEvolution.datasetReadiness}")
            appendLine("Curated candidates: ${snapshot.modelEvolution.datasetCandidateCount}")
            appendLine("Last quality score: ${snapshot.modelEvolution.lastQualityScore}")
            appendLine("Replacement: ${snapshot.modelEvolution.replacementStatus}")
            appendLine("Rollback: ${snapshot.modelEvolution.rollbackStatus}")
            appendLine("Export: ${snapshot.modelEvolution.exportStatus}")
        }
        historyModel.clear()
        snapshot.agentOutput.history.forEach { entry ->
            historyModel.addElement(
                "[${entry.status}] [${entry.selectedModel}] ${entry.promptPreview} -> ${entry.responsePreview.ifBlank { "No response yet" }}",
            )
        }
    }

    private fun scrollAnswerToBottom() {
        SwingUtilities.invokeLater {
            val verticalScrollBar = answerScrollPane.verticalScrollBar
            programmaticAnswerScroll = true
            answerPanel.caretPosition = answerPanel.document.length
            verticalScrollBar.value = verticalScrollBar.maximum
        }
    }
}

class TracePanel : JBTextArea() {

    init {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
    }

    fun update(snapshot: ExecutionSnapshot) {
        text = buildString {
            appendLine("Status: ${snapshot.status}")
            appendLine("Task type: ${snapshot.taskType}")
            appendLine("Stage: ${snapshot.stage}")
            appendLine("Prompt complexity: ${snapshot.promptComplexity}")
            appendLine("Partitions: ${snapshot.partitionCount}")
            appendLine("Current node: ${snapshot.currentNodeId}")
            appendLine("Reconciliation: ${snapshot.reconciliationStatus}")
            appendLine("Target: ${snapshot.selectedTarget}")
            appendLine("Model: ${snapshot.selectedModel}")
            appendLine("Evidence: ${snapshot.evidenceStatus}")
            appendLine()
            snapshot.trace.forEach { appendLine(formatTraceEvent(it.stage, it.nodeId, it.detail)) }
        }
    }
}

class RamPanel : JBTextArea() {

    init {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
    }

    fun update(snapshot: ExecutionSnapshot) {
        text = buildString {
            appendLine("Budget: ${snapshot.memorySnapshot.budgetMb} MB")
            appendLine("Active model estimate: ${snapshot.memorySnapshot.activeModelEstimateMb} MB")
            appendLine("Recommendation: ${snapshot.memorySnapshot.recommendedAction}")
        }
    }
}

class ArtifactPanel : JBTextArea() {

    init {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
    }

    fun update(snapshot: ExecutionSnapshot) {
        text = buildString {
            appendLine("Workspace: ${snapshot.workspacePath}")
            appendLine("Route reason: ${snapshot.routeReason}")
            appendLine("Model registry: ${snapshot.modelEvolution.registryRoot}")
            appendLine("Dataset export: ${snapshot.modelEvolution.datasetExportRoot}")
            appendLine("Dataset readiness: ${snapshot.modelEvolution.datasetReadiness}")
        }
    }
}

class WorkspaceTabsPanel(
    agentTabPanel: JComponent,
    tracePanel: JComponent,
    ramPanel: JComponent,
    artifactPanel: JComponent,
) : JTabbedPane() {

    init {
        addTab("Agent", agentTabPanel)
        addTab("Trace", tracePanel)
        addTab("RAM", ramPanel)
        addTab("Artifacts", artifactPanel)
    }
}

class ControlBarPanel(
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit,
) : JPanel(GridLayout(1, 4, 8, 0)) {

    private val pauseButton = JButton("Pause")
    private val resumeButton = JButton("Resume")
    private val stopButton = JButton("Stop")
    private val clearButton = JButton("Clear")

    init {
        pauseButton.addActionListener { onPause() }
        resumeButton.addActionListener { onResume() }
        stopButton.addActionListener { onStop() }
        clearButton.addActionListener { onClear() }

        add(pauseButton)
        add(resumeButton)
        add(stopButton)
        add(clearButton)
    }

    fun update(status: ExecutionStatus) {
        pauseButton.isEnabled = status == ExecutionStatus.RUNNING || status == ExecutionStatus.STREAMING
        resumeButton.isEnabled = status == ExecutionStatus.PAUSED
        stopButton.isEnabled = status == ExecutionStatus.RUNNING || status == ExecutionStatus.STREAMING || status == ExecutionStatus.PAUSED
        clearButton.isEnabled = status != ExecutionStatus.RUNNING && status != ExecutionStatus.STREAMING
    }
}

private const val DEFAULT_OUTPUT_SPLITTER_PROPORTION = 0.62f
private const val DEFAULT_CENTER_SPLITTER_PROPORTION = 0.7f
private const val DEFAULT_TOP_LEVEL_SPLITTER_PROPORTION = 0.34f
private const val SPLITTER_PROPORTION_PROPERTY = "proportion"
private const val AUTO_SCROLL_BOTTOM_THRESHOLD = 4

private fun bindSplitterPersistence(
    splitter: OnePixelSplitter,
    onChanged: (Float) -> Unit,
) {
    splitter.addPropertyChangeListener(SPLITTER_PROPORTION_PROPERTY) { event ->
        val proportion = event.newValue as? Float ?: return@addPropertyChangeListener
        onChanged(proportion)
    }
}

internal fun shouldAutoScrollAnswer(
    snapshot: ExecutionSnapshot,
    visibleResponse: String,
    followAnswerBottom: Boolean,
): Boolean {
    return snapshot.agentOutput.currentStatus == ExecutionStatus.STREAMING &&
        visibleResponse.isNotBlank() &&
        followAnswerBottom
}

internal fun isScrollBarNearBottom(
    scrollBar: JScrollBar,
    threshold: Int = AUTO_SCROLL_BOTTOM_THRESHOLD,
): Boolean {
    val distanceToBottom = scrollBar.maximum - (scrollBar.value + scrollBar.visibleAmount)
    return distanceToBottom <= threshold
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
    else -> "Agent run is in progress..."
}

private fun formatTraceEvent(stage: String, nodeId: String?, detail: String): String {
    return if (nodeId.isNullOrBlank()) {
        "[$stage] $detail"
    } else {
        "[$stage | $nodeId] $detail"
    }
}

private fun formatEvolutionOption(option: ModelEvolutionOption): String = when (option) {
    ModelEvolutionOption.PROMPT_CONTEXT_OPTIMIZATION -> "Option A"
    ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY -> "Option B"
    ModelEvolutionOption.LIGHTWEIGHT_ADAPTATION -> "Option C"
    ModelEvolutionOption.PRODUCT_DERIVATIVE -> "Option D"
    ModelEvolutionOption.HYBRID_RUNTIME -> "Option E"
}
