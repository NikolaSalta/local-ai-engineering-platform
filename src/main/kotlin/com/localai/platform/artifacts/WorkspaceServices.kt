package com.localai.platform.artifacts

import com.intellij.openapi.application.PathManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.localai.platform.context.TargetResolution
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.Comparator

@Service(Service.Level.PROJECT)
class WorkspaceManagerService(private val project: Project) {

    fun createSession(resolution: TargetResolution, systemPathOverride: Path? = null): WorkspaceSession {
        val systemRoot = systemPathOverride ?: Paths.get(PathManager.getSystemPath())
        val baseProjectPath = resolution.hostProject?.path ?: Paths.get(project.basePath ?: systemRoot.toString())
        val projectKey = hashKey(baseProjectPath.toString())
        val sessionId = UUID.randomUUID().toString()
        val root = systemRoot
            .resolve("local-ai-platform")
            .resolve("workspaces")
            .resolve(projectKey)
            .resolve("sessions")
            .resolve(sessionId)

        val structureDir = root.resolve("structure")
        val summariesDir = root.resolve("summaries")
        val evidenceDir = root.resolve("evidence")
        val artifactsDir = root.resolve("artifacts")
        val traceDir = root.resolve("trace")
        val memoryDir = root.resolve("memory")

        listOf(root, structureDir, summariesDir, evidenceDir, artifactsDir, traceDir, memoryDir).forEach {
            Files.createDirectories(it)
        }

        Files.writeString(artifactsDir.resolve("target.txt"), resolution.primaryTarget?.path?.toString() ?: "unresolved")

        return WorkspaceSession(
            projectKey = projectKey,
            sessionId = sessionId,
            root = root,
            structureDir = structureDir,
            summariesDir = summariesDir,
            evidenceDir = evidenceDir,
            artifactsDir = artifactsDir,
            traceDir = traceDir,
            memoryDir = memoryDir,
        )
    }

    fun cleanupSession(session: WorkspaceSession) {
        if (Files.exists(session.root)) {
            deleteRecursively(session.root)
        }
    }

    fun purgeOldSessions(systemPathOverride: Path? = null, olderThanHours: Long = 24) {
        val workspaceRoot = (systemPathOverride ?: Paths.get(PathManager.getSystemPath()))
            .resolve("local-ai-platform")
            .resolve("workspaces")
        if (!Files.exists(workspaceRoot)) return

        val threshold = Instant.now().minus(olderThanHours, ChronoUnit.HOURS).toEpochMilli()
        Files.walk(workspaceRoot).use { stream ->
            stream.filter { Files.isDirectory(it) }
                .filter { it.fileName?.toString() != "workspaces" }
                .forEach { path ->
                    runCatching {
                        if (Files.getLastModifiedTime(path).toMillis() < threshold) {
                            deleteRecursively(path)
                        }
                    }
                }
        }
    }

    fun ensureUnderWorkspaceRoot(session: WorkspaceSession, candidate: Path): Boolean {
        return candidate.normalize().startsWith(session.root.normalize())
    }

    private fun hashKey(value: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(16)
    }

    private fun deleteRecursively(root: Path) {
        Files.walk(root).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
        }
    }
}

@Service(Service.Level.APP)
class ArtifactStoreService {

    fun writeArtifact(directory: Path, fileName: String, content: String): Path {
        val path = directory.resolve(fileName)
        Files.createDirectories(path.parent)
        Files.writeString(path, content)
        return path
    }
}
