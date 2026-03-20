package com.localai.platform.orchestration

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.localai.platform.artifacts.ArtifactStoreService
import com.localai.platform.artifacts.WorkspaceSession
import com.localai.platform.artifacts.WorkspaceManagerService
import com.localai.platform.context.ExecutionGraph
import com.localai.platform.context.ExecutionNode
import com.localai.platform.context.ExecutionNodeKind
import com.localai.platform.context.PromptAnalysis
import com.localai.platform.context.PromptPartition
import com.localai.platform.context.TargetResolutionService
import com.localai.platform.evidence.AnswerGateDecision
import com.localai.platform.evidence.AnswerGateService
import com.localai.platform.evidence.EvidenceStatus
import com.localai.platform.evidence.EvidenceRegistryService
import com.localai.platform.llm.OllamaClient
import com.localai.platform.llm.OllamaDiscoveryService
import com.localai.platform.memory.MemoryBudgetService
import com.localai.platform.modelevolution.LocalModelRegistryService
import com.localai.platform.modelevolution.TrainingDatasetBuilderService
import com.localai.platform.modelrouting.ModelRoutingService
import com.localai.platform.modelrouting.RoutePhaseProfile
import com.localai.platform.pipeline.ExecutionPlannerService
import com.localai.platform.pipeline.PromptAnalysisService
import com.localai.platform.retrieval.RepositoryScanService
import com.localai.platform.state.AgentOutputSnapshot
import com.localai.platform.state.AgentRunSummary
import com.localai.platform.security.SecurityPolicyService
import com.localai.platform.state.ExecutionSnapshot
import com.localai.platform.state.ExecutionStatus
import com.localai.platform.state.TraceEvent
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.CancellationException
import java.util.concurrent.Callable
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.time.LocalTime
import java.time.format.DateTimeFormatter

interface ExecutionListener {
    fun snapshotUpdated(snapshot: ExecutionSnapshot)
}

@Service(Service.Level.PROJECT)
class ExecutionTraceService(private val project: Project) {

    private val listeners = CopyOnWriteArrayList<ExecutionListener>()
    private var snapshot: ExecutionSnapshot = ExecutionSnapshot()

    fun currentSnapshot(): ExecutionSnapshot = snapshot

    fun publish(snapshot: ExecutionSnapshot) {
        this.snapshot = snapshot
        listeners.forEach { it.snapshotUpdated(snapshot) }
    }

    fun addListener(listener: ExecutionListener) {
        listeners += listener
        listener.snapshotUpdated(snapshot)
    }

    fun removeListener(listener: ExecutionListener) {
        listeners -= listener
    }
}

@Service(Service.Level.PROJECT)
class ControlStateMachineService(private val project: Project) {

    private var status: ExecutionStatus = ExecutionStatus.IDLE

    fun status(): ExecutionStatus = status

    fun start(): ExecutionStatus {
        status = ExecutionStatus.RUNNING
        return status
    }

    fun pause(): ExecutionStatus {
        if (status == ExecutionStatus.RUNNING || status == ExecutionStatus.STREAMING) {
            status = ExecutionStatus.PAUSED
        }
        return status
    }

    fun streaming(): ExecutionStatus {
        if (status == ExecutionStatus.RUNNING || status == ExecutionStatus.PAUSED) {
            status = ExecutionStatus.STREAMING
        }
        return status
    }

    fun resume(): ExecutionStatus {
        if (status == ExecutionStatus.PAUSED) {
            status = ExecutionStatus.RUNNING
        }
        return status
    }

    fun stop(): ExecutionStatus {
        status = ExecutionStatus.STOPPED
        return status
    }

    fun complete(): ExecutionStatus {
        status = ExecutionStatus.COMPLETED
        return status
    }

    fun fail(): ExecutionStatus {
        status = ExecutionStatus.FAILED
        return status
    }

    fun clear(): ExecutionStatus {
        status = ExecutionStatus.IDLE
        return status
    }
}

