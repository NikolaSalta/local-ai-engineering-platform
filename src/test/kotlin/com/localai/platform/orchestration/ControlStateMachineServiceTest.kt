package com.localai.platform.orchestration

import com.intellij.openapi.project.Project
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import com.localai.platform.state.ExecutionStatus

class ControlStateMachineServiceTest {

    private val service = ControlStateMachineService(mock<Project>())

    @Test
    fun `supports run pause resume clear lifecycle`() {
        assertEquals(ExecutionStatus.RUNNING, service.start())
        assertEquals(ExecutionStatus.PAUSED, service.pause())
        assertEquals(ExecutionStatus.RUNNING, service.resume())
        assertEquals(ExecutionStatus.STOPPED, service.stop())
        assertEquals(ExecutionStatus.IDLE, service.clear())
    }

    @Test
    fun `supports pause when streaming is active`() {
        service.start()
        assertEquals(ExecutionStatus.STREAMING, service.streaming())
        assertEquals(ExecutionStatus.PAUSED, service.pause())
    }
}
