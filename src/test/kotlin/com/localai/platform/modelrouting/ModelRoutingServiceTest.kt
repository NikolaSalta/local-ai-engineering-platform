package com.localai.platform.modelrouting

import com.localai.platform.context.TaskType
import com.localai.platform.llm.OllamaModelInfo
import com.localai.platform.memory.MemoryBudgetProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModelRoutingServiceTest {

    @Test
    fun `selects preferred repository analysis model within budget`() {
        val service = ModelRoutingService(memoryBudgetService = FixedBudgetMemoryService(6000))

        val route = service.route(
            TaskType.REPOSITORY_ANALYSIS,
            listOf(
                OllamaModelInfo("qwen2.5-coder:7b"),
                OllamaModelInfo("deepseek-coder:6.7b"),
            ),
        )

        assertEquals("qwen2.5-coder:7b", route.selectedModel)
        assertTrue(!route.fallbackUsed)
    }

    @Test
    fun `falls back when primary model exceeds budget`() {
        val service = ModelRoutingService(memoryBudgetService = FixedBudgetMemoryService(2000))

        val route = service.route(
            TaskType.FEATURE_IMPLEMENTATION,
            listOf(
                OllamaModelInfo("qwen2.5-coder:14b"),
                OllamaModelInfo("qwen3:1.7b"),
            ),
        )

        assertEquals("qwen3:1.7b", route.selectedModel)
        assertTrue(route.fallbackUsed)
    }

    @Test
    fun `uses lightweight profile for interpretation phase`() {
        val service = ModelRoutingService(memoryBudgetService = FixedBudgetMemoryService(2000))

        val route = service.route(
            taskType = TaskType.SECURITY_REVIEW,
            availableModels = listOf(
                OllamaModelInfo("qwen3:1.7b"),
                OllamaModelInfo("qwen2.5-coder:7b"),
            ),
            phaseProfile = RoutePhaseProfile.INTERPRETATION,
        )

        assertEquals("qwen3:1.7b", route.selectedModel)
        assertTrue(!route.fallbackUsed)
    }

    @Test
    fun `prefers product runtime model when it fits budget`() {
        val service = ModelRoutingService(memoryBudgetService = FixedBudgetMemoryService(6000))

        val route = service.route(
            taskType = TaskType.REPOSITORY_ANALYSIS,
            availableModels = listOf(
                OllamaModelInfo("globalai-default"),
                OllamaModelInfo("qwen2.5-coder:7b"),
            ),
            phaseProfile = RoutePhaseProfile.SYNTHESIS,
            preferredRuntimeModel = "globalai-default",
        )

        assertEquals("globalai-default", route.selectedModel)
        assertTrue(!route.fallbackUsed)
    }

    private class FixedBudgetMemoryService(private val budgetMb: Int) : MemoryBudgetProvider {
        override fun configuredBudgetMb(): Int = budgetMb
    }
}
