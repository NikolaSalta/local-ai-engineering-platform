package com.localai.platform.modelrouting

data class ModelRoute(
    val selectedModel: String,
    val fallbackUsed: Boolean,
    val estimatedMemoryMb: Int,
    val rationale: String,
)
