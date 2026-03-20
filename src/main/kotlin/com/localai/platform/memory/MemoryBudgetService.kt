package com.localai.platform.memory

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.localai.platform.settings.PluginSettingsState
import com.localai.platform.state.MemorySnapshot

interface MemoryBudgetProvider {
    fun configuredBudgetMb(): Int
}

@Service(Service.Level.APP)
class MemoryBudgetService : MemoryBudgetProvider {

    override fun configuredBudgetMb(): Int {
        val application = ApplicationManager.getApplication() ?: return 4096
        return application
            .getService(PluginSettingsState::class.java)
            .state
            .memoryBudgetMb
    }

    fun buildSnapshot(activeModelEstimateMb: Int): MemorySnapshot {
        val budget = configuredBudgetMb()
        val recommendation = when {
            activeModelEstimateMb == 0 -> "No active model"
            activeModelEstimateMb > budget -> "Switch to a smaller route or clear stale task state"
            activeModelEstimateMb > budget * 0.7 -> "Avoid parallel heavy model work"
            else -> "Budget is healthy"
        }
        return MemorySnapshot(
            budgetMb = budget,
            activeModelEstimateMb = activeModelEstimateMb,
            recommendedAction = recommendation,
        )
    }
}
