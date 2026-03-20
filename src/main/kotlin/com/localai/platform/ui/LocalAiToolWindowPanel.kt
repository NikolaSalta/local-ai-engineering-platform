package com.localai.platform.ui

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.util.ui.JBUI
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.orchestration.ExecutionListener
import com.localai.platform.orchestration.ExecutionTraceService
import com.localai.platform.orchestration.LocalAiOrchestratorService
import com.localai.platform.ui.panels.GlobalAiShellPanel
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.ui.panels.ComposerPanel
import com.localai.platform.ui.panels.ControlBarPanel
import com.localai.platform.util.LocalAiDevMode
import java.awt.BorderLayout
import javax.swing.JPanel

class LocalAiToolWindowPanel(private val project: Project) : JPanel(BorderLayout()), Disposable {

    private val orchestrator = project.getService(LocalAiOrchestratorService::class.java)
    private val traceService = project.getService(ExecutionTraceService::class.java)
    private val composerPanel = ComposerPanel(
        project = project,
        onSubmit = { prompt, target, requestedModel ->
            orchestrator.execute(prompt, target, requestedModel)
        },
        onRefreshModels = {
            orchestrator.refreshAvailableModels()
        },
    )
    private val controlBarPanel = ControlBarPanel(
        onPause = { orchestrator.pause() },
        onResume = { orchestrator.resume() },
        onStop = { orchestrator.stop() },
        onClear = { orchestrator.clear() },
    )
    private val globalAiShellPanel = GlobalAiShellPanel(composerPanel, controlBarPanel)
    @Volatile
    private var disposed = false

    private val listener = object : ExecutionListener {
        override fun snapshotUpdated(snapshot: ExecutionSnapshot) {
            ApplicationManager.getApplication().invokeLater {
                if (disposed) {
                    return@invokeLater
                }
                globalAiShellPanel.renderSnapshot(snapshot)
                controlBarPanel.update(snapshot.agentOutput.currentStatus)
            }
        }
    }

    init {
        border = JBUI.Borders.empty(8)
        controlBarPanel.update(ExecutionStatus.IDLE)

        add(globalAiShellPanel, BorderLayout.CENTER)

        traceService.addListener(listener)
        if (LocalAiDevMode.isEnabled()) {
            LOG.info("ExecutionListener attached project=${project.name}")
        }
        orchestrator.refreshAvailableModels()
    }

    override fun dispose() {
        if (disposed) {
            return
        }
        disposed = true
        traceService.removeListener(listener)
        if (LocalAiDevMode.isEnabled()) {
            LOG.info("LocalAiToolWindowPanel disposed; listener removed project=${project.name}")
        }
    }

    private companion object {
        private val LOG = Logger.getInstance(LocalAiToolWindowPanel::class.java)
    }
}
