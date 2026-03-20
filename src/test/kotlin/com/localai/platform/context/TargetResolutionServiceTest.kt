package com.localai.platform.context

import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TargetResolutionServiceTest {

    private val service = TargetResolutionService()

    @Test
    fun `uses explicit target when provided`() {
        val resolution = service.resolve("/host/project", "/external/repo")

        assertEquals(Paths.get("/host/project"), resolution.hostProject?.path)
        assertEquals(Paths.get("/external/repo"), resolution.primaryTarget?.path)
    }

    @Test
    fun `checks candidate path against resolved target`() {
        val resolution = service.resolve("/host/project", "/external/repo")

        assertTrue(service.isInsideResolvedTarget(resolution, Paths.get("/external/repo/src/App.kt")))
    }
}
