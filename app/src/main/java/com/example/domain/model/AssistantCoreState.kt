package com.example.domain.model

enum class AssistantCorePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

data class AssistantCoreState(
    val phase: AssistantCorePhase = AssistantCorePhase.IDLE,
    val rmsLevel: Float = 0f,
    val statusHeadline: String = "SYSTEM ONLINE",
    val statusDetail: String = "Tap mic or ask anything in English, Hindi, or Sambalpuri"
)
