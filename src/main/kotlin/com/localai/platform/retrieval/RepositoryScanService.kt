package com.localai.platform.retrieval

import com.intellij.openapi.components.Service
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isDirectory

data class RepositoryManifest(
    val rootPath: Path,
    val rootEntries: List<String>,
    val buildFiles: List<String>,
    val documentationFiles: List<String>,
    val sourceRoots: List<String>,
    val testRoots: List<String>,
)

@Service(Service.Level.APP)
class RepositoryScanService {

    fun scan(targetRoot: Path): RepositoryManifest {
        if (!targetRoot.exists() || !targetRoot.isDirectory()) {
            return RepositoryManifest(
                rootPath = targetRoot,
                rootEntries = emptyList(),
                buildFiles = emptyList(),
                documentationFiles = emptyList(),
                sourceRoots = emptyList(),
                testRoots = emptyList(),
            )
        }

        val rootEntries = Files.list(targetRoot).use { stream ->
            stream.map { it.fileName.toString() }
                .sorted()
                .toList()
        }

        val buildFiles = rootEntries.filter {
            it.startsWith("build.gradle") || it == "pom.xml" || it == "package.json" || it == "settings.gradle.kts"
        }

        val documentationFiles = rootEntries.filter {
            it.startsWith("README", ignoreCase = true) || it == "docs"
        }

        val sourceRoots = rootEntries.filter {
            it == "src" || it == "app" || it == "lib"
        }

        val testRoots = rootEntries.filter {
            it == "test" || it == "tests" || it == "src"
        }

        return RepositoryManifest(
            rootPath = targetRoot,
            rootEntries = rootEntries,
            buildFiles = buildFiles,
            documentationFiles = documentationFiles,
            sourceRoots = sourceRoots,
            testRoots = testRoots,
        )
    }
}
