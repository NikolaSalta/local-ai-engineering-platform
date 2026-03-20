package com.localai.platform.context

import java.nio.file.Path

enum class TaskType {
    REPOSITORY_ANALYSIS,
    PROJECT_OVERVIEW,
    ARCHITECTURE_REVIEW,
    SECURITY_REVIEW,
    QA_PLANNING,
    FEATURE_IMPLEMENTATION,
    UNKNOWN
}

enum class PromptComplexity {
    SIMPLE,
    COMPOUND,
    MULTI_STAGE,
}

enum class PromptArchetype {
    DEVELOPER_ARCHITECTURE_ANALYSIS,
    FEATURE_IMPLEMENTATION,
    CODE_REVIEW,
    SECURITY_REVIEW,
    TEST_COVERAGE,
    MANUAL_QA_SCENARIO,
    FRONTEND_UI_UX,
    BACKEND_SERVICE,
    API_DESIGN,
    FULLSTACK_FEATURE,
    BUILD_AND_RUN_ANALYSIS,
    CI_CD,
    PLANNING_ROADMAP,
    INTELLIJ_PLUGIN,
    TEMPORARY_WORKSPACE,
    RAM_OPTIMIZATION,
    TRACEABILITY_TIMELINE,
    OLLAMA_INTEGRATION,
    MODEL_ROUTING,
    DOCS_CODE_ALIGNMENT,
    ARCHITECTURE_CODE_ALIGNMENT,
    REPO_AWARE_VALIDATION,
    PATCH_PLANNING,
    WORKSPACE_ISOLATION,
    SECRET_HANDLING,
    PLUGIN_PERMISSIONS,
    SUPPLY_CHAIN_DEPENDENCY,
    LOGGING_TRACE_SAFETY,
    DATA_PRIVACY,
    WHITE_HAT_SECURITY,
}

enum class OutputExpectation {
    ANALYSIS_REPORT,
    IMPLEMENTATION_PATCH,
    VALIDATION_REPORT,
    EXECUTION_PLAN,
    MIXED,
}

enum class RepositoryInvolvement {
    NONE,
    OPTIONAL,
    REQUIRED,
}

enum class PartitionRole {
    SEQUENTIAL,
    PARALLEL,
    OPTIONAL,
    BLOCKING,
    DEPENDENT,
    VERIFICATION_ONLY,
}

enum class ModelRequirement {
    NONE,
    LIGHTWEIGHT_ANALYSIS,
    SYNTHESIS,
    VALIDATION,
}

enum class ExecutionNodeKind {
    PROMPT_RECOGNITION,
    TARGET_RESOLUTION,
    WORKSPACE_PREPARATION,
    STRUCTURAL_SCAN,
    PARTITION,
    RECONCILIATION,
    EVIDENCE_VALIDATION,
    MODEL_ROUTING,
    FINAL_SYNTHESIS,
    TRACE_PUBLICATION,
}

data class PromptPartition(
    val partitionId: String,
    val semanticLabel: String,
    val taskArchetype: PromptArchetype,
    val targetScope: String,
    val evidenceRequirement: List<String>,
    val modelRequirement: ModelRequirement,
    val roles: Set<PartitionRole>,
    val dependsOn: List<String>,
    val produces: List<String>,
    val requiresValidation: Boolean,
) {
    val canRunInParallel: Boolean = PartitionRole.PARALLEL in roles
    val blocking: Boolean = PartitionRole.BLOCKING in roles
}

data class ExecutionNode(
    val nodeId: String,
    val label: String,
    val kind: ExecutionNodeKind,
    val partitionId: String? = null,
    val dependsOn: List<String> = emptyList(),
    val canRunInParallel: Boolean = false,
    val blocking: Boolean = false,
    val produces: List<String> = emptyList(),
)

data class ExecutionGraph(
    val nodes: List<ExecutionNode>,
    val reconciliationNodeId: String,
    val synthesisNodeId: String,
)

data class PromptAnalysis(
    val originalPrompt: String,
    val normalizedPrompt: String,
    val taskType: TaskType,
    val primaryIntent: String,
    val secondaryIntents: List<String>,
    val requiredEvidence: List<String>,
    val externalLookupRequired: Boolean,
    val primaryArchetype: PromptArchetype,
    val secondaryArchetypes: List<PromptArchetype>,
    val complexity: PromptComplexity,
    val outputExpectation: OutputExpectation,
    val repositoryInvolvement: RepositoryInvolvement,
    val partitions: List<PromptPartition>,
)

data class TargetDescriptor(
    val label: String,
    val path: Path?,
)

data class TargetResolution(
    val hostProject: TargetDescriptor?,
    val primaryTarget: TargetDescriptor?,
    val additionalReferences: List<TargetDescriptor>,
)

data class ExecutionPlan(
    val taskType: TaskType,
    val strategy: String,
    val requiredEvidence: List<String>,
    val retrievalPhases: List<String>,
    val executionGraph: ExecutionGraph,
    val reconciliationRequired: Boolean,
)
