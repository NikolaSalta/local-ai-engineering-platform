package com.localai.platform.evidence

import com.intellij.openapi.components.Service

@Service(Service.Level.APP)
class EvidenceRegistryService {

    fun initialize(requirements: List<String>): EvidenceStatus {
        return EvidenceStatus(
            items = requirements.map { EvidenceItem(name = it, satisfied = false, detail = "Pending") },
        )
    }

    fun satisfy(status: EvidenceStatus, name: String, detail: String): EvidenceStatus {
        return status.copy(
            items = status.items.map {
                if (it.name == name) it.copy(satisfied = true, detail = detail) else it
            },
        )
    }

    fun addContradiction(status: EvidenceStatus, contradiction: String): EvidenceStatus {
        return status.copy(contradictions = status.contradictions + contradiction)
    }
}

@Service(Service.Level.APP)
class AnswerGateService {

    fun evaluate(status: EvidenceStatus): AnswerGateDecision {
        return if (status.isSufficient) AnswerGateDecision.OPEN else AnswerGateDecision.BLOCKED
    }
}
