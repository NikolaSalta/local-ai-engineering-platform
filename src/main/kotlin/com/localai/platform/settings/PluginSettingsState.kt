package com.localai.platform.settings

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.localai.platform.modelevolution.ModelEvolutionOption
import com.localai.platform.modelevolution.defaultDatasetExportPath
import com.localai.platform.modelevolution.defaultModelRegistryPath

@Service(Service.Level.APP)
@State(name = "LocalAiPlatformSettings", storages = [Storage("localAiPlatform.xml")])
class PluginSettingsState : PersistentStateComponent<PluginSettingsState.State> {

    data class State(
        var ollamaEndpoint: String = "http://127.0.0.1:11434",
        var allowExternalLookups: Boolean = false,
        var workspaceRetentionHours: Int = 24,
        var memoryBudgetMb: Int = 4096,
        var agentOutputSplitterProportion: Float = 0.62f,
        var agentCenterSplitterProportion: Float = 0.7f,
        var globalAiPinnedSectionProportion: Float = 0.34f,
        /** First component share: live processing (lower = more space for progressive answer). */
        var globalAiProcessingAnswerProportion: Float = 0.45f,
        /** Left share: live+answer vs diagnostics (keep main column wide). */
        var globalAiContentSurfaceProportion: Float = 0.82f,
        var enableModelEvolutionBlock: Boolean = true,
        var preferredBaseModel: String = "qwen2.5-coder:7b",
        var baseProductModelAlias: String = "globalai-engineering-base",
        var defaultProductModelAlias: String = "globalai-default",
        var fallbackProductModelAlias: String = "globalai-engineering-base",
        var modelRegistryPath: String = defaultModelRegistryPath(),
        var datasetExportPath: String = defaultDatasetExportPath(),
        var selectedEvolutionOption: String = ModelEvolutionOption.RETRIEVAL_AUGMENTED_MEMORY.name,
    )

    private var state = State()

    override fun getState(): State = state

    override fun loadState(state: State) {
        this.state = state.copy(
            globalAiProcessingAnswerProportion = state.globalAiProcessingAnswerProportion
                .coerceIn(MIN_PROCESSING_ANSWER_SPLIT, MAX_PROCESSING_ANSWER_SPLIT),
            globalAiContentSurfaceProportion = state.globalAiContentSurfaceProportion
                .coerceIn(MIN_MAIN_CONTENT_SPLIT, MAX_MAIN_CONTENT_SPLIT),
        )
    }

    private companion object {
        /** Vertical split: live processing (top) vs progressive answer (bottom). */
        private const val MIN_PROCESSING_ANSWER_SPLIT = 0.22f
        private const val MAX_PROCESSING_ANSWER_SPLIT = 0.78f

        /** Horizontal split: main surfaces (left) vs diagnostics column (right). */
        private const val MIN_MAIN_CONTENT_SPLIT = 0.52f
        private const val MAX_MAIN_CONTENT_SPLIT = 0.93f
    }
}
