package com.localai.platform.pipeline

import com.intellij.openapi.components.Service
import com.localai.platform.context.ExecutionPlan
import com.localai.platform.context.ExecutionGraph
import com.localai.platform.context.ExecutionNode
import com.localai.platform.context.ExecutionNodeKind
import com.localai.platform.context.ModelRequirement
import com.localai.platform.context.OutputExpectation
import com.localai.platform.context.PartitionRole
import com.localai.platform.context.PromptAnalysis
import com.localai.platform.context.PromptArchetype
import com.localai.platform.context.PromptComplexity
import com.localai.platform.context.PromptPartition
import com.localai.platform.context.RepositoryInvolvement
import com.localai.platform.context.TargetResolution
import com.localai.platform.context.TaskType

@Service(Service.Level.APP)
class TaskClassificationService {

    fun classify(prompt: String): TaskType {
        val primaryArchetype = detectArchetypes(prompt).firstOrNull() ?: return TaskType.UNKNOWN
        return mapArchetypeToTaskType(primaryArchetype)
    }

    fun detectArchetypes(prompt: String): List<PromptArchetype> {
        val normalized = prompt.lowercase()
        if (normalized.isBlank()) {
            return emptyList()
        }

        val scored = PromptArchetype.entries.map { archetype ->
            archetype to archetypeSignals(archetype).count { signal -> signal in normalized }
        }

        val ranked = scored.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<PromptArchetype, Int>> { it.second }.thenBy { it.first.ordinal })
            .map { it.first }

        return if (ranked.isNotEmpty()) ranked else listOf(PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS)
    }

    fun mapArchetypeToTaskType(archetype: PromptArchetype): TaskType = when (archetype) {
        PromptArchetype.FEATURE_IMPLEMENTATION,
        PromptArchetype.API_DESIGN,
        PromptArchetype.FULLSTACK_FEATURE,
        PromptArchetype.PATCH_PLANNING -> TaskType.FEATURE_IMPLEMENTATION
        PromptArchetype.SECURITY_REVIEW,
        PromptArchetype.WHITE_HAT_SECURITY,
        PromptArchetype.DATA_PRIVACY,
        PromptArchetype.SECRET_HANDLING,
        PromptArchetype.PLUGIN_PERMISSIONS,
        PromptArchetype.SUPPLY_CHAIN_DEPENDENCY,
        PromptArchetype.LOGGING_TRACE_SAFETY -> TaskType.SECURITY_REVIEW
        PromptArchetype.TEST_COVERAGE,
        PromptArchetype.MANUAL_QA_SCENARIO,
        PromptArchetype.CI_CD -> TaskType.QA_PLANNING
        PromptArchetype.INTELLIJ_PLUGIN,
        PromptArchetype.ARCHITECTURE_CODE_ALIGNMENT,
        PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS,
        PromptArchetype.CODE_REVIEW,
        PromptArchetype.DOCS_CODE_ALIGNMENT,
        PromptArchetype.TRACEABILITY_TIMELINE -> TaskType.ARCHITECTURE_REVIEW
        PromptArchetype.PLANNING_ROADMAP -> TaskType.PROJECT_OVERVIEW
        PromptArchetype.OLLAMA_INTEGRATION,
        PromptArchetype.MODEL_ROUTING,
        PromptArchetype.BUILD_AND_RUN_ANALYSIS,
        PromptArchetype.TEMPORARY_WORKSPACE,
        PromptArchetype.RAM_OPTIMIZATION,
        PromptArchetype.REPO_AWARE_VALIDATION,
        PromptArchetype.WORKSPACE_ISOLATION,
        PromptArchetype.BACKEND_SERVICE,
        PromptArchetype.FRONTEND_UI_UX -> TaskType.REPOSITORY_ANALYSIS
    }

    private fun archetypeSignals(archetype: PromptArchetype): List<String> = when (archetype) {
        PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS -> listOf("architecture", "modules", "runtime structure", "repository architecture")
        PromptArchetype.FEATURE_IMPLEMENTATION -> listOf("implement", "feature", "real code changes", "add ")
        PromptArchetype.CODE_REVIEW -> listOf("code review", "maintainability", "technical debt", "code quality")
        PromptArchetype.SECURITY_REVIEW -> listOf("security review", "security analysis", "auth", "authorization")
        PromptArchetype.TEST_COVERAGE -> listOf("test coverage", "coverage", "tests")
        PromptArchetype.MANUAL_QA_SCENARIO -> listOf("manual qa", "test plan", "validation scenarios")
        PromptArchetype.FRONTEND_UI_UX -> listOf("ui", "ux", "screen", "component")
        PromptArchetype.BACKEND_SERVICE -> listOf("backend", "service-layer", "business-logic", "api-layer")
        PromptArchetype.API_DESIGN -> listOf("endpoint", "dto", "handler", "contract")
        PromptArchetype.FULLSTACK_FEATURE -> listOf("fullstack", "frontend + backend", "frontend and backend")
        PromptArchetype.BUILD_AND_RUN_ANALYSIS -> listOf("build", "run", "start", "deploy")
        PromptArchetype.CI_CD -> listOf("ci/cd", "pipeline", "quality gates", "automation")
        PromptArchetype.PLANNING_ROADMAP -> listOf("plan", "roadmap", "milestone", "phases")
        PromptArchetype.INTELLIJ_PLUGIN -> listOf("intellij", "plugin", "tool window", "plugin.xml", "sandbox")
        PromptArchetype.TEMPORARY_WORKSPACE -> listOf("temporary workspace", "analytical workspace", "workspace")
        PromptArchetype.RAM_OPTIMIZATION -> listOf("ram", "memory", "low-memory")
        PromptArchetype.TRACEABILITY_TIMELINE -> listOf("trace", "timeline", "activity visualization", "traceability")
        PromptArchetype.OLLAMA_INTEGRATION -> listOf("ollama", "local model", "api/generate")
        PromptArchetype.MODEL_ROUTING -> listOf("model routing", "choose between local models", "route selection")
        PromptArchetype.DOCS_CODE_ALIGNMENT -> listOf("docs match code", "documentation", "docs-code alignment", "docs")
        PromptArchetype.ARCHITECTURE_CODE_ALIGNMENT -> listOf("architecture/code mismatch", "architecture alignment")
        PromptArchetype.REPO_AWARE_VALIDATION -> listOf("evidence", "repository-grounded", "validation bundle")
        PromptArchetype.PATCH_PLANNING -> listOf("patch", "migration plan", "change set")
        PromptArchetype.WORKSPACE_ISOLATION -> listOf("isolation", "task isolation", "project boundaries")
        PromptArchetype.SECRET_HANDLING -> listOf("secret", "token", "sensitive config", "credential")
        PromptArchetype.PLUGIN_PERMISSIONS -> listOf("permissions", "capability", "access boundaries")
        PromptArchetype.SUPPLY_CHAIN_DEPENDENCY -> listOf("dependency", "artifact", "trust chain", "package")
        PromptArchetype.LOGGING_TRACE_SAFETY -> listOf("logging", "logs", "trace safety", "diagnostic safety")
        PromptArchetype.DATA_PRIVACY -> listOf("privacy", "retention", "data categories", "local vs external")
        PromptArchetype.WHITE_HAT_SECURITY -> listOf("white-hat", "authorized security", "defensive security", "audit")
    }
}

