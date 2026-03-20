package com.localai.platform.context

import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import java.nio.file.Path
import java.nio.file.Paths

@Service(Service.Level.APP)
class TargetResolutionService {

    fun resolve(project: Project, explicitTargetPath: String? = null): TargetResolution {
        return resolve(project.basePath, explicitTargetPath)
    }

    fun resolve(hostProjectPath: String?, explicitTargetPath: String? = null): TargetResolution {
        val host = hostProjectPath?.let { TargetDescriptor("Host Project", Paths.get(it)) }
        val primaryPath = explicitTargetPath?.takeIf { it.isNotBlank() }?.let { Paths.get(it) } ?: host?.path
        val primary = primaryPath?.let { TargetDescriptor("Primary Target", it) }
        return TargetResolution(
            hostProject = host,
            primaryTarget = primary,
            additionalReferences = emptyList(),
        )
    }

    fun isInsideResolvedTarget(resolution: TargetResolution, candidate: Path): Boolean {
        val root = resolution.primaryTarget?.path ?: return false
        return candidate.normalize().startsWith(root.normalize())
    }
}
