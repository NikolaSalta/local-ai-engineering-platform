package com.localai.platform.pipeline

import com.localai.platform.context.OutputExpectation
import com.localai.platform.context.PromptArchetype
import com.localai.platform.context.PromptComplexity
import com.localai.platform.context.RepositoryInvolvement
import com.localai.platform.context.TargetDescriptor
import com.localai.platform.context.TargetResolution
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PromptServicesTest {

    private val promptAnalysisService = PromptAnalysisService()
    private val executionPlannerService = ExecutionPlannerService()

    @Test
    fun `analyze recognizes multi-stage hybrid prompt and creates partitions`() {
        val prompt = """
            Analyze the repository architecture, review security, inspect CI/CD, validate docs against code,
            check memory behavior, and produce an execution plan with traceability.
            
            Stages:
            1. inspect architecture
            2. run security review
            3. review CI/CD
            4. verify documentation
            5. summarize findings
        """.trimIndent()

        val analysis = promptAnalysisService.analyze(prompt)

        assertEquals(PromptComplexity.MULTI_STAGE, analysis.complexity)
        assertEquals(PromptArchetype.DEVELOPER_ARCHITECTURE_ANALYSIS, analysis.primaryArchetype)
        assertTrue(PromptArchetype.SECURITY_REVIEW in analysis.secondaryArchetypes)
        assertTrue(PromptArchetype.CI_CD in analysis.secondaryArchetypes)
        assertTrue(PromptArchetype.DOCS_CODE_ALIGNMENT in analysis.secondaryArchetypes)
        assertEquals(RepositoryInvolvement.REQUIRED, analysis.repositoryInvolvement)
        assertEquals(OutputExpectation.EXECUTION_PLAN, analysis.outputExpectation)
        assertTrue(analysis.partitions.size >= 4)
        assertTrue(analysis.requiredEvidence.contains("prompt partitions reconciled"))
    }

    @Test
    fun `plan builds execution graph with reconciliation after partitions`() {
        val analysis = promptAnalysisService.analyze(
            "Review architecture, security, test coverage and docs for this IntelliJ plugin project.",
        )
        val resolution = TargetResolution(
            hostProject = TargetDescriptor("host", Paths.get("/tmp/host")),
            primaryTarget = TargetDescriptor("target", Paths.get("/tmp/host")),
            additionalReferences = emptyList(),
        )

        val plan = executionPlannerService.plan(analysis, resolution)

        val partitionNodes = plan.executionGraph.nodes.filter { it.partitionId != null }
        val reconciliationNode = plan.executionGraph.nodes.first { it.nodeId == plan.executionGraph.reconciliationNodeId }
        val synthesisNode = plan.executionGraph.nodes.first { it.nodeId == plan.executionGraph.synthesisNodeId }

        assertTrue(plan.reconciliationRequired)
        assertTrue(partitionNodes.isNotEmpty())
        assertTrue(partitionNodes.any { it.canRunInParallel })
        assertTrue(reconciliationNode.dependsOn.containsAll(partitionNodes.map { it.nodeId }))
        assertEquals(listOf("model-routing"), synthesisNode.dependsOn)
        assertTrue(plan.retrievalPhases.contains("Cross-task reconciliation"))
    }
}