@Service(Service.Level.APP)
class PromptAnalysisService(
    private val taskClassificationService: TaskClassificationService = TaskClassificationService(),
) {

    fun analyze(prompt: String): PromptAnalysis {
        val normalized = prompt.trim()
        val archetypes = taskClassificationService.detectArchetypes(normalized).take(6)
        val primaryArchetype = archetypes.firstOrNull() ?: PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS
        val taskType = taskClassificationService.mapArchetypeToTaskType(primaryArchetype)
        val secondaryArchetypes = archetypes.drop(1)
        val complexity = detectComplexity(normalized, archetypes)
        val outputExpectation = detectOutputExpectation(normalized)
        val repositoryInvolvement = detectRepositoryInvolvement(normalized, primaryArchetype, secondaryArchetypes)
        val partitions = buildPartitions(
            prompt = normalized,
            primaryArchetype = primaryArchetype,
            secondaryArchetypes = secondaryArchetypes,
            repositoryInvolvement = repositoryInvolvement,
        )
        val secondaryIntents = secondaryArchetypes.map { it.name.lowercase() }
        val evidence = linkedSetOf<String>().apply {
            add("target clarity")
            add("source roots or explicit absence")
            add("build/config visibility")
            if (repositoryInvolvement != RepositoryInvolvement.NONE) add("repository structure summary")
            if (taskType == TaskType.SECURITY_REVIEW) add("security-sensitive surfaces")
            if (PromptArchetype.DOCS_CODE_ALIGNMENT in archetypes) add("documentation surface map")
            if (PromptArchetype.TRACEABILITY_TIMELINE in archetypes) add("execution trace partitions")
            if (partitions.size > 1) add("prompt partitions reconciled")
        }.toList()
        return PromptAnalysis(
            originalPrompt = prompt,
            normalizedPrompt = normalized,
            taskType = taskType,
            primaryIntent = taskType.name.lowercase(),
            secondaryIntents = secondaryIntents,
            requiredEvidence = evidence,
            externalLookupRequired = normalized.contains("internet", ignoreCase = true),
            primaryArchetype = primaryArchetype,
            secondaryArchetypes = secondaryArchetypes,
            complexity = complexity,
            outputExpectation = outputExpectation,
            repositoryInvolvement = repositoryInvolvement,
            partitions = partitions,
        )
    }

    private fun detectComplexity(prompt: String, archetypes: List<PromptArchetype>): PromptComplexity {
        val enumeratedSteps = Regex("""(?m)^\s*(\d+[\).\-\:]|stage\s+\d+)""").findAll(prompt.lowercase()).count()
        return when {
            archetypes.size >= 4 || prompt.length > 1200 || enumeratedSteps >= 4 -> PromptComplexity.MULTI_STAGE
            archetypes.size >= 2 || prompt.length > 280 || enumeratedSteps >= 2 -> PromptComplexity.COMPOUND
            else -> PromptComplexity.SIMPLE
        }
    }

    private fun detectOutputExpectation(prompt: String): OutputExpectation {
        val normalized = prompt.lowercase()
        val asksForImplementation = listOf("implement", "add", "modify", "patch", "generate code").any { it in normalized }
        val asksForPlan = listOf("plan", "roadmap", "phases", "milestone").any { it in normalized }
        val asksForValidation = listOf("validate", "verify", "check", "review", "audit", "analyze").any { it in normalized }
        return when {
            asksForImplementation && (asksForPlan || asksForValidation) -> OutputExpectation.MIXED
            asksForImplementation -> OutputExpectation.IMPLEMENTATION_PATCH
            asksForPlan -> OutputExpectation.EXECUTION_PLAN
            asksForValidation -> OutputExpectation.VALIDATION_REPORT
            else -> OutputExpectation.ANALYSIS_REPORT
        }
    }

    private fun detectRepositoryInvolvement(
        prompt: String,
        primaryArchetype: PromptArchetype,
        secondaryArchetypes: List<PromptArchetype>,
    ): RepositoryInvolvement {
        val normalized = prompt.lowercase()
        val repositoryKeywords = listOf("repository", "repo", "project", "code", "module", "file", "path")
        val requiresRepository = primaryArchetype in setOf(
            PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS,
            PromptArchetype.FEATURE_IMPLEMENTATION,
            PromptArchetype.CODE_REVIEW,
            PromptArchetype.SECURITY_REVIEW,
            PromptArchetype.TEST_COVERAGE,
            PromptArchetype.DOCS_CODE_ALIGNMENT,
            PromptArchetype.ARCHITECTURE_CODE_ALIGNMENT,
            PromptArchetype.REPO_AWARE_VALIDATION,
            PromptArchetype.BUILD_AND_RUN_ANALYSIS,
            PromptArchetype.INTELLIJ_PLUGIN,
        ) || secondaryArchetypes.any {
            it in setOf(
                PromptArchetype.SECURITY_REVIEW,
                PromptArchetype.DOCS_CODE_ALIGNMENT,
                PromptArchetype.ARCHITECTURE_CODE_ALIGNMENT,
                PromptArchetype.TEST_COVERAGE,
            )
        }
        return when {
            requiresRepository -> RepositoryInvolvement.REQUIRED
            repositoryKeywords.any { it in normalized } -> RepositoryInvolvement.OPTIONAL
            else -> RepositoryInvolvement.NONE
        }
    }

    private fun buildPartitions(
        prompt: String,
        primaryArchetype: PromptArchetype,
        secondaryArchetypes: List<PromptArchetype>,
        repositoryInvolvement: RepositoryInvolvement,
    ): List<PromptPartition> {
        val partitions = mutableListOf<PromptPartition>()
        var index = 1

        val repositoryPartitionId = if (repositoryInvolvement != RepositoryInvolvement.NONE) {
            val partitionId = "P${index++}"
            partitions += PromptPartition(
                partitionId = partitionId,
                semanticLabel = "Repository context and structural scan",
                taskArchetype = primaryArchetype,
                targetScope = "repository",
                evidenceRequirement = listOf("target clarity", "source roots or explicit absence", "build/config visibility"),
                modelRequirement = ModelRequirement.NONE,
                roles = setOf(PartitionRole.SEQUENTIAL, PartitionRole.BLOCKING),
                dependsOn = emptyList(),
                produces = listOf("repository-manifest", "structure-summary"),
                requiresValidation = true,
            )
            partitionId
        } else {
            null
        }

        (listOf(primaryArchetype) + secondaryArchetypes)
            .distinct()
            .forEach { archetype ->
                val partitionId = "P${index++}"
                val dependsOn = buildList {
                    if (repositoryPartitionId != null && requiresRepositoryContext(archetype) && archetype != primaryArchetype) {
                        add(repositoryPartitionId)
                    }
                }
                partitions += PromptPartition(
                    partitionId = partitionId,
                    semanticLabel = partitionLabel(archetype),
                    taskArchetype = archetype,
                    targetScope = if (requiresRepositoryContext(archetype)) "repository" else "request",
                    evidenceRequirement = partitionEvidence(archetype),
                    modelRequirement = partitionModelRequirement(archetype, prompt),
                    roles = partitionRoles(archetype),
                    dependsOn = dependsOn,
                    produces = listOf("${archetype.name.lowercase()}-summary"),
                    requiresValidation = true,
                )
            }

        return partitions.distinctBy { it.semanticLabel }
    }

    private fun partitionLabel(archetype: PromptArchetype): String = when (archetype) {
        PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS -> "Repository architecture analysis"
        PromptArchetype.FEATURE_IMPLEMENTATION -> "Feature implementation planning"
        PromptArchetype.CODE_REVIEW -> "Code quality review"
        PromptArchetype.SECURITY_REVIEW -> "Security review"
        PromptArchetype.TEST_COVERAGE -> "Test coverage analysis"
        PromptArchetype.MANUAL_QA_SCENARIO -> "QA scenario planning"
        PromptArchetype.FRONTEND_UI_UX -> "Frontend and UX review"
        PromptArchetype.BACKEND_SERVICE -> "Backend service analysis"
        PromptArchetype.API_DESIGN -> "API design analysis"
        PromptArchetype.FULLSTACK_FEATURE -> "Fullstack feature analysis"
        PromptArchetype.BUILD_AND_RUN_ANALYSIS -> "Build and runtime analysis"
        PromptArchetype.CI_CD -> "CI/CD analysis"
        PromptArchetype.PLANNING_ROADMAP -> "Execution roadmap planning"
        PromptArchetype.INTELLIJ_PLUGIN -> "IntelliJ plugin integration review"
        PromptArchetype.TEMPORARY_WORKSPACE -> "Temporary workspace review"
        PromptArchetype.RAM_OPTIMIZATION -> "RAM and runtime optimization"
        PromptArchetype.TRACEABILITY_TIMELINE -> "Traceability and timeline review"
        PromptArchetype.OLLAMA_INTEGRATION -> "Ollama integration review"
        PromptArchetype.MODEL_ROUTING -> "Model routing review"
        PromptArchetype.DOCS_CODE_ALIGNMENT -> "Documentation and code alignment"
        PromptArchetype.ARCHITECTURE_CODE_ALIGNMENT -> "Architecture and code alignment"
        PromptArchetype.REPO_AWARE_VALIDATION -> "Repository-aware validation"
        PromptArchetype.PATCH_PLANNING -> "Patch planning"
        PromptArchetype.WORKSPACE_ISOLATION -> "Workspace isolation review"
        PromptArchetype.SECRET_HANDLING -> "Secret handling review"
        PromptArchetype.PLUGIN_PERMISSIONS -> "Plugin permission review"
        PromptArchetype.SUPPLY_CHAIN_DEPENDENCY -> "Supply chain review"
        PromptArchetype.LOGGING_TRACE_SAFETY -> "Logging and trace safety review"
        PromptArchetype.DATA_PRIVACY -> "Data privacy review"
        PromptArchetype.WHITE_HAT_SECURITY -> "Defensive white-hat security review"
    }

    private fun partitionEvidence(archetype: PromptArchetype): List<String> = when (archetype) {
        PromptArchetype.SECURITY_REVIEW,
        PromptArchetype.SECRET_HANDLING,
        PromptArchetype.DATA_PRIVACY,
        PromptArchetype.WHITE_HAT_SECURITY,
        PromptArchetype.PLUGIN_PERMISSIONS,
        PromptArchetype.LOGGING_TRACE_SAFETY -> listOf("security-sensitive surfaces")
        PromptArchetype.DOCS_CODE_ALIGNMENT -> listOf("documentation surface map")
        PromptArchetype.TRACEABILITY_TIMELINE -> listOf("execution trace partitions")
        else -> emptyList()
    }

    private fun partitionModelRequirement(archetype: PromptArchetype, prompt: String): ModelRequirement = when {
        archetype in setOf(
            PromptArchetype.FEATURE_IMPLEMENTATION,
            PromptArchetype.FULLSTACK_FEATURE,
            PromptArchetype.API_DESIGN,
            PromptArchetype.PATCH_PLANNING,
        ) -> ModelRequirement.SYNTHESIS
        "validate" in prompt.lowercase() || "review" in prompt.lowercase() -> ModelRequirement.VALIDATION
        else -> ModelRequirement.LIGHTWEIGHT_ANALYSIS
    }

    private fun partitionRoles(archetype: PromptArchetype): Set<PartitionRole> = when (archetype) {
        PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS,
        PromptArchetype.FEATURE_IMPLEMENTATION,
        PromptArchetype.INTELLIJ_PLUGIN,
        PromptArchetype.BUILD_AND_RUN_ANALYSIS -> setOf(PartitionRole.SEQUENTIAL, PartitionRole.BLOCKING)
        PromptArchetype.SECURITY_REVIEW,
        PromptArchetype.TEST_COVERAGE,
        PromptArchetype.MANUAL_QA_SCENARIO,
        PromptArchetype.CI_CD,
        PromptArchetype.RAM_OPTIMIZATION,
        PromptArchetype.DOCS_CODE_ALIGNMENT,
        PromptArchetype.ARCHITECTURE_CODE_ALIGNMENT,
        PromptArchetype.REPO_AWARE_VALIDATION,
        PromptArchetype.LOGGING_TRACE_SAFETY,
        PromptArchetype.DATA_PRIVACY,
        PromptArchetype.SECRET_HANDLING,
        PromptArchetype.SUPPLY_CHAIN_DEPENDENCY,
        PromptArchetype.PLUGIN_PERMISSIONS,
        PromptArchetype.WHITE_HAT_SECURITY -> setOf(PartitionRole.PARALLEL, PartitionRole.DEPENDENT)
        else -> setOf(PartitionRole.PARALLEL, PartitionRole.OPTIONAL)
    }

    private fun requiresRepositoryContext(archetype: PromptArchetype): Boolean = archetype in setOf(
        PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS,
        PromptArchetype.FEATURE_IMPLEMENTATION,
        PromptArchetype.CODE_REVIEW,
        PromptArchetype.SECURITY_REVIEW,
        PromptArchetype.TEST_COVERAGE,
        PromptArchetype.MANUAL_QA_SCENARIO,
        PromptArchetype.FRONTEND_UI_UX,
        PromptArchetype.BACKEND_SERVICE,
        PromptArchetype.API_DESIGN,
        PromptArchetype.FULLSTACK_FEATURE,
        PromptArchetype.BUILD_AND_RUN_ANALYSIS,
        PromptArchetype.CI_CD,
        PromptArchetype.INTELLIJ_PLUGIN,
        PromptArchetype.DOCS_CODE_ALIGNMENT,
        PromptArchetype.ARCHITECTURE_CODE_ALIGNMENT,
        PromptArchetype.REPO_AWARE_VALIDATION,
        PromptArchetype.WORKSPACE_ISOLATION,
        PromptArchetype.SECRET_HANDLING,
        PromptArchetype.PLUGIN_PERMISSIONS,
        PromptArchetype.SUPPLY_CHAIN_DEPENDENCY,
        PromptArchetype.LOGGING_TRACE_SAFETY,
        PromptArchetype.DATA_PRIVACY,
        PromptArchetype.WHITE_HAT_SECURITY,
    )
}

