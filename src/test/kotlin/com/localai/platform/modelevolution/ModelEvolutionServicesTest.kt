package com.localai.platform.modelevolution

import com.localai.platform.context.TaskType
import com.localai.platform.llm.OllamaModelInfo
import com.localai.platform.state.AgentOutputSnapshot
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModelEvolutionServicesTest {

    @Test
    fun `selects qwen 7b as preferred base model when available and within budget`() {
        val service = ModelSelectionService()

        val selected = service.selectPrimaryBaseModel(
            availableModels = listOf(
                OllamaModelInfo("qwen2.5-coder:7b"),
                OllamaModelInfo("deepseek-coder:6.7b"),
            ),
            config = ProductModelConfig(),
            memoryBudgetMb = 6000,
        )

        assertEquals("qwen2.5-coder:7b", selected.modelName)
        assertTrue(selected.rationale.contains("best engineering base model"))
    }

    @Test
    fun `dataset filter includes only completed sufficient runs`() {
        val filter = TrainingDataFilterService()

        val manifest = filter.buildTrainingRunManifest(
            snapshot = ExecutionSnapshot(
                status = ExecutionStatus.COMPLETED,
                taskType = TaskType.REPOSITORY_ANALYSIS,
                evidenceStatus = "sufficient",
                selectedModel = "qwen2.5-coder:7b",
                workspacePath = "/tmp/workspace",
                agentOutput = AgentOutputSnapshot(
                    currentRunId = "run-11",
                    currentStatus = ExecutionStatus.COMPLETED,
                    currentResponse = "Validated answer",
                    lastCompletedResponse = "Validated answer",
                ),
            ),
            promptPreview = "Analyze repository architecture",
        )

        assertTrue(manifest.included)
        assertEquals(100, manifest.qualityScore)
        assertEquals("run-11", manifest.sourceRunId)
    }

    @Test
    fun `dataset filter excludes failed or unsafe runs`() {
        val filter = TrainingDataFilterService()

        val manifest = filter.buildTrainingRunManifest(
            snapshot = ExecutionSnapshot(
                status = ExecutionStatus.FAILED,
                taskType = TaskType.SECURITY_REVIEW,
                evidenceStatus = "error",
                selectedModel = "qwen2.5-coder:7b",
                routeReason = "secret=abc123",
                agentOutput = AgentOutputSnapshot(
                    currentRunId = "run-12",
                    currentStatus = ExecutionStatus.FAILED,
                    currentResponse = "secret=abc123",
                ),
            ),
            promptPreview = "Review security",
        )

        assertFalse(manifest.included)
        assertTrue(manifest.exclusionReason!!.contains("completed"))
    }

    @Test
    fun `replacement state prefers product alias when available`() {
        val replacementService = ModelReplacementService()

        val state = replacementService.describeReplacementState(
            config = ProductModelConfig(
                defaultProductAlias = "globalai-default",
                fallbackAlias = "globalai-engineering-base",
            ),
            availableModelNames = listOf("globalai-default", "qwen2.5-coder:7b"),
            baseManifest = ModelVersionManifest(
                modelId = "qwen2.5-coder:7b",
                alias = "globalai-engineering-base",
                baseModel = "qwen2.5-coder:7b",
            ),
            defaultManifest = ModelVersionManifest(
                modelId = "qwen2.5-coder:7b",
                alias = "globalai-default",
                baseModel = "qwen2.5-coder:7b",
            ),
        )

        assertEquals("globalai-default", state.activeRuntimeReference)
        assertEquals("active-product-model", state.replacementStatus)
    }

    @Test
    fun `replacement service promotes candidate and rolls back to fallback alias`() {
        val replacementService = ModelReplacementService()
        val promoted = replacementService.promoteCandidate(
            config = ProductModelConfig(
                baseAlias = "globalai-engineering-base",
                defaultProductAlias = "globalai-default",
                fallbackAlias = "globalai-engineering-base",
            ),
            candidateAlias = "globalai-engineering-v1",
        )
        val rolledBack = replacementService.rollbackToFallback(promoted)

        assertEquals("globalai-engineering-v1", promoted.defaultProductAlias)
        assertEquals("globalai-default", promoted.fallbackAlias)
        assertEquals("globalai-default", rolledBack.defaultProductAlias)
    }

    @Test
    fun `export service writes model and dataset manifests`() {
        val tempRoot = Files.createTempDirectory("model-evolution-test")
        val service = ModelExportImportService()
        val config = ProductModelConfig(
            modelRegistryPath = tempRoot.resolve("registry").toString(),
            datasetExportPath = tempRoot.resolve("datasets").toString(),
        )

        service.exportModelManifests(
            config = config,
            baseManifest = ModelVersionManifest(
                modelId = "qwen2.5-coder:7b",
                alias = "globalai-engineering-base",
                baseModel = "qwen2.5-coder:7b",
                version = "1.0.0-base",
            ),
            defaultManifest = ModelVersionManifest(
                modelId = "qwen2.5-coder:7b",
                alias = "globalai-default",
                baseModel = "qwen2.5-coder:7b",
                version = "1.0.0",
            ),
        )
        service.exportTrainingRunManifest(
            config = config,
            manifest = TrainingRunManifest(
                trainingRunId = "training-run-1",
                sourceRunId = "run-1",
                taskType = "REPOSITORY_ANALYSIS",
                selectedModel = "qwen2.5-coder:7b",
                included = true,
                qualityScore = 95,
            ),
        )

        assertTrue(Files.exists(tempRoot.resolve("registry/manifests/base-model.json")))
        assertTrue(Files.exists(tempRoot.resolve("registry/versions/globalai-default.json")))
        assertTrue(Files.exists(tempRoot.resolve("datasets/manifests/training-run-1.json")))
    }
}
