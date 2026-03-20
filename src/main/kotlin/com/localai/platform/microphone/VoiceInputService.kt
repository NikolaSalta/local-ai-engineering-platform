package com.localai.platform.microphone

import com.intellij.openapi.components.Service

data class VoiceCaptureState(
    val recording: Boolean,
    val lastTranscript: String = "",
)

@Service(Service.Level.PROJECT)
class VoiceInputService {

    private var state = VoiceCaptureState(recording = false)

    fun startCapture(): VoiceCaptureState {
        state = state.copy(recording = true)
        return state
    }

    fun stopCapture(transcript: String = ""): VoiceCaptureState {
        state = VoiceCaptureState(recording = false, lastTranscript = transcript)
        return state
    }

    fun currentState(): VoiceCaptureState = state
}
