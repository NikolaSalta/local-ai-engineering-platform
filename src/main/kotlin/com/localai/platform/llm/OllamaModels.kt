package com.localai.platform.llm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class OllamaModelInfo(
    val name: String,
    val sizeBytes: Long? = null,
)

@Serializable
internal data class OllamaGenerateRequest(
    val model: String,
    val prompt: String,
    val stream: Boolean = true,
)

@Serializable
internal data class OllamaGenerateChunkResponse(
    val response: String = "",
    val done: Boolean = false,
    val error: String? = null,
)

@Serializable
internal data class OllamaTagsResponse(
    val models: List<OllamaTagEntry> = emptyList(),
)

@Serializable
internal data class OllamaTagEntry(
    val name: String,
    @SerialName("size")
    val sizeBytes: Long? = null,
)
