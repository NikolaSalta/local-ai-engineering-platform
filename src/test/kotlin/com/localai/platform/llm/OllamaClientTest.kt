package com.localai.platform.llm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OllamaClientTest {

    private val client = OllamaClient()

    @Test
    fun `parses streamed generate chunk`() {
        val chunk = client.parseGenerateChunk(
            """
            {"response":"partial answer","done":false}
            """.trimIndent(),
        )

        assertEquals("partial answer", chunk.response)
        assertFalse(chunk.done)
    }

    @Test
    fun `parses terminal generate chunk with error field`() {
        val chunk = client.parseGenerateChunk(
            """
            {"response":"","done":true,"error":"model unavailable"}
            """.trimIndent(),
        )

        assertTrue(chunk.done)
        assertEquals("model unavailable", chunk.error)
    }
}
