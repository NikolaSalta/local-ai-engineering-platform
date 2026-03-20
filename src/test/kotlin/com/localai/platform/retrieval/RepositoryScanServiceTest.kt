package com.localai.platform.retrieval

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RepositoryScanServiceTest {

    @Test
    fun `detects build docs and source roots from target root`() {
        val root = Files.createTempDirectory("scan-target")
        Files.createFile(root.resolve("build.gradle.kts"))
        Files.createFile(root.resolve("README.md"))
        Files.createDirectories(root.resolve("src"))

        val manifest = RepositoryScanService().scan(root)

        assertTrue("build.gradle.kts" in manifest.buildFiles)
        assertTrue("README.md" in manifest.documentationFiles)
        assertTrue("src" in manifest.sourceRoots)
        assertEquals(root, manifest.rootPath)
    }
}
