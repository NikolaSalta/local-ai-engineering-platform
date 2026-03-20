package com.localai.platform.evidence

import kotlin.test.Test
import kotlin.test.assertEquals

class AnswerGateServiceTest {

    private val service = AnswerGateService()

    @Test
    fun `blocks when required evidence is missing`() {
        val status = EvidenceStatus(
            items = listOf(EvidenceItem("target clarity", satisfied = false, detail = "Pending")),
        )

        assertEquals(AnswerGateDecision.BLOCKED, service.evaluate(status))
    }

    @Test
    fun `opens when all evidence is satisfied and no contradictions exist`() {
        val status = EvidenceStatus(
            items = listOf(EvidenceItem("target clarity", satisfied = true, detail = "Resolved")),
        )

        assertEquals(AnswerGateDecision.OPEN, service.evaluate(status))
    }
}
