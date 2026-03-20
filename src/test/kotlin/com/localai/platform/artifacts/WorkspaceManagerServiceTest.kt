package com.localai.platform.artifacts

import com.intellij.openapi.project.Project
import com.localai.platform.context.TargetResolution
import com.localai.platform.context.TargetDescriptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.nio.file.Files
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkspaceManagerServiceTest {

    @Test
    fun `creates isolated session under workspace root`() {
        val project = mock<Project>()
        whenever(project.basePath).thenReturn("/host/project")
        val service = WorkspaceManagerService(project)
        val tempRoot = Files.createTempDirectory("workspace-test")

        val session = service.createSession(
            TargetResolution(
                hostProject = TargetDescriptor("Host Project", tempRoot.resolve("host")),
                primaryTarget = TargetDescriptor("Primary Target", tempRoot.resolve("target")),
                additionalReferences = emptyList(),
            ),
            systemPathOverride = tempRoot,
        )

        assertTrue(session.root.exists())
        assertTrue(service.ensureUnderWorkspaceRoot(session, session.traceDir.resolve("event.log")))
        assertEquals(tempRoot.resolve("target").toString(), session.artifactsDir.resolve("target.txt").readText())
    }
}
