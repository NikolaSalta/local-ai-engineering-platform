package com.localai.platform.llm

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.localai.platform.settings.PluginSettingsState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.CancellationException

@Service(Service.Level.APP)
class OllamaClient {

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(2))
        .build()

    fun fetchTags(): List<OllamaModelInfo> {
        val request = HttpRequest.newBuilder()
            .uri(URI.create("${endpoint()}/api/tags"))
            .timeout(Duration.ofSeconds(3))
            .GET()
            .build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        return parseTagsResponse(response.body())
    }

    fun parseTagsResponse(payload: String): List<OllamaModelInfo> {
        val response = json.decodeFromString<OllamaTagsResponse>(payload)
        return response.models.map { OllamaModelInfo(name = it.name, sizeBytes = it.sizeBytes) }
    }

    fun streamGenerate(
        model: String,
        prompt: String,
        onChunk: (String) -> Unit,
        shouldContinue: () -> Boolean = { true },
        waitIfPaused: () -> Unit = {},
    ): String {
        val requestBody = json.encodeToString(
            OllamaGenerateRequest(
                model = model,
                prompt = prompt,
            ),
        )
        val request = HttpRequest.newBuilder()
            .uri(URI.create("${endpoint()}/api/generate"))
            .timeout(Duration.ofSeconds(60))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(requestBody))
            .build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() !in 200..299) {
            throw IllegalStateException("Ollama generate failed with HTTP ${response.statusCode()}")
        }

        val finalResponse = StringBuilder()
        response.body().bufferedReader().use { reader ->
            while (true) {
                waitIfPaused()
                ensureStreamingAllowed(shouldContinue)

                val line = reader.readLine() ?: break
                if (line.isBlank()) {
                    continue
                }

                val chunk = parseGenerateChunk(line)
                chunk.error?.let { throw IllegalStateException(it) }
                if (chunk.response.isNotEmpty()) {
                    finalResponse.append(chunk.response)
                    onChunk(chunk.response)
                }
                if (chunk.done) {
                    break
                }
            }
        }
        return finalResponse.toString()
    }

    internal fun parseGenerateChunk(payload: String): OllamaGenerateChunkResponse {
        return json.decodeFromString(payload)
    }

    private fun endpoint(): String {
        return ApplicationManager.getApplication()
            .getService(PluginSettingsState::class.java)
            .state.ollamaEndpoint
            .trimEnd('/')
    }

    private fun ensureStreamingAllowed(shouldContinue: () -> Boolean) {
        if (!shouldContinue()) {
            throw CancellationException("Ollama generation stopped")
        }
    }
}

@Service(Service.Level.APP)
class OllamaDiscoveryService(
    private val client: OllamaClient = OllamaClient(),
) {

    fun discoverModels(): List<OllamaModelInfo> {
        return try {
            client.fetchTags()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
