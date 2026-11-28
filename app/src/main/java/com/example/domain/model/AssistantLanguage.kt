package com.example.domain.model

import java.util.Locale

enum class AssistantLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String,
    val speechLocaleTag: String,
    val ttsLocaleTag: String
) {
    AUTO(
        code = "auto",
        displayName = "Auto Detect",
        nativeLabel = "EN / HI / SBP",
        speechLocaleTag = "en-IN",
        ttsLocaleTag = "en-IN"
    ),
    ENGLISH(
        code = "en",
        displayName = "English",
        nativeLabel = "English",
        speechLocaleTag = "en-IN",
        ttsLocaleTag = "en-IN"
    ),
    HINDI(
        code = "hi",
        displayName = "Hindi",
        nativeLabel = "हिन्दी",
        speechLocaleTag = "hi-IN",
        ttsLocaleTag = "hi-IN"
    ),
    SAMBALPURI(
        code = "sbp",
        displayName = "Sambalpuri",
        nativeLabel = "ସମ୍ବଲପୁରୀ",
        // Android SpeechRecognizer does not expose a dedicated Sambalpuri tag;
        // or-IN / hi-IN provides the closest phonetic recognition on Realme & Android 14 devices.
        speechLocaleTag = "or-IN",
        ttsLocaleTag = "hi-IN"
    );

    fun toLocale(): Locale = Locale.forLanguageTag(ttsLocaleTag)

    companion object {
        fun fromCode(code: String?): AssistantLanguage =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}
