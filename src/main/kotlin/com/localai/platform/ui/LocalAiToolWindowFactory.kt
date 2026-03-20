package com.localai.platform.ui

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory
import com.localai.platform.util.LocalAiDevMode

class LocalAiToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        if (toolWindow.contentManager.contentCount > 0) {
            if (LocalAiDevMode.isEnabled()) {
                LOG.info("createToolWindowContent: skip duplicate (contentCount=${toolWindow.contentManager.contentCount}) project=${project.name}")
            }
            return
        }
        val panel = LocalAiToolWindowPanel(project)
        val content = ContentFactory.getInstance().createContent(panel, "", false)
        content.setDisposer(panel)
        toolWindow.contentManager.addContent(content)
        if (LocalAiDevMode.isEnabled()) {
            LOG.info("createToolWindowContent: added Local AI surface project=${project.name}")
        }
    }

    override fun shouldBeAvailable(project: Project): Boolean = true

    private companion object {
        private val LOG = Logger.getInstance(LocalAiToolWindowFactory::class.java)
    }
}