@Service(Service.Level.APP)
class ExecutionPlannerService {

    fun plan(analysis: PromptAnalysis, resolution: TargetResolution): ExecutionPlan {
        val graph = buildExecutionGraph(analysis, resolution)
        val phases = graph.nodes.map { it.label }

        return ExecutionPlan(
            taskType = analysis.taskType,
            strategy = buildStrategy(analysis),
            requiredEvidence = analysis.requiredEvidence,
            retrievalPhases = phases,
            executionGraph = graph,
            reconciliationRequired = analysis.partitions.size > 1,
        )
    }

    private fun buildStrategy(analysis: PromptAnalysis): String {
        return "Graph-driven local execution for ${analysis.taskType.name.lowercase()} with ${analysis.complexity.name.lowercase()} prompt decomposition"
    }

    private fun buildExecutionGraph(analysis: PromptAnalysis, resolution: TargetResolution): ExecutionGraph {
        val promptNode = ExecutionNode(
            nodeId = "prompt-recognition",
            label = "Prompt recognition",
            kind = ExecutionNodeKind.PROMPT_RECOGNITION,
            produces = listOf("prompt-analysis"),
        )
        val targetNode = ExecutionNode(
            nodeId = "target-resolution",
            label = "Target resolution",
            kind = ExecutionNodeKind.TARGET_RESOLUTION,
            dependsOn = listOf(promptNode.nodeId),
            blocking = true,
            produces = listOf("target-resolution"),
        )
        val workspaceNode = ExecutionNode(
            nodeId = "workspace-preparation",
            label = "Workspace preparation",
            kind = ExecutionNodeKind.WORKSPACE_PREPARATION,
            dependsOn = listOf(targetNode.nodeId),
            blocking = true,
            produces = listOf("workspace-session"),
        )
        val structuralScanNode = ExecutionNode(
            nodeId = "structural-scan",
            label = "Structural scan",
            kind = ExecutionNodeKind.STRUCTURAL_SCAN,
            dependsOn = listOf(workspaceNode.nodeId),
            blocking = resolution.primaryTarget?.path != null,
            produces = listOf("repository-manifest"),
        )

        val partitionNodes = analysis.partitions.map { partition ->
            val baseDependencies = mutableListOf(workspaceNode.nodeId)
            if (partition.targetScope == "repository") {
                baseDependencies += structuralScanNode.nodeId
            }
            baseDependencies += partition.dependsOn.map { dependencyId ->
                analysis.partitions.firstOrNull { it.partitionId == dependencyId }?.let { "partition-${it.partitionId}" }
                    ?: dependencyId
            }
            ExecutionNode(
                nodeId = "partition-${partition.partitionId}",
                label = partition.semanticLabel,
                kind = ExecutionNodeKind.PARTITION,
                partitionId = partition.partitionId,
                dependsOn = baseDependencies.distinct(),
                canRunInParallel = partition.canRunInParallel,
                blocking = partition.blocking,
                produces = partition.produces,
            )
        }

        val reconciliationNode = ExecutionNode(
            nodeId = "reconciliation",
            label = "Cross-task reconciliation",
            kind = ExecutionNodeKind.RECONCILIATION,
            dependsOn = partitionNodes.map { it.nodeId }.ifEmpty { listOf(structuralScanNode.nodeId) },
            blocking = true,
            produces = listOf("prompt-context-pack"),
        )
        val evidenceNode = ExecutionNode(
            nodeId = "evidence-validation",
            label = "Evidence validation",
            kind = ExecutionNodeKind.EVIDENCE_VALIDATION,
            dependsOn = listOf(reconciliationNode.nodeId),
            blocking = true,
            produces = listOf("evidence-status"),
        )
        val routingNode = ExecutionNode(
            nodeId = "model-routing",
            label = "Model routing",
            kind = ExecutionNodeKind.MODEL_ROUTING,
            dependsOn = listOf(evidenceNode.nodeId),
            produces = listOf("route-decision"),
        )
        val synthesisNode = ExecutionNode(
            nodeId = "final-synthesis",
            label = "Final synthesis",
            kind = ExecutionNodeKind.FINAL_SYNTHESIS,
            dependsOn = listOf(routingNode.nodeId),
            blocking = true,
            produces = listOf("agent-response"),
        )
        val traceNode = ExecutionNode(
            nodeId = "trace-publication",
            label = "Trace publication",
            kind = ExecutionNodeKind.TRACE_PUBLICATION,
            dependsOn = listOf(synthesisNode.nodeId),
            produces = listOf("trace-events"),
        )

        return ExecutionGraph(
            nodes = listOf(promptNode, targetNode, workspaceNode, structuralScanNode) + partitionNodes + listOf(
                reconciliationNode,
                evidenceNode,
                routingNode,
                synthesisNode,
                traceNode,
            ),
            reconciliationNodeId = reconciliationNode.nodeId,
            synthesisNodeId = synthesisNode.nodeId,
        )
    }
}
