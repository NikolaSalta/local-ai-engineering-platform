package com.localai.platform.ui

import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.ui.panels.ComposerPanel
import com.localai.platform.ui.panels.ControlBarPanel
import com.localai.platform.ui.panels.GlobalAiShellPanel
import kotlin.test.Test
import kotlin.test.assertNotNull

class GlobalAiShellPanelTest {

    @Test
    fun `shell panel initializes split layout and renders idle snapshot`() {
        val composerPanel = ComposerPanel(
            onSubmit = { _, _, _ -> },
            onRefreshModels = {},
        )
        val controlBarPanel = ControlBarPanel({}, {}, {}, {})
        controlBarPanel.update(ExecutionStatus.IDLE)
        val shellPanel = GlobalAiShellPanel(composerPanel, controlBarPanel)

        shellPanel.renderSnapshot(ExecutionSnapshot())

        assertNotNull(shellPanel.components)
    }
}
