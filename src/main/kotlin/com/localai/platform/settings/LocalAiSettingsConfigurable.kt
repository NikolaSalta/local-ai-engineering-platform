package com.localai.platform.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.Configurable
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.localai.platform.modelevolution.ModelEvolutionOption
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent
import javax.swing.JComboBox
import javax.swing.JPanel

class LocalAiSettingsConfigurable : Configurable {

    private val settings: PluginSettingsState
        get() = ApplicationManager.getApplication().getService(PluginSettingsState::class.java)

    private val endpointField = JBTextField()
    private val externalLookupsCheckBox = JBCheckBox("Allow external lookups")
    private val retentionField = JBTextField()
    private val memoryBudgetField = JBTextField()
    private val enableModelEvolutionCheckBox = JBCheckBox("Enable model evolution block")
    private val preferredBaseModelField = JBTextField()
    private val baseAliasField = JBTextField()
    private val defaultAliasField = JBTextField()
    private val fallbackAliasField = JBTextField()
    private val modelRegistryPathField = JBTextField()
    private val datasetExportPathField = JBTextField()
    private val evolutionOptionSelector = JComboBox(ModelEvolutionOption.entries.map { it.name }.toTypedArray())

    override fun getDisplayName(): String = "Local AI Engineering Platform"

    override fun createComponent(): JComponent {
        reset()
        return FormBuilder.createFormBuilder()
            .addLabeledComponent("Ollama endpoint", endpointField)
            .addComponent(externalLookupsCheckBox)
            .addLabeledComponent("Workspace retention (hours)", retentionField)
            .addLabeledComponent("Memory budget (MB)", memoryBudgetField)
            .addVerticalGap(8)
            .addComponent(enableModelEvolutionCheckBox)
            .addLabeledComponent("Preferred base model", preferredBaseModelField)
            .addLabeledComponent("Base product alias", baseAliasField)
            .addLabeledComponent("Default product alias", defaultAliasField)
            .addLabeledComponent("Fallback alias", fallbackAliasField)
            .addLabeledComponent("Model registry path", modelRegistryPathField)
            .addLabeledComponent("Dataset export path", datasetExportPathField)
            .addLabeledComponent("Recommended evolution option", evolutionOptionSelector)
            .panel
    }

    override fun isModified(): Boolean {
        val state = settings.state
        return endpointField.text != state.ollamaEndpoint ||
            externalLookupsCheckBox.isSelected != state.allowExternalLookups ||
            retentionField.text != state.workspaceRetentionHours.toString() ||
            memoryBudgetField.text != state.memoryBudgetMb.toString() ||
            enableModelEvolutionCheckBox.isSelected != state.enableModelEvolutionBlock ||
            preferredBaseModelField.text != state.preferredBaseModel ||
            baseAliasField.text != state.baseProductModelAlias ||
            defaultAliasField.text != state.defaultProductModelAlias ||
            fallbackAliasField.text != state.fallbackProductModelAlias ||
            modelRegistryPathField.text != state.modelRegistryPath ||
            datasetExportPathField.text != state.datasetExportPath ||
            evolutionOptionSelector.selectedItem?.toString() != state.selectedEvolutionOption
    }

    override fun apply() {
        val state = settings.state
        state.ollamaEndpoint = endpointField.text.trim()
        state.allowExternalLookups = externalLookupsCheckBox.isSelected
        state.workspaceRetentionHours = retentionField.text.toIntOrNull()?.coerceAtLeast(1) ?: state.workspaceRetentionHours
        state.memoryBudgetMb = memoryBudgetField.text.toIntOrNull()?.coerceAtLeast(512) ?: state.memoryBudgetMb
        state.enableModelEvolutionBlock = enableModelEvolutionCheckBox.isSelected
        state.preferredBaseModel = preferredBaseModelField.text.trim().ifBlank { state.preferredBaseModel }
        state.baseProductModelAlias = baseAliasField.text.trim().ifBlank { state.baseProductModelAlias }
        state.defaultProductModelAlias = defaultAliasField.text.trim().ifBlank { state.defaultProductModelAlias }
        state.fallbackProductModelAlias = fallbackAliasField.text.trim().ifBlank { state.fallbackProductModelAlias }
        state.modelRegistryPath = modelRegistryPathField.text.trim().ifBlank { state.modelRegistryPath }
        state.datasetExportPath = datasetExportPathField.text.trim().ifBlank { state.datasetExportPath }
        state.selectedEvolutionOption = evolutionOptionSelector.selectedItem?.toString() ?: state.selectedEvolutionOption
    }

    override fun reset() {
        val state = settings.state
        endpointField.text = state.ollamaEndpoint
        externalLookupsCheckBox.isSelected = state.allowExternalLookups
        retentionField.text = state.workspaceRetentionHours.toString()
        memoryBudgetField.text = state.memoryBudgetMb.toString()
        enableModelEvolutionCheckBox.isSelected = state.enableModelEvolutionBlock
        preferredBaseModelField.text = state.preferredBaseModel
        baseAliasField.text = state.baseProductModelAlias
        defaultAliasField.text = state.defaultProductModelAlias
        fallbackAliasField.text = state.fallbackProductModelAlias
        modelRegistryPathField.text = state.modelRegistryPath
        datasetExportPathField.text = state.datasetExportPath
        evolutionOptionSelector.selectedItem = state.selectedEvolutionOption
    }
}
