package com.localai.platform.evidence

data class EvidenceItem(
    val name: String,
    val satisfied: Boolean,
    val detail: String,
)

data class EvidenceStatus(
    val items: List<EvidenceItem>,
    val contradictions: List<String> = emptyList(),
) {
    val missingItems: List<EvidenceItem> = items.filterNot { it.satisfied }
    val isSufficient: Boolean = missingItems.isEmpty() && contradictions.isEmpty()
}

enum class AnswerGateDecision {
    OPEN,
    BLOCKED,
}