@Service(Service.Level.PROJECT)
class LocalAiOrchestratorService(
    private val project: Project,
) {

    private val application
        get() = ApplicationManager.getApplication()

    private val promptAnalysisService
        get() = application.getService(PromptAnalysisService::class.java)
    private val targetResolutionService
        get() = application.getService(TargetResolutionService::class.java)
    private val executionPlannerService
        get() = application.getService(ExecutionPlannerService::class.java)
    private val artifactStoreService
        get() = application.getService(ArtifactStoreService::class.java)
    private val evidenceRegistryService
        get() = application.getService(EvidenceRegistryService::class.java)
    private val answerGateService
        get() = application.getService(AnswerGateService::class.java)
    private val ollamaDiscoveryService
        get() = application.getService(OllamaDiscoveryService::class.java)
    private val ollamaClient
        get() = application.getService(OllamaClient::class.java)
    private val modelRoutingService
        get() = application.getService(ModelRoutingService::class.java)
    private val memoryBudgetService
        get() = application.getService(MemoryBudgetService::class.java)
    private val repositoryScanService
        get() = application.getService(RepositoryScanService::class.java)
    private val securityPolicyService
        get() = application.getService(SecurityPolicyService::class.java)
    private val localModelRegistryService
        get() = application.getService(LocalModelRegistryService::class.java)
    private val trainingDatasetBuilderService
        get() = application.getService(TrainingDatasetBuilderService::class.java)
    private val workspaceManagerService
        get() = project.getService(WorkspaceManagerService::class.java)
    private val executionTraceService
        get() = project.getService(ExecutionTraceService::class.java)
    private val controlStateMachineService
        get() = project.getService(ControlStateMachineService::class.java)

    private var lastWorkspaceRoot: String? = null
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "local-ai-orchestrator").apply { isDaemon = true }
    }
    private val executionVersion = AtomicLong(0)
    private val pauseMonitor = Object()
    private val refreshInProgress = AtomicBoolean(false)
    private val refreshTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    @Volatile
    private var stopRequested = false
    @Volatile
    private var activeFuture: Future<*>? = null

    fun execute(prompt: String, explicitTargetPath: String? = null, requestedModel: String = "Auto") {
        val normalizedPrompt = prompt.trim()
        val normalizedRequestedModel = requestedModel.ifBlank { "Auto" }
        if (normalizedPrompt.isBlank()) {
            val current = executionTraceService.currentSnapshot()
            executionTraceService.publish(
                current.copy(
                    status = ExecutionStatus.FAILED,
                    stage = "invalid-input",
                    routeReason = "Agent input cannot be empty",
                    agentOutput = current.agentOutput.copy(
                        currentStatus = ExecutionStatus.FAILED,
                        currentError = "Agent input cannot be empty",
                        requestedModel = normalizedRequestedModel,
                    ),
                ),
            )
            return
        }

        val executionId = executionVersion.incrementAndGet()
        val runId = "run-$executionId"
        val promptPreview = preview(normalizedPrompt)

        stopRequested = false
        synchronized(pauseMonitor) {
            pauseMonitor.notifyAll()
        }
        activeFuture?.cancel(true)

        val queuedSnapshot = updateAgentRun(
            executionTraceService.currentSnapshot().copy(
                status = controlStateMachineService.start(),
                stage = "queued",
                routeReason = "",
                evidenceStatus = "not-started",
            ),
            runId = runId,
            promptPreview = promptPreview,
            status = ExecutionStatus.RUNNING,
            response = "",
            error = null,
            requestedModel = normalizedRequestedModel,
        )
        publishIfActive(executionId, queuedSnapshot)
        activeFuture = executor.submit {
            runExecution(
                executionId = executionId,
                runId = runId,
                prompt = normalizedPrompt,
                promptPreview = promptPreview,
                explicitTargetPath = explicitTargetPath,
                requestedModel = normalizedRequestedModel,
            )
        }
    }

    fun refreshAvailableModels() {
        val current = executionTraceService.currentSnapshot()
        if (!refreshInProgress.compareAndSet(false, true)) {
            return
        }

        executionTraceService.publish(
            current.copy(
                agentOutput = current.agentOutput.copy(
                    refreshInProgress = true,
                ),
            ),
        )

        executor.submit {
            try {
                val discoveredModelInfos = ollamaDiscoveryService.discoverModels()
                val discoveredModels = discoveredModelInfos.map { it.name }.distinct()
                val models = listOf("Auto") + discoveredModels
                val modelEvolutionSnapshot = localModelRegistryService.refreshFromAvailableModels(
                    availableModels = discoveredModelInfos,
                    memoryBudgetMb = memoryBudgetService.configuredBudgetMb(),
                )
                val currentSnapshot = executionTraceService.currentSnapshot()
                executionTraceService.publish(
                    mergeModelRefreshSnapshot(
                        snapshot = currentSnapshot,
                        models = models,
                        discoveredModelsCount = discoveredModels.size,
                        lastRefreshAt = LocalTime.now().format(refreshTimeFormatter),
                        modelEvolutionSnapshot = modelEvolutionSnapshot,
                    ),
                )
            } catch (_: Exception) {
                val currentSnapshot = executionTraceService.currentSnapshot()
                executionTraceService.publish(
                    currentSnapshot.copy(
                        agentOutput = currentSnapshot.agentOutput.copy(
                            refreshInProgress = false,
                        ),
                    ),
                )
            } finally {
                refreshInProgress.set(false)
            }
        }
    }

    fun pause() {
        val current = executionTraceService.currentSnapshot()
        val updated = updateAgentRun(
            current.copy(status = controlStateMachineService.pause()),
            runId = current.agentOutput.currentRunId ?: "paused-run",
            promptPreview = current.agentOutput.history.firstOrNull()?.promptPreview ?: "",
            status = ExecutionStatus.PAUSED,
            response = current.agentOutput.currentResponse,
            error = current.agentOutput.currentError,
            requestedModel = current.agentOutput.requestedModel,
        )
        executionTraceService.publish(updated)
    }

    fun resume() {
        val current = executionTraceService.currentSnapshot()
        synchronized(pauseMonitor) {
            pauseMonitor.notifyAll()
        }
        val resumedStatus = if (current.agentOutput.currentResponse.isNotBlank()) ExecutionStatus.STREAMING else ExecutionStatus.RUNNING
        val updated = updateAgentRun(
            current.copy(status = controlStateMachineService.resume()),
            runId = current.agentOutput.currentRunId ?: "resumed-run",
            promptPreview = current.agentOutput.history.firstOrNull()?.promptPreview ?: "",
            status = resumedStatus,
            response = current.agentOutput.currentResponse,
            error = current.agentOutput.currentError,
            requestedModel = current.agentOutput.requestedModel,
        )
        executionTraceService.publish(updated)
    }

    fun stop() {
        stopRequested = true
        activeFuture?.cancel(true)
        synchronized(pauseMonitor) {
            pauseMonitor.notifyAll()
        }
        val current = executionTraceService.currentSnapshot()
        val updated = updateAgentRun(
            current.copy(status = controlStateMachineService.stop(), stage = "stopped"),
            runId = current.agentOutput.currentRunId ?: "stopped-run",
            promptPreview = current.agentOutput.history.firstOrNull()?.promptPreview ?: "",
            status = ExecutionStatus.STOPPED,
            response = current.agentOutput.currentResponse,
            error = current.agentOutput.currentError,
            requestedModel = current.agentOutput.requestedModel,
        )
        executionTraceService.publish(updated)
    }

    fun clear() {
        executionVersion.incrementAndGet()
        stopRequested = true
        activeFuture?.cancel(true)
        synchronized(pauseMonitor) {
            pauseMonitor.notifyAll()
        }
        val current = executionTraceService.currentSnapshot()
        executionTraceService.publish(
            current.copy(
                status = controlStateMachineService.clear(),
                stage = "idle",
                promptComplexity = com.localai.platform.context.PromptComplexity.SIMPLE,
                partitionCount = 0,
                currentNodeId = "not-started",
                reconciliationStatus = "not-started",
                selectedModel = "unresolved",
                selectedTarget = "unresolved",
                workspacePath = "cleared",
                evidenceStatus = "not-started",
                routeReason = "",
                trace = emptyList(),
                agentOutput = AgentOutputSnapshot(
                    availableModels = current.agentOutput.availableModels,
                    requestedModel = current.agentOutput.requestedModel,
                    refreshInProgress = false,
                    discoveredModelsCount = current.agentOutput.discoveredModelsCount,
                    lastModelsRefreshAt = current.agentOutput.lastModelsRefreshAt,
                    lastCompletedResponse = "",
                ),
                modelEvolution = current.modelEvolution,
            ),
        )
    }

    private fun runExecution(
        executionId: Long,
        runId: String,
        prompt: String,
        promptPreview: String,
        explicitTargetPath: String?,
        requestedModel: String,
    ) {
        var snapshot = executionTraceService.currentSnapshot()
        val trace = mutableListOf<TraceEvent>()

        try {
            val analysis = promptAnalysisService.analyze(prompt)
            trace += TraceEvent(
                "prompt-recognized",
                "Primary archetype: ${analysis.primaryArchetype}, task type: ${analysis.taskType}",
                "prompt-recognition",
            )
            trace += TraceEvent(
                "prompt-complexity",
                "Complexity: ${analysis.complexity}, output: ${analysis.outputExpectation}",
                "prompt-recognition",
            )
            trace += TraceEvent(
                "partitions-created",
                "Created ${analysis.partitions.size} partitions",
                "prompt-recognition",
            )
            snapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = snapshot.copy(
                    status = ExecutionStatus.RUNNING,
                    taskType = analysis.taskType,
                    stage = "prompt-recognition",
                    promptComplexity = analysis.complexity,
                    partitionCount = analysis.partitions.size,
                    currentNodeId = "prompt-recognition",
                    reconciliationStatus = "not-started",
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.RUNNING,
                response = "",
                error = null,
                requestedModel = requestedModel,
            )

            val resolution = targetResolutionService.resolve(project, explicitTargetPath)
            trace += TraceEvent(
                "target-resolution",
                "Primary target: ${resolution.primaryTarget?.path ?: "unresolved"}",
                "target-resolution",
            )
            snapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = snapshot.copy(
                    status = ExecutionStatus.RUNNING,
                    stage = "target-resolution",
                    currentNodeId = "target-resolution",
                    selectedTarget = resolution.primaryTarget?.path?.toString() ?: "unresolved",
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.RUNNING,
                response = "",
                error = null,
                requestedModel = requestedModel,
            )

            val plan = executionPlannerService.plan(analysis, resolution)
            trace += TraceEvent("execution-planning", plan.strategy, "execution-planning")
            trace += TraceEvent(
                "execution-graph-built",
                "Graph nodes: ${plan.executionGraph.nodes.size}, reconciliation required: ${plan.reconciliationRequired}",
                "execution-planning",
            )
            snapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = snapshot.copy(
                    status = ExecutionStatus.RUNNING,
                    stage = "execution-planning",
                    currentNodeId = "execution-planning",
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.RUNNING,
                response = "",
                error = null,
                requestedModel = requestedModel,
            )

            val workspace = workspaceManagerService.createSession(resolution)
            lastWorkspaceRoot = workspace.root.toString()
            trace += TraceEvent(
                "workspace-preparation",
                securityPolicyService.sanitizeTraceDetail(workspace.root.toString()),
                "workspace-preparation",
            )
            snapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = snapshot.copy(
                    status = ExecutionStatus.RUNNING,
                    stage = "workspace-preparation",
                    currentNodeId = "workspace-preparation",
                    selectedTarget = resolution.primaryTarget?.path?.toString() ?: "unresolved",
                    workspacePath = workspace.root.toString(),
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.RUNNING,
                response = "",
                error = null,
                requestedModel = requestedModel,
            )

            artifactStoreService.writeArtifact(
                workspace.structureDir,
                "execution-plan.txt",
                buildExecutionPlanArtifact(analysis, plan),
            )

            var evidence = evidenceRegistryService.initialize(plan.requiredEvidence)
            evidence = evidenceRegistryService.satisfy(evidence, "target clarity", "Resolved ${resolution.primaryTarget?.path}")
            if (resolution.primaryTarget?.path != null) {
                evidence = evidenceRegistryService.satisfy(evidence, "source roots or explicit absence", "Primary target path available")
            }
            resolution.primaryTarget?.path?.let { targetPath ->
                val manifest = repositoryScanService.scan(targetPath)
                artifactStoreService.writeArtifact(
                    workspace.structureDir,
                    "repository-manifest.txt",
                    buildString {
                        appendLine("root=${manifest.rootPath}")
                        appendLine("entries=${manifest.rootEntries.joinToString()}")
                        appendLine("buildFiles=${manifest.buildFiles.joinToString()}")
                        appendLine("docs=${manifest.documentationFiles.joinToString()}")
                        appendLine("sourceRoots=${manifest.sourceRoots.joinToString()}")
                        appendLine("testRoots=${manifest.testRoots.joinToString()}")
                    },
                )
                trace += TraceEvent("structural-scan", "Found ${manifest.rootEntries.size} root entries", "structural-scan")
                evidence = evidenceRegistryService.satisfy(
                    evidence,
                    "repository structure summary",
                    "Root entries: ${manifest.rootEntries.size}; source roots: ${manifest.sourceRoots.joinToString().ifBlank { "none" }}",
                )
                if (manifest.buildFiles.isNotEmpty() || manifest.documentationFiles.isNotEmpty()) {
                    evidence = evidenceRegistryService.satisfy(
                        evidence,
                        "build/config visibility",
                        "Build files: ${manifest.buildFiles.joinToString().ifBlank { "none" }}; docs: ${manifest.documentationFiles.joinToString().ifBlank { "none" }}",
                    )
                }
            }

            trace += TraceEvent(
                "partition-graph-ready",
                "Prepared ${analysis.partitions.size} partitions for execution",
                firstPartitionNodeId(plan.executionGraph),
            )
            snapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = snapshot.copy(
                    status = ExecutionStatus.RUNNING,
                    taskType = analysis.taskType,
                    stage = "partition-graph-ready",
                    promptComplexity = analysis.complexity,
                    partitionCount = analysis.partitions.size,
                    currentNodeId = firstPartitionNodeId(plan.executionGraph),
                    reconciliationStatus = "pending",
                    selectedTarget = resolution.primaryTarget?.path?.toString() ?: "unresolved",
                    workspacePath = workspace.root.toString(),
                    evidenceStatus = if (evidence.isSufficient) "sufficient" else "partial",
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.RUNNING,
                response = "",
                error = null,
                requestedModel = requestedModel,
            )

            val graphResult = executePartitionGraph(
                executionId = executionId,
                snapshot = snapshot,
                runId = runId,
                promptPreview = promptPreview,
                analysis = analysis,
                graph = plan.executionGraph,
                resolution = resolution.primaryTarget?.path?.toString(),
                workspace = workspace,
                trace = trace,
                evidence = evidence,
            )
            evidence = graphResult.evidence
            trace.clear()
            trace += graphResult.trace
            snapshot = graphResult.snapshot

            if (graphResult.blockingFailure != null) {
                val blockingMessage = "Execution blocked: ${graphResult.blockingFailure}"
                snapshot = publishExecutionSnapshot(
                    executionId = executionId,
                    snapshot = snapshot.copy(
                        status = controlStateMachineService.pause(),
                        stage = "branch-blocked",
                        currentNodeId = plan.executionGraph.reconciliationNodeId,
                        reconciliationStatus = "blocked",
                        evidenceStatus = "blocked: ${graphResult.blockingFailure}",
                        trace = trace.toList(),
                    ),
                    runId = runId,
                    promptPreview = promptPreview,
                    status = ExecutionStatus.PAUSED,
                    response = blockingMessage,
                    error = null,
                    requestedModel = requestedModel,
                )
                return
            }

            val models = ollamaDiscoveryService.discoverModels()
            val availableModelNames = listOf("Auto") + models.map { it.name }
            val refreshedModelEvolution = localModelRegistryService.refreshFromAvailableModels(
                availableModels = models,
                memoryBudgetMb = memoryBudgetService.configuredBudgetMb(),
            )
            val preferredRuntimeModel = localModelRegistryService.preferredRuntimeReference()
            val effectiveRequestedModel = requestedModel.takeIf { it in availableModelNames } ?: "Auto"
            val interpretationRoute = modelRoutingService.route(
                taskType = analysis.taskType,
                availableModels = models,
                phaseProfile = RoutePhaseProfile.INTERPRETATION,
                preferredRuntimeModel = preferredRuntimeModel,
            )
            val validationRoute = modelRoutingService.route(
                taskType = analysis.taskType,
                availableModels = models,
                phaseProfile = RoutePhaseProfile.VALIDATION,
                preferredRuntimeModel = preferredRuntimeModel,
            )
            val synthesisRoute = if (effectiveRequestedModel != "Auto") {
                com.localai.platform.modelrouting.ModelRoute(
                    selectedModel = effectiveRequestedModel,
                    fallbackUsed = false,
                    estimatedMemoryMb = modelRoutingService.estimateMemoryMb(effectiveRequestedModel),
                    rationale = "User selected $effectiveRequestedModel",
                )
            } else {
                modelRoutingService.route(
                    taskType = analysis.taskType,
                    availableModels = models,
                    phaseProfile = RoutePhaseProfile.SYNTHESIS,
                    preferredRuntimeModel = preferredRuntimeModel,
                )
            }
            val memorySnapshot = memoryBudgetService.buildSnapshot(synthesisRoute.estimatedMemoryMb)
            val routeSummary = buildString {
                append("Interpretation: deterministic local parser")
                append(" (recommended lightweight model ${interpretationRoute.selectedModel})")
                append("; Validation profile: ${validationRoute.selectedModel}")
                append("; Synthesis: ${synthesisRoute.selectedModel}")
            }
            trace += TraceEvent("model-routing", routeSummary, "model-routing")

            snapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = snapshot.copy(
                    status = ExecutionStatus.RUNNING,
                    taskType = analysis.taskType,
                    stage = "ready-for-generation",
                    currentNodeId = "model-routing",
                    reconciliationStatus = graphResult.snapshot.reconciliationStatus,
                    selectedTarget = resolution.primaryTarget?.path?.toString() ?: "unresolved",
                    selectedModel = synthesisRoute.selectedModel,
                    workspacePath = workspace.root.toString(),
                    routeReason = routeSummary,
                    memorySnapshot = memorySnapshot,
                    trace = trace.toList(),
                    modelEvolution = refreshedModelEvolution,
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.RUNNING,
                response = "",
                error = null,
                availableModels = availableModelNames.distinct(),
                requestedModel = effectiveRequestedModel,
            )

            val gateDecision = answerGateService.evaluate(evidence)
            if (gateDecision != AnswerGateDecision.OPEN) {
                val gateMessage = "Execution paused: missing evidence - ${evidence.missingItems.joinToString { it.name }}"
                snapshot = publishExecutionSnapshot(
                    executionId = executionId,
                    snapshot = snapshot.copy(
                        status = controlStateMachineService.pause(),
                        stage = "evidence-blocked",
                        currentNodeId = "evidence-validation",
                        evidenceStatus = "missing: ${evidence.missingItems.joinToString { it.name }}",
                        trace = trace.toList(),
                    ),
                    runId = runId,
                    promptPreview = promptPreview,
                    status = ExecutionStatus.PAUSED,
                    response = gateMessage,
                    error = null,
                    availableModels = availableModelNames.distinct(),
                    requestedModel = effectiveRequestedModel,
                )
                return
            }

            val synthesisPrompt = buildSynthesisPrompt(
                analysis = analysis,
                routeSummary = routeSummary,
                branchSummaries = graphResult.branchSummaries,
                evidence = evidence,
                promptPreview = promptPreview,
            )
            artifactStoreService.writeArtifact(workspace.summariesDir, "synthesis-input.txt", synthesisPrompt)
            trace += TraceEvent("final-synthesis-started", "Prepared structured synthesis prompt", "final-synthesis")
            trace += TraceEvent("response-stream", "Streaming answer from Ollama", "final-synthesis")
            val responseBuilder = StringBuilder()
            snapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = snapshot.copy(
                    status = controlStateMachineService.streaming(),
                    stage = "streaming-response",
                    currentNodeId = plan.executionGraph.synthesisNodeId,
                    evidenceStatus = "sufficient",
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.STREAMING,
                response = "",
                error = null,
                availableModels = availableModelNames.distinct(),
                requestedModel = effectiveRequestedModel,
            )

            val finalResponse = ollamaClient.streamGenerate(
                model = snapshot.selectedModel,
                prompt = synthesisPrompt,
                onChunk = { chunk ->
                    responseBuilder.append(chunk)
                    val streamingSnapshot = updateAgentRun(
                        snapshot.copy(
                            status = ExecutionStatus.STREAMING,
                            stage = "streaming-response",
                            currentNodeId = plan.executionGraph.synthesisNodeId,
                            evidenceStatus = "sufficient",
                            trace = trace.toList(),
                        ),
                        runId = runId,
                        promptPreview = promptPreview,
                        status = ExecutionStatus.STREAMING,
                        response = responseBuilder.toString(),
                        error = null,
                        availableModels = availableModelNames.distinct(),
                        requestedModel = effectiveRequestedModel,
                    )
                    snapshot = streamingSnapshot
                    publishIfActive(executionId, streamingSnapshot)
                },
                shouldContinue = { isExecutionActive(executionId) && !stopRequested },
                waitIfPaused = { waitIfPaused(executionId) },
            )

            artifactStoreService.writeArtifact(workspace.structureDir, "agent-response.txt", finalResponse)
            trace += TraceEvent("response-complete", "Generated ${finalResponse.length} characters", "final-synthesis")
            val completedModelEvolution = snapshot.modelEvolution
            val finalExecutionSnapshot = snapshot.copy(
                status = controlStateMachineService.complete(),
                stage = "completed",
                currentNodeId = "trace-publication",
                reconciliationStatus = "completed",
                evidenceStatus = "sufficient",
                trace = trace.toList(),
            )
            val trainingRunManifest = trainingDatasetBuilderService.buildTrainingRunManifest(
                snapshot = finalExecutionSnapshot.copy(
                    agentOutput = finalExecutionSnapshot.agentOutput.copy(
                        currentStatus = ExecutionStatus.COMPLETED,
                        currentResponse = finalResponse,
                        lastCompletedResponse = finalResponse,
                    ),
                    selectedModel = synthesisRoute.selectedModel,
                    routeReason = routeSummary,
                    workspacePath = workspace.root.toString(),
                    modelEvolution = completedModelEvolution,
                ),
                promptPreview = promptPreview,
            )
            artifactStoreService.writeArtifact(
                workspace.artifactsDir,
                "training-run-manifest.json",
                trainingDatasetBuilderService.serialize(trainingRunManifest),
            )
            val updatedModelEvolution = localModelRegistryService.registerTrainingRunManifest(trainingRunManifest)
            snapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = finalExecutionSnapshot.copy(modelEvolution = updatedModelEvolution),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.COMPLETED,
                response = finalResponse,
                error = null,
                availableModels = availableModelNames.distinct(),
                requestedModel = effectiveRequestedModel,
            )
        } catch (_: CancellationException) {
            val stoppedSnapshot = updateAgentRun(
                executionTraceService.currentSnapshot().copy(
                    status = controlStateMachineService.stop(),
                    stage = "stopped",
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.STOPPED,
                response = executionTraceService.currentSnapshot().agentOutput.currentResponse,
                error = null,
                requestedModel = snapshot.agentOutput.requestedModel,
            )
            publishIfActive(executionId, stoppedSnapshot)
        } catch (ex: Exception) {
            trace += TraceEvent("failure", securityPolicyService.sanitizeTraceDetail(ex.message ?: "Unknown failure"))
            val safeMessage = securityPolicyService.sanitizeTraceDetail(ex.message ?: "Unknown failure")
            val failedSnapshot = updateAgentRun(
                snapshot.copy(
                    status = controlStateMachineService.fail(),
                    stage = "failed",
                    evidenceStatus = "error",
                    routeReason = safeMessage,
                    workspacePath = lastWorkspaceRoot ?: "not-created",
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.FAILED,
                response = snapshot.agentOutput.currentResponse,
                error = safeMessage,
                requestedModel = snapshot.agentOutput.requestedModel,
            )
            publishIfActive(executionId, failedSnapshot)
        }
    }

    private fun executePartitionGraph(
        executionId: Long,
        snapshot: ExecutionSnapshot,
        runId: String,
        promptPreview: String,
        analysis: PromptAnalysis,
        graph: ExecutionGraph,
        resolution: String?,
        workspace: WorkspaceSession,
        trace: MutableList<TraceEvent>,
        evidence: EvidenceStatus,
    ): GraphExecutionResult {
        var currentSnapshot = snapshot
        var currentEvidence = evidence
        var blockingFailure: String? = null
        val branchSummaries = mutableListOf<String>()
        val partitionNodes = graph.nodes.filter { it.kind == ExecutionNodeKind.PARTITION }

        topologicalLevels(partitionNodes).forEach { level ->
            if (!isExecutionActive(executionId) || stopRequested) {
                throw CancellationException("Execution cancelled during partition graph")
            }
            waitIfPaused(executionId)

            val levelNodeId = level.joinToString(",") { it.nodeId }
            trace += TraceEvent(
                "partition-level-started",
                "Executing ${level.size} partition node(s)",
                levelNodeId,
            )
            currentSnapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = currentSnapshot.copy(
                    stage = "partition-level-execution",
                    currentNodeId = levelNodeId,
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.RUNNING,
                response = currentSnapshot.agentOutput.currentResponse,
                error = currentSnapshot.agentOutput.currentError,
                requestedModel = currentSnapshot.agentOutput.requestedModel,
            )

            if (level.size > 1 && level.all { it.canRunInParallel }) {
                trace += TraceEvent(
                    "parallel-branches-started",
                    "Started ${level.size} parallel branches",
                    levelNodeId,
                )
                currentSnapshot = publishExecutionSnapshot(
                    executionId = executionId,
                    snapshot = currentSnapshot.copy(
                        stage = "partition-level-execution",
                        currentNodeId = levelNodeId,
                        trace = trace.toList(),
                    ),
                    runId = runId,
                    promptPreview = promptPreview,
                    status = ExecutionStatus.RUNNING,
                    response = currentSnapshot.agentOutput.currentResponse,
                    error = currentSnapshot.agentOutput.currentError,
                    requestedModel = currentSnapshot.agentOutput.requestedModel,
                )

                val results = executePartitionLevel(level, analysis, resolution, workspace)
                results.forEach { result ->
                    branchSummaries += result.summary
                    trace += TraceEvent("branch-completed", result.summary, result.nodeId)
                    result.satisfiedEvidence.forEach { (name, detail) ->
                        currentEvidence = evidenceRegistryService.satisfy(currentEvidence, name, detail)
                    }
                    if (result.blockingFailure != null) {
                        blockingFailure = blockingFailure ?: result.blockingFailure
                        currentEvidence = evidenceRegistryService.addContradiction(currentEvidence, result.blockingFailure)
                    }
                }
                trace += TraceEvent(
                    "parallel-branches-completed",
                    "Completed ${level.size} parallel branches",
                    levelNodeId,
                )
            } else {
                level.forEach { node ->
                    if (!isExecutionActive(executionId) || stopRequested) {
                        throw CancellationException("Execution cancelled during sequential partition execution")
                    }
                    waitIfPaused(executionId)
                    trace += TraceEvent("branch-started", "Started ${node.label}", node.nodeId)
                    currentSnapshot = publishExecutionSnapshot(
                        executionId = executionId,
                        snapshot = currentSnapshot.copy(
                            stage = "partition-level-execution",
                            currentNodeId = node.nodeId,
                            trace = trace.toList(),
                        ),
                        runId = runId,
                        promptPreview = promptPreview,
                        status = ExecutionStatus.RUNNING,
                        response = currentSnapshot.agentOutput.currentResponse,
                        error = currentSnapshot.agentOutput.currentError,
                        requestedModel = currentSnapshot.agentOutput.requestedModel,
                    )
                    val result = executePartitionNode(node, analysis, resolution, workspace)
                    branchSummaries += result.summary
                    trace += TraceEvent("branch-completed", result.summary, result.nodeId)
                    result.satisfiedEvidence.forEach { (name, detail) ->
                        currentEvidence = evidenceRegistryService.satisfy(currentEvidence, name, detail)
                    }
                    if (result.blockingFailure != null) {
                        blockingFailure = blockingFailure ?: result.blockingFailure
                        currentEvidence = evidenceRegistryService.addContradiction(currentEvidence, result.blockingFailure)
                    }
                    currentSnapshot = publishExecutionSnapshot(
                        executionId = executionId,
                        snapshot = currentSnapshot.copy(
                            stage = "partition-level-execution",
                            currentNodeId = node.nodeId,
                            trace = trace.toList(),
                        ),
                        runId = runId,
                        promptPreview = promptPreview,
                        status = ExecutionStatus.RUNNING,
                        response = currentSnapshot.agentOutput.currentResponse,
                        error = currentSnapshot.agentOutput.currentError,
                        requestedModel = currentSnapshot.agentOutput.requestedModel,
                    )
                }
            }

            trace += TraceEvent(
                "partition-level-complete",
                "Completed ${level.size} partition node(s)",
                levelNodeId,
            )
            currentSnapshot = publishExecutionSnapshot(
                executionId = executionId,
                snapshot = currentSnapshot.copy(
                    stage = "partition-level-complete",
                    currentNodeId = level.last().nodeId,
                    trace = trace.toList(),
                ),
                runId = runId,
                promptPreview = promptPreview,
                status = ExecutionStatus.RUNNING,
                response = currentSnapshot.agentOutput.currentResponse,
                error = currentSnapshot.agentOutput.currentError,
                requestedModel = currentSnapshot.agentOutput.requestedModel,
            )
        }

        trace += TraceEvent(
            "reconciliation-started",
            "Reconciling ${branchSummaries.size} partition outputs",
            graph.reconciliationNodeId,
        )
        currentSnapshot = publishExecutionSnapshot(
            executionId = executionId,
            snapshot = currentSnapshot.copy(
                stage = "reconciliation",
                currentNodeId = graph.reconciliationNodeId,
                reconciliationStatus = "running",
                trace = trace.toList(),
            ),
            runId = runId,
            promptPreview = promptPreview,
            status = ExecutionStatus.RUNNING,
            response = currentSnapshot.agentOutput.currentResponse,
            error = currentSnapshot.agentOutput.currentError,
            requestedModel = currentSnapshot.agentOutput.requestedModel,
        )
        val contextPack = buildPromptContextPack(analysis, branchSummaries, currentEvidence)
        artifactStoreService.writeArtifact(workspace.summariesDir, "prompt-context-pack.txt", contextPack)
        if ("prompt partitions reconciled" in analysis.requiredEvidence) {
            currentEvidence = evidenceRegistryService.satisfy(
                currentEvidence,
                "prompt partitions reconciled",
                "Reconciled ${branchSummaries.size} partition outputs",
            )
        }
        trace += TraceEvent(
            "reconciliation-complete",
            "Context pack ready with ${branchSummaries.size} branch summaries",
            graph.reconciliationNodeId,
        )
        currentSnapshot = publishExecutionSnapshot(
            executionId = executionId,
            snapshot = currentSnapshot.copy(
                stage = "reconciliation-complete",
                currentNodeId = graph.reconciliationNodeId,
                reconciliationStatus = if (blockingFailure == null) "completed" else "blocked",
                evidenceStatus = if (currentEvidence.isSufficient) "sufficient" else "partial",
                trace = trace.toList(),
            ),
            runId = runId,
            promptPreview = promptPreview,
            status = ExecutionStatus.RUNNING,
            response = currentSnapshot.agentOutput.currentResponse,
            error = currentSnapshot.agentOutput.currentError,
            requestedModel = currentSnapshot.agentOutput.requestedModel,
        )

        return GraphExecutionResult(
            snapshot = currentSnapshot,
            evidence = currentEvidence,
            trace = trace.toList(),
            branchSummaries = branchSummaries,
            blockingFailure = blockingFailure,
        )
    }

    private fun executePartitionLevel(
        level: List<ExecutionNode>,
        analysis: PromptAnalysis,
        resolution: String?,
        workspace: WorkspaceSession,
    ): List<PartitionBranchResult> {
        if (level.size <= 1 || level.any { !it.canRunInParallel }) {
            return level.map { executePartitionNode(it, analysis, resolution, workspace) }
        }

        val branchExecutor = Executors.newFixedThreadPool(level.size.coerceAtMost(3))
        return try {
            branchExecutor.invokeAll(
                level.map { node ->
                    Callable { executePartitionNode(node, analysis, resolution, workspace) }
                },
            ).map { it.get() }
        } finally {
            branchExecutor.shutdownNow()
        }
    }

    private fun executePartitionNode(
        node: ExecutionNode,
        analysis: PromptAnalysis,
        resolution: String?,
        workspace: WorkspaceSession,
    ): PartitionBranchResult {
        val partition = analysis.partitions.first { it.partitionId == node.partitionId }
        val blockingFailure = if (partition.blocking && partition.targetScope == "repository" && resolution == null) {
            "${partition.semanticLabel} requires a resolved repository target"
        } else {
            null
        }
        val summary = buildString {
            append(partition.semanticLabel)
            append(" | archetype=")
            append(partition.taskArchetype)
            append(" | scope=")
            append(partition.targetScope)
            append(" | modelRequirement=")
            append(partition.modelRequirement)
            if (partition.dependsOn.isNotEmpty()) {
                append(" | dependsOn=")
                append(partition.dependsOn.joinToString())
            }
            if (blockingFailure != null) {
                append(" | blockingFailure=")
                append(blockingFailure)
            }
        }
        artifactStoreService.writeArtifact(
            workspace.summariesDir,
            "${partition.partitionId.lowercase()}-${partition.taskArchetype.name.lowercase()}.txt",
            summary,
        )
        return PartitionBranchResult(
            nodeId = node.nodeId,
            summary = securityPolicyService.sanitizeTraceDetail(summary),
            satisfiedEvidence = partition.evidenceRequirement.map { requirement ->
                requirement to "${partition.semanticLabel} prepared"
            },
            blockingFailure = blockingFailure,
        )
    }

    private fun buildExecutionPlanArtifact(analysis: PromptAnalysis, plan: com.localai.platform.context.ExecutionPlan): String {
        return buildString {
            appendLine("taskType=${analysis.taskType}")
            appendLine("primaryArchetype=${analysis.primaryArchetype}")
            appendLine("complexity=${analysis.complexity}")
            appendLine("outputExpectation=${analysis.outputExpectation}")
            appendLine("repositoryInvolvement=${analysis.repositoryInvolvement}")
            appendLine("partitions=${analysis.partitions.size}")
            appendLine()
            appendLine("graph:")
            plan.executionGraph.nodes.forEach { node ->
                appendLine("${node.nodeId}|${node.kind}|parallel=${node.canRunInParallel}|dependsOn=${node.dependsOn.joinToString()}")
            }
        }
    }

    internal fun buildPromptContextPack(
        analysis: PromptAnalysis,
        branchSummaries: List<String>,
        evidence: EvidenceStatus,
    ): String {
        return buildString {
            appendLine("primaryArchetype=${analysis.primaryArchetype}")
            appendLine("secondaryArchetypes=${analysis.secondaryArchetypes.joinToString()}")
            appendLine("complexity=${analysis.complexity}")
            appendLine("outputExpectation=${analysis.outputExpectation}")
            appendLine("repositoryInvolvement=${analysis.repositoryInvolvement}")
            appendLine()
            appendLine("partitions:")
            analysis.partitions.forEach { partition ->
                appendLine("${partition.partitionId}|${partition.semanticLabel}|roles=${partition.roles.joinToString()}")
            }
            appendLine()
            appendLine("branchSummaries:")
            branchSummaries.forEach { appendLine(it) }
            appendLine()
            appendLine("evidence:")
            evidence.items.forEach { item ->
                appendLine("${item.name}|satisfied=${item.satisfied}|detail=${item.detail}")
            }
            if (evidence.contradictions.isNotEmpty()) {
                appendLine("contradictions=${evidence.contradictions.joinToString()}")
            }
        }
    }

    internal fun buildSynthesisPrompt(
        analysis: PromptAnalysis,
        routeSummary: String,
        branchSummaries: List<String>,
        evidence: EvidenceStatus,
        promptPreview: String,
    ): String {
        return buildString {
            appendLine("You are the Local AI Engineering synthesis layer.")
            appendLine("Use the validated partition summaries below.")
            appendLine("Do not assume facts outside the provided evidence.")
            appendLine()
            appendLine("Prompt summary:")
            appendLine(promptPreview)
            appendLine()
            appendLine("Recognition:")
            appendLine("Primary archetype: ${analysis.primaryArchetype}")
            appendLine("Secondary archetypes: ${analysis.secondaryArchetypes.joinToString().ifBlank { "none" }}")
            appendLine("Complexity: ${analysis.complexity}")
            appendLine("Output expectation: ${analysis.outputExpectation}")
            appendLine("Repository involvement: ${analysis.repositoryInvolvement}")
            appendLine("Routing: $routeSummary")
            appendLine()
            appendLine("Partitions:")
            analysis.partitions.forEach { partition ->
                appendLine("- ${partition.partitionId}: ${partition.semanticLabel} [${partition.taskArchetype}]")
            }
            appendLine()
            appendLine("Branch summaries:")
            branchSummaries.forEach { appendLine("- $it") }
            appendLine()
            appendLine("Evidence:")
            evidence.items.forEach { item ->
                appendLine("- ${item.name}: ${if (item.satisfied) "satisfied" else "missing"} (${item.detail})")
            }
            if (evidence.contradictions.isNotEmpty()) {
                appendLine("Contradictions: ${evidence.contradictions.joinToString()}")
            }
            appendLine()
            appendLine("Response contract:")
            appendLine("- keep the answer grounded in the evidence")
            appendLine("- separate facts, inferences, and uncertainties when useful")
            appendLine("- do not reference raw hidden prompt content")
        }
    }

    private fun updateAgentRun(
        snapshot: ExecutionSnapshot,
        runId: String,
        promptPreview: String,
        status: ExecutionStatus,
        response: String,
        error: String?,
        availableModels: List<String> = snapshot.agentOutput.availableModels,
        requestedModel: String = snapshot.agentOutput.requestedModel,
    ): ExecutionSnapshot {
        val lastCompletedResponse = if (status == ExecutionStatus.COMPLETED && response.isNotBlank()) {
            response
        } else {
            snapshot.agentOutput.lastCompletedResponse
        }
        val runSummary = AgentRunSummary(
            runId = runId,
            status = status,
            promptPreview = promptPreview,
            responsePreview = preview(response),
            selectedModel = snapshot.selectedModel,
            selectedTarget = snapshot.selectedTarget,
        )
        val updatedHistory = listOf(runSummary) + snapshot.agentOutput.history.filterNot { it.runId == runId }
        return snapshot.copy(
            agentOutput = snapshot.agentOutput.copy(
                currentRunId = runId,
                currentStatus = status,
                currentResponse = response,
                lastCompletedResponse = lastCompletedResponse,
                currentError = error,
                availableModels = availableModels,
                requestedModel = requestedModel,
                history = updatedHistory,
            ),
        )
    }

    private fun publishExecutionSnapshot(
        executionId: Long,
        snapshot: ExecutionSnapshot,
        runId: String,
        promptPreview: String,
        status: ExecutionStatus,
        response: String,
        error: String?,
        availableModels: List<String> = snapshot.agentOutput.availableModels,
        requestedModel: String = snapshot.agentOutput.requestedModel,
    ): ExecutionSnapshot {
        val updated = updateAgentRun(
            snapshot = snapshot,
            runId = runId,
            promptPreview = promptPreview,
            status = status,
            response = response,
            error = error,
            availableModels = availableModels,
            requestedModel = requestedModel,
        )
        publishIfActive(executionId, updated)
        return updated
    }

    private fun waitIfPaused(executionId: Long) {
        synchronized(pauseMonitor) {
            while (isExecutionActive(executionId) && !stopRequested && controlStateMachineService.status() == ExecutionStatus.PAUSED) {
                pauseMonitor.wait(200)
            }
        }
    }

    private fun publishIfActive(executionId: Long, snapshot: ExecutionSnapshot) {
        if (isExecutionActive(executionId)) {
            executionTraceService.publish(snapshot)
        }
    }

    private fun isExecutionActive(executionId: Long): Boolean = executionVersion.get() == executionId

    private fun preview(text: String, maxLength: Int = 160): String {
        val singleLine = text.replace('\n', ' ').trim()
        return if (singleLine.length <= maxLength) singleLine else singleLine.take(maxLength - 3) + "..."
    }

    private fun firstPartitionNodeId(graph: ExecutionGraph): String {
        return graph.nodes.firstOrNull { it.kind == ExecutionNodeKind.PARTITION }?.nodeId ?: graph.reconciliationNodeId
    }
}

