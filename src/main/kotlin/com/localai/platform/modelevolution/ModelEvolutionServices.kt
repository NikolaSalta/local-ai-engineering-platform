package com.localai.platform.modelevolution

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.PathManager
import com.intellij.openapi.components.Service
import com.localai.platform.context.TaskType
import com.localai.platform.llm.OllamaModelInfo
import com.localai.platform.modelrouting.ModelRoutingService
import com.localai.platform.settings.PluginSettingsState
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Service(Service.Level.APP)
class ModelSelectionService(
    private val modelRoutingService: ModelRoutingService = ModelRoutingService(),
) {

    fun candidateBaseModels(availableModels: List<OllamaModelInfo>): List<CandidateBaseModelOption> {
        val availableNames = availableModels.map { it.name }.toSet()
        return listOf(
            "qwen2.5-coder:7b",
            "qwen2.5-coder:14b",
            "qwen-coder-local:latest",
            "deepseek-coder:6.7b",
            "deepseek-r1:8b",
        ).map { modelName ->
            val availability = if (modelName in availableNames) "available" else "not-discovered"
            CandidateBaseModelOption(
                modelName = modelName,
                estimatedMemoryMb = modelRoutingService.estimateMemoryMb(modelName),
                rationale = "$availability candidate for product model evolution",
            )
        }
    }

    fun selectPrimaryBaseModel(
        availableModels: List<OllamaModelInfo>,
        config: ProductModelConfig,
        memoryBudgetMb: Int,
    ): CandidateBaseModelOption {
        val availableNames = availableModels.map { it.name }
        val ordered = buildList {
            add(config.preferredBaseModel)
            addAll(
                listOf(
                    "qwen2.5-coder:7b",
                    "qwen2.5-coder:14b",
                    "qwen-coder-local:latest",
                    "deepseek-coder:6.7b",
                    "deepseek-r1:8b",
                ),
            )
        }.distinct()

        val budgetFit = ordered.firstOrNull { candidate ->
            candidate in availableNames && modelRoutingService.estimateMemoryMb(candidate) <= memoryBudgetMb
        }
        if (budgetFit != null) {
            return CandidateBaseModelOption(
                modelName = budgetFit,
                estimatedMemoryMb = modelRoutingService.estimateMemoryMb(budgetFit),
                rationale = "Selected $budgetFit as the best engineering base model within ${memoryBudgetMb}MB budget",
            )
        }

        val discoveredFallback = ordered.firstOrNull { it in availableNames }
        if (discoveredFallback != null) {
            return CandidateBaseModelOption(
                modelName = discoveredFallback,
                estimatedMemoryMb = modelRoutingService.estimateMemoryMb(discoveredFallback),
                rationale = "Selected $discoveredFallback as discovered fallback despite tighter RAM budget",
            )
        }

        return CandidateBaseModelOption(
            modelName = "unresolved",
            estimatedMemoryMb = 0,
            rationale = "No suitable local base model discovered yet",
        )
    }
}

@Service(Service.Level.APP)
class ProductModelAliasService {

    fun buildBaseManifest(
        baseModel: String,
        config: ProductModelConfig,
        estimatedMemoryMb: Int,
        rationale: String,
    ): ModelVersionManifest {
        return ModelVersionManifest(
            modelId = baseModel,
            alias = config.baseAlias,
            baseModel = baseModel,
            version = "1.0.0-base",
            stage = "stable-base",
            estimatedMemoryMb = estimatedMemoryMb,
            rationale = rationale,
        )
    }

    fun buildDefaultManifest(
        baseManifest: ModelVersionManifest,
        config: ProductModelConfig,
    ): ModelVersionManifest {
        return baseManifest.copy(
            alias = config.defaultProductAlias,
            version = "1.0.0",
            stage = "default-runtime",
        )
    }
}

@Service(Service.Level.APP)
class TrainingDataFilterService {

    companion object {
        const val MIN_QUALITY_SCORE = 80
    }

