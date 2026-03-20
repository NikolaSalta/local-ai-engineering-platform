package com.localai.platform.state

import com.localai.platform.context.PromptComplexity
import com.localai.platform.modelevolution.ModelEvolutionOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExecutionModelsTest {

    @Test
    fun `execution snapshot keeps agent output state by default`() {
        val snapshot = ExecutionSnapshot()

        assertEquals(ExecutionStatus.IDLE, snapshot.status)
        assertEquals(ExecutionStatus.IDLE, snapshot.agentOutput.currentStatus)
        assertEquals("", snapshot.agentOutput.currentResponse)
        assertEquals("", snapshot.agentOutput.lastCompletedResponse)
        assertNull(snapshot.agentOutput.currentRunId)
        assertEquals(PromptComplexity.SIMPLE, snapshot.promptComplexity)
        assertEquals(0, snapshot.partitionCount)
        assertEquals("not-started", snapshot.currentNodeId)
        assertEquals("not-started", snapshot.reconciliationStatus)
        assertEquals(listOf("Auto"), snapshot.agentOutput.availableModels)
        assertEquals("Auto", snapshot.agentOutput.requestedModel)
        assertEquals(false, snapshot.agentOutput.refreshInProgress)
        assertEquals(0, snapshot.agentOutput.discoveredModelsCount)
        assertNull(snapshot.agentOutput.lastModelsRefreshAt)
        assertTrue(snapshot.agentOutput.history.isEmpty())
        assertEquals("unresolved", snapshot.modelEvolution.selectedBaseModel)
        assertEquals("globalai-default", snapshot.modelEvolution.productAlias)
        assertEquals(ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY, snapshot.modelEvolution.recommendedOption)
        assertEquals("collecting-curated-runs", snapshot.modelEvolution.datasetReadiness)
    }
}
