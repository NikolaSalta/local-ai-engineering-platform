package com.localai.platform.orchestration

import com.intellij.openapi.project.Project
import com.localai.platform.state.ExecutionSnapshot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class ExecutionTraceServiceTest {

    @Test
    fun `removeListener stops snapshot notifications`() {
        val project = mock<Project>()
        val service = ExecutionTraceService(project)
        var calls = 0
        val listener = object : ExecutionListener {
            override fun snapshotUpdated(snapshot: ExecutionSnapshot) {
                calls++
            }
        }

        service.addListener(listener)
        assertEquals(1, calls)

        service.publish(ExecutionSnapshot())
        assertEquals(2, calls)

        service.removeListener(listener)
        service.publish(ExecutionSnapshot())
        assertEquals(2, calls)
    }
}