    fun buildTrainingRunManifest(
        snapshot: ExecutionSnapshot,
        promptPreview: String,
    ): TrainingRunManifest {
        val qualityScore = qualityScore(snapshot)
        val exclusionReason = exclusionReason(snapshot, qualityScore)
        return TrainingRunManifest(
            trainingRunId = "training-${snapshot.agentOutput.currentRunId ?: "unknown"}",
            sourceRunId = snapshot.agentOutput.currentRunId ?: "unknown",
            taskType = snapshot.taskType.name,
            selectedModel = snapshot.selectedModel,
            datasetVersion = "dataset-v1",
            qualityScore = qualityScore,
            included = exclusionReason == null,
            exclusionReason = exclusionReason,
            promptPreview = sanitizeText(promptPreview),
            responsePreview = sanitizeText(
                snapshot.agentOutput.lastCompletedResponse.ifBlank { snapshot.agentOutput.currentResponse }.take(400),
            ),
            evidenceStatus = snapshot.evidenceStatus,
            workspacePath = sanitizeText(snapshot.workspacePath),
        )
    }

    private fun qualityScore(snapshot: ExecutionSnapshot): Int {
        var score = 0
        if (snapshot.agentOutput.currentStatus == ExecutionStatus.COMPLETED) score += 40
        if (snapshot.evidenceStatus == "sufficient") score += 20
        if (snapshot.agentOutput.lastCompletedResponse.isNotBlank() || snapshot.agentOutput.currentResponse.isNotBlank()) score += 20
        if (snapshot.taskType != TaskType.UNKNOWN) score += 10
        if (snapshot.trace.none { it.stage == "failure" }) score += 10
        return score
    }

    private fun exclusionReason(snapshot: ExecutionSnapshot, qualityScore: Int): String? {
        if (snapshot.agentOutput.currentStatus != ExecutionStatus.COMPLETED) {
            return "Only completed runs can produce curated dataset candidates"
        }
        if (snapshot.evidenceStatus != "sufficient") {
            return "Only sufficient-evidence runs are eligible for dataset export"
        }
        val response = snapshot.agentOutput.lastCompletedResponse.ifBlank { snapshot.agentOutput.currentResponse }
        if (response.isBlank()) {
            return "Model response is empty"
        }
        if (containsSensitiveMarkers(response) || containsSensitiveMarkers(snapshot.routeReason)) {
            return "Sensitive markers detected in run output"
        }
        if (qualityScore < MIN_QUALITY_SCORE) {
            return "Quality score $qualityScore is below the ${MIN_QUALITY_SCORE} threshold"
        }
        return null
    }

    private fun containsSensitiveMarkers(text: String): Boolean {
        val lowered = text.lowercase()
        return listOf("token", "secret", "api_key", "apikey", "password").any { it in lowered }
    }

    private fun sanitizeText(text: String): String {
        if (text.isBlank()) return text
        return text
            .replace(Regex("/Users/[^\\s]+"), "[redacted-path]")
            .replace(Regex("(?i)(token|secret|api[_-]?key|password)\\s*[:=]\\s*\\S+"), "$1=[redacted]")
    }
}

@Service(Service.Level.APP)
class TrainingDatasetBuilderService(
    private val filterService: TrainingDataFilterService = TrainingDataFilterService(),
) {
    private val json = Json { prettyPrint = true }

    fun buildTrainingRunManifest(snapshot: ExecutionSnapshot, promptPreview: String): TrainingRunManifest {
        return filterService.buildTrainingRunManifest(snapshot, promptPreview)
    }

    fun serialize(manifest: TrainingRunManifest): String = json.encodeToString(manifest)
}

@Service(Service.Level.APP)
class ModelEvolutionPlannerService {

    fun plan(
        config: ProductModelConfig,
        baseModel: CandidateBaseModelOption,
    ): ModelEvolutionPlan {
        val recommended = when {
            baseModel.modelName == "unresolved" -> ModelEvolutionOption.PROMPT_CONTEXT_OPTIMIZATION
            baseModel.estimatedMemoryMb >= 9_500 -> ModelEvolutionOption.PROMPT_CONTEXT_OPTIMIZATION
            else -> config.selectedEvolutionOption
        }
        val firstPath = when (recommended) {
            ModelEvolutionOption.PROMPT_CONTEXT_OPTIMIZATION -> "Option A, then Option B after stable prompt packs and routing"
            ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY -> "Option B first, then pilot Option C on curated subsets"
            ModelEvolutionOption.LIGHTWEIGHT_ADAPTATION -> "Pilot Option C only after curated dataset governance is stable"
            ModelEvolutionOption.PRODUCT_DERIVATIVE -> "Start with Option B, then package a product derivative via Option D"
            ModelEvolutionOption.HYBRID_RUNTIME -> "Option B first, Option E after replacement/rollback controls are proven"
        }
        return ModelEvolutionPlan(
            recommendedOption = recommended,
            recommendedFirstPath = firstPath,
            optionSummary = "A=safest, B=best first improvement, C=heavier adaptation, D=product-specific derivative, E=best long-term runtime strategy",
        )
    }
}

