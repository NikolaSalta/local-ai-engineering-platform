package com.localai.platform.retrieval

import com.intellij.openapi.components.Service
import java.nio.file.Path

@Service(Service.Level.APP)
class RetrievalCoordinator(
    private val repositoryScanService: RepositoryScanService = RepositoryScanService(),
) {

    fun buildInitialManifest(targetRoot: Path): RepositoryManifest {
        return repositoryScanService.scan(targetRoot)
    }
}
