package com.localai.platform.artifacts

import java.nio.file.Path

data class WorkspaceSession(
    val projectKey: String,
    val sessionId: String,
    val root: Path,
    val structureDir: Path,
    val summariesDir: Path,
    val evidenceDir: Path,
    val artifactsDir: Path,
    val traceDir: Path,
    val memoryDir: Path,
)