@Service(Service.Level.APP)
class ModelReplacementService {

    fun promoteCandidate(config: ProductModelConfig, candidateAlias: String): ProductModelConfig {
        val normalizedCandidate = candidateAlias.ifBlank { config.defaultProductAlias }
        return config.copy(
            defaultProductAlias = normalizedCandidate,
            fallbackAlias = config.defaultProductAlias.ifBlank { config.baseAlias },
        )
    }

    fun rollbackToFallback(config: ProductModelConfig): ProductModelConfig {
        return config.copy(
            defaultProductAlias = config.fallbackAlias.ifBlank { config.baseAlias },
        )
    }

    fun describeReplacementState(
        config: ProductModelConfig,
        availableModelNames: List<String>,
        baseManifest: ModelVersionManifest,
        defaultManifest: ModelVersionManifest,
    ): ModelReplacementState {
        val activeRuntimeReference = when {
            defaultManifest.alias in availableModelNames -> defaultManifest.alias
            defaultManifest.baseModel in availableModelNames -> defaultManifest.baseModel
            else -> "unresolved"
        }
        val replacementStatus = when {
            defaultManifest.alias in availableModelNames -> "active-product-model"
            baseManifest.baseModel in availableModelNames -> "base-model-only"
            else -> "replacement-pending"
        }
        val rollbackStatus = if (config.fallbackAlias.isNotBlank()) {
            "ready-to-rollback-via-${config.fallbackAlias}"
        } else {
            "rollback-not-configured"
        }
        return ModelReplacementState(
            activeRuntimeReference = activeRuntimeReference,
            fallbackRuntimeReference = config.fallbackAlias,
            replacementStatus = replacementStatus,
            rollbackStatus = rollbackStatus,
        )
    }
}

@Service(Service.Level.APP)
class ModelExportImportService {
    private val json = Json { prettyPrint = true }

    fun ensureLayout(config: ProductModelConfig): Path {
        val registryRoot = Path.of(config.modelRegistryPath)
        Files.createDirectories(registryRoot.resolve("manifests"))
        Files.createDirectories(registryRoot.resolve("versions"))
        Files.createDirectories(Path.of(config.datasetExportPath).resolve("manifests"))
        return registryRoot
    }

    fun exportModelManifests(
        config: ProductModelConfig,
        baseManifest: ModelVersionManifest,
        defaultManifest: ModelVersionManifest,
    ) {
        val registryRoot = ensureLayout(config)
        Files.writeString(registryRoot.resolve("manifests").resolve("base-model.json"), json.encodeToString(baseManifest))
        Files.writeString(registryRoot.resolve("versions").resolve("${defaultManifest.alias}.json"), json.encodeToString(defaultManifest))
    }

    fun exportTrainingRunManifest(config: ProductModelConfig, manifest: TrainingRunManifest) {
        ensureLayout(config)
        val datasetRoot = Path.of(config.datasetExportPath).resolve("manifests")
        Files.createDirectories(datasetRoot)
        Files.writeString(datasetRoot.resolve("${manifest.trainingRunId}.json"), json.encodeToString(manifest))
    }
}

@Service(Service.Level.APP)
class LocalModelRegistryService {
    private val selectionService = ModelSelectionService()
    private val aliasService = ProductModelAliasService()
    private val plannerService = ModelEvolutionPlannerService()
    private val replacementService = ModelReplacementService()
    private val exportImportService = ModelExportImportService()
    private val routingService = ModelRoutingService()

    @Volatile
    private var snapshot: ModelEvolutionSnapshot = ModelEvolutionSnapshot()

    fun currentSnapshot(): ModelEvolutionSnapshot = snapshot

