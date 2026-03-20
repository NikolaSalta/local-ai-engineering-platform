package com.localai.platform.modelevolution

import kotlinx.serialization.Serializable

@Serializable
enum class ModelEvolutionOption {
    PROMPT_CONTEXT_OPTIMIZATION,
    RETRIEVAL_AUGMENTED_MEMORY,
    LIGHTWEIGHT_ADAPTATION,
    PRODUCT_DERIVATIVE,
    HYBRID_RUNTIME,
}

@Serializable
data class ProductModelConfig(
    val featureEnabled: Boolean = true,
    val preferredBaseModel: String = "qwen2.5-coder:7b",
    val baseAlias: String = "globalai-engineering-base",
    val defaultProductAlias: String = "globalai-default",
    val fallbackAlias: String = "globalai-engineering-base",
    val modelRegistryPath: String = "not-configured",
    val datasetExportPath: String = "not-configured",
    val selectedEvolutionOption: ModelEvolutionOption = ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY,
)

@Serializable
data class ModelVersionManifest(
    val modelId: String = "uninitialized",
    val alias: String = "unresolved",
    val baseModel: String = "unresolved",
    val version: String = "0.0.0",
    val stage: String = "base",
    val estimatedMemoryMb: Int = 0,
    val rationale: String = "No model selected yet",
)

@Serializable
data class TrainingRunManifest(
    val trainingRunId: String = "uninitialized",
    val sourceRunId: String = "unresolved",
    val taskType: String = "UNKNOWN",
    val selectedModel: String = "unresolved",
    val datasetVersion: String = "dataset-v1",
    val qualityScore: Int = 0,
    val included: Boolean = false,
    val exclusionReason: String? = null,
    val promptPreview: String = "",
    val responsePreview: String = "",
    val evidenceStatus: String = "not-started",
    val workspacePath: String = "not-created",
)

data class CandidateBaseModelOption(
    val modelName: String,
    val estimatedMemoryMb: Int,
    val rationale: String,
)

data class ModelEvolutionPlan(
    val recommendedOption: ModelEvolutionOption,
    val recommendedFirstPath: String,
    val optionSummary: String,
)

data class ModelReplacementState(
    val activeRuntimeReference: String,
    val fallbackRuntimeReference: String,
    val replacementStatus: String,
    val rollbackStatus: String,
)

data class ModelEvolutionSnapshot(
    val featureEnabled: Boolean = true,
    val selectedBaseModel: String = "unresolved",
    val selectedBaseRationale: String = "Base model not evaluated yet",
    val productAlias: String = "globalai-default",
    val activeRuntimeReference: String = "unresolved",
    val fallbackRuntimeReference: String = "globalai-engineering-base",
    val currentVersion: String = "0.0.0",
    val recommendedOption: ModelEvolutionOption = ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY,
    val recommendedFirstPath: String = "Option B after prompt/context optimization",
    val optionSummary: String = "Option A for immediate safety, Option B for first meaningful improvement.",
    val datasetCandidateCount: Int = 0,
    val lastDatasetVersion: String = "dataset-v1",
    val lastTrainingRunId: String? = null,
    val lastQualityScore: Int = 0,
    val datasetReadiness: String = "collecting-curated-runs",
    val replacementStatus: String = "base-model-only",
    val rollbackStatus: String = "rollback-not-required",
    val exportStatus: String = "layout-not-created",
    val registryRoot: String = "not-configured",
    val datasetExportRoot: String = "not-configured",
)
