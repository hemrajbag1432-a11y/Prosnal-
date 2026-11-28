package com.example

import com.example.data.ai.AiStreamEvent
import com.example.data.ai.MathEvaluator
import com.example.data.ai.PlaceholderAiRepository
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.DeviceAction
import com.example.domain.model.InstalledAppInfo
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BabyAiLogicTest {

    @Test
    fun mathEvaluator_computesPrecedenceAndParentheses() {
        val result = MathEvaluator.tryEvaluateFromQuery("calculate (25 * 48) + 12 / 3")
        assertEquals(1204.0, result ?: 0.0, 0.0001)
    }

    @Test
    fun placeholderAi_detectsHindiAndSambalpuri() = runTest {
        val repo = PlaceholderAiRepository()
        val hindiEvents = repo.sendMessage(
            userText = "नमस्ते, आज कैसा मौसम है?",
            preferredLanguage = AssistantLanguage.AUTO,
            sessionHistory = emptyList(),
            notifications = emptyList(),
            installedApps = emptyList(),
            defaultWeatherCity = "Sambalpur",
            isNetworkAvailable = true
        ).toList()

        val hindiDone = hindiEvents.last() as AiStreamEvent.Completed
        assertEquals(AssistantLanguage.HINDI, hindiDone.detectedLanguage)
        assertTrue(hindiDone.isSamplePreview)

        val sbpEvents = repo.sendMessage(
            userText = "Juhar, kenta achha?",
            preferredLanguage = AssistantLanguage.AUTO,
            sessionHistory = emptyList(),
            notifications = emptyList(),
            installedApps = emptyList(),
            defaultWeatherCity = "Sambalpur",
            isNetworkAvailable = true
        ).toList()

        val sbpDone = sbpEvents.last() as AiStreamEvent.Completed
        assertEquals(AssistantLanguage.SAMBALPURI, sbpDone.detectedLanguage)
    }

    @Test
    fun placeholderAi_extractsOpenAppAndCallActions() = runTest {
        val repo = PlaceholderAiRepository()
        val apps = listOf(InstalledAppInfo("Calculator", "com.android.calculator2"))

        val openEvents = repo.sendMessage(
            userText = "Open Calculator",
            preferredLanguage = AssistantLanguage.ENGLISH,
            sessionHistory = emptyList(),
            notifications = emptyList(),
            installedApps = apps,
            defaultWeatherCity = "Sambalpur",
            isNetworkAvailable = true
        ).toList()
        val openDone = openEvents.last() as AiStreamEvent.Completed
        assertTrue(openDone.detectedAction is DeviceAction.OpenApp)

        val callEvents = repo.sendMessage(
            userText = "Call +919876543210",
            preferredLanguage = AssistantLanguage.ENGLISH,
            sessionHistory = emptyList(),
            notifications = emptyList(),
            installedApps = apps,
            defaultWeatherCity = "Sambalpur",
            isNetworkAvailable = true
        ).toList()
        val callDone = callEvents.last() as AiStreamEvent.Completed
        assertTrue(callDone.detectedAction is DeviceAction.MakeCall)
    }
}