    fun refreshFromAvailableModels(
        availableModels: List<OllamaModelInfo>,
        memoryBudgetMb: Int,
    ): ModelEvolutionSnapshot {
        val config = currentConfig()
        val baseModel = selectionService.selectPrimaryBaseModel(availableModels, config, memoryBudgetMb)
        val plan = plannerService.plan(config, baseModel)
        val baseManifest = aliasService.buildBaseManifest(
            baseModel = baseModel.modelName,
            config = config,
            estimatedMemoryMb = baseModel.estimatedMemoryMb,
            rationale = baseModel.rationale,
        )
        val defaultManifest = aliasService.buildDefaultManifest(baseManifest, config)
        val replacementState = replacementService.describeReplacementState(
            config = config,
            availableModelNames = availableModels.map { it.name },
            baseManifest = baseManifest,
            defaultManifest = defaultManifest,
        )
        exportImportService.exportModelManifests(config, baseManifest, defaultManifest)
        snapshot = snapshot.copy(
            featureEnabled = config.featureEnabled,
            selectedBaseModel = baseModel.modelName,
            selectedBaseRationale = baseModel.rationale,
            productAlias = defaultManifest.alias,
            activeRuntimeReference = replacementState.activeRuntimeReference,
            fallbackRuntimeReference = replacementState.fallbackRuntimeReference,
            currentVersion = defaultManifest.version,
            recommendedOption = plan.recommendedOption,
            recommendedFirstPath = plan.recommendedFirstPath,
            optionSummary = plan.optionSummary,
            datasetReadiness = readinessLabel(snapshot.datasetCandidateCount),
            replacementStatus = replacementState.replacementStatus,
            rollbackStatus = replacementState.rollbackStatus,
            exportStatus = "manifests-exported",
            registryRoot = config.modelRegistryPath,
            datasetExportRoot = config.datasetExportPath,
        )
        return snapshot
    }

    fun registerTrainingRunManifest(manifest: TrainingRunManifest): ModelEvolutionSnapshot {
        val config = currentConfig()
        exportImportService.exportTrainingRunManifest(config, manifest)
        val nextCount = snapshot.datasetCandidateCount + if (manifest.included) 1 else 0
        snapshot = snapshot.copy(
            datasetCandidateCount = nextCount,
            lastDatasetVersion = manifest.datasetVersion,
            lastTrainingRunId = manifest.trainingRunId,
            lastQualityScore = manifest.qualityScore,
            datasetReadiness = readinessLabel(nextCount),
            exportStatus = "dataset-manifest-exported",
        )
        return snapshot
    }

    fun preferredRuntimeReference(): String? {
        return when {
            snapshot.replacementStatus == "active-product-model" && snapshot.activeRuntimeReference != "unresolved" -> snapshot.activeRuntimeReference
            snapshot.selectedBaseModel != "unresolved" -> snapshot.selectedBaseModel
            else -> null
        }
    }

    fun currentConfig(): ProductModelConfig {
        val state = ApplicationManager.getApplication()
            ?.getService(PluginSettingsState::class.java)
            ?.state
            ?: PluginSettingsState.State()
        return ProductModelConfig(
            featureEnabled = state.enableModelEvolutionBlock,
            preferredBaseModel = state.preferredBaseModel,
            baseAlias = state.baseProductModelAlias,
            defaultProductAlias = state.defaultProductModelAlias,
            fallbackAlias = state.fallbackProductModelAlias,
            modelRegistryPath = state.modelRegistryPath,
            datasetExportPath = state.datasetExportPath,
            selectedEvolutionOption = state.selectedEvolutionOption.toEvolutionOption(),
        )
    }

    private fun readinessLabel(candidateCount: Int): String {
        return when {
            candidateCount >= 10 -> "ready-for-adaptation"
            candidateCount >= 3 -> "curated-candidates-ready"
            else -> "collecting-curated-runs"
        }
    }
}

private fun String.toEvolutionOption(): ModelEvolutionOption {
    return runCatching { ModelEvolutionOption.valueOf(this) }
        .getOrDefault(ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY)
}

fun defaultModelRegistryPath(): String {
    return Path.of(PathManager.getSystemPath(), "local-ai-platform", "model-registry").toString()
}

fun defaultDatasetExportPath(): String {
    return Path.of(PathManager.getSystemPath(), "local-ai-platform", "model-datasets").toString()
}

fun currentManifestVersion(): String {
    return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd.HHmm"))
}