internal data class PartitionBranchResult(
    val nodeId: String,
    val summary: String,
    val satisfiedEvidence: List<Pair<String, String>>,
    val blockingFailure: String? = null,
)

internal data class GraphExecutionResult(
    val snapshot: ExecutionSnapshot,
    val evidence: EvidenceStatus,
    val trace: List<TraceEvent>,
    val branchSummaries: List<String>,
    val blockingFailure: String? = null,
)

internal fun mergeModelRefreshSnapshot(
    snapshot: ExecutionSnapshot,
    models: List<String>,
    discoveredModelsCount: Int,
    lastRefreshAt: String,
    modelEvolutionSnapshot: com.localai.platform.modelevolution.ModelEvolutionSnapshot = snapshot.modelEvolution,
): ExecutionSnapshot {
    val normalizedSelection = snapshot.agentOutput.requestedModel.takeIf { it in models } ?: "Auto"
    return snapshot.copy(
        agentOutput = snapshot.agentOutput.copy(
            availableModels = models,
            requestedModel = normalizedSelection,
            refreshInProgress = false,
            discoveredModelsCount = discoveredModelsCount,
            lastModelsRefreshAt = lastRefreshAt,
        ),
        modelEvolution = modelEvolutionSnapshot,
    )
}

internal fun topologicalLevels(nodes: List<ExecutionNode>): List<List<ExecutionNode>> {
    if (nodes.isEmpty()) {
        return emptyList()
    }

    val nodeIds = nodes.map { it.nodeId }.toSet()
    val remaining = nodes.associateBy { it.nodeId }.toMutableMap()
    val resolved = mutableSetOf<String>()
    val levels = mutableListOf<List<ExecutionNode>>()

    while (remaining.isNotEmpty()) {
        val ready = remaining.values.filter { node ->
            node.dependsOn.filter { it in nodeIds }.all { it in resolved }
        }.sortedBy { it.nodeId }

        check(ready.isNotEmpty()) { "Execution graph contains a dependency cycle" }

        levels += ready
        ready.forEach {
            resolved += it.nodeId
            remaining.remove(it.nodeId)
        }
    }

    return levels
}
