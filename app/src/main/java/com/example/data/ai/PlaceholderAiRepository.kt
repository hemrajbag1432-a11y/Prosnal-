package com.example.data.ai

import com.example.domain.model.AndroidSettingType
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.CapturedNotification
import com.example.domain.model.ChatMessage
import com.example.domain.model.DeviceAction
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.MessageSender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Preview/Sample implementation used when Firebase AI Logic is not enabled.
 * Handles local math, device intent extraction, multilingual preview replies
 * (English, Hindi, Sambalpuri), and resilient retry/error handling patterns.
 */
class PlaceholderAiRepository : AiRepository {

    override val isLiveFirebaseConnected: Boolean = false

    override fun sendMessage(
        userText: String,
        preferredLanguage: AssistantLanguage,
        sessionHistory: List<ChatMessage>,
        notifications: List<CapturedNotification>,
        installedApps: List<InstalledAppInfo>,
        defaultWeatherCity: String,
        isNetworkAvailable: Boolean
    ): Flow<AiStreamEvent> = flow {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) {
            emit(AiStreamEvent.Error("Please type or speak a message first."))
            return@flow
        }

        val resolvedLang = resolveLanguage(trimmed, preferredLanguage)
        val mathResult = MathEvaluator.tryEvaluateFromQuery(trimmed)
        val action = detectDeviceAction(trimmed, notifications, installedApps, defaultWeatherCity)

        // If the request requires live internet (e.g., web search / general cloud AI) and offline:
        val requiresNetworkOnly = action is DeviceAction.WebSearch || action is DeviceAction.FetchWeather
        if (!isNetworkAvailable && requiresNetworkOnly) {
            emit(
                AiStreamEvent.Error(
                    friendlyMessage = when (resolvedLang) {
                        AssistantLanguage.HINDI -> "इंटरनेट उपलब्ध नहीं है। कृपया Wi-Fi या मोबाइल डेटा जांचें, या ऑफ़लाइन फ़ीचर्स (कैलकुलेटर, रिमाइंडर, ऐप खोलें) उपयोग करें।"
                        AssistantLanguage.SAMBALPURI -> "इंटरनेट कनेक्शन नै ना। कृपया Wi-Fi या डेटा चेक करुन। ऑफलाइन काम (हिसाब, रिमाइंडर, ऐप खोलबा) एखन भी चलबा।"
                        else -> "No internet connection detected. Check Wi-Fi or mobile data, or use offline tools like math, reminders, and app launch."
                    },
                    isNetworkError = true
                )
            )
            return@flow
        }

        try {
            val responseText = executeWithRetry(maxAttempts = 3, initialDelayMs = 400L) {
                buildSampleResponse(
                    query = trimmed,
                    language = resolvedLang,
                    mathResult = mathResult,
                    action = action,
                    history = sessionHistory,
                    notifications = notifications
                )
            }

            // Stream tokens smoothly so the HUD & Chat UI demonstrate real-time streaming
            val words = responseText.split(" ")
            val builder = StringBuilder()
            for (index in words.indices) {
                if (index > 0) builder.append(' ')
                builder.append(words[index])
                emit(AiStreamEvent.Token(builder.toString()))
                delay(22L)
            }

            emit(
                AiStreamEvent.Completed(
                    fullText = responseText,
                    detectedLanguage = resolvedLang,
                    detectedAction = action,
                    isSamplePreview = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: QuotaExceededException) {
            emit(
                AiStreamEvent.Error(
                    friendlyMessage = "AI rate limit reached (HTTP 429). Please wait a few seconds and tap Retry.",
                    isQuotaOrRateLimit = true
                )
            )
        } catch (e: Exception) {
            emit(
                AiStreamEvent.Error(
                    friendlyMessage = e.localizedMessage ?: "Something went wrong while preparing the response."
                )
            )
        }
    }

    private suspend fun <T> executeWithRetry(
        maxAttempts: Int,
        initialDelayMs: Long,
        block: suspend () -> T
    ): T {
        var currentDelay = initialDelayMs
        var lastError: Exception? = null
        repeat(maxAttempts) { attempt ->
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: QuotaExceededException) {
                lastError = e
                if (attempt < maxAttempts - 1) {
                    delay(currentDelay)
                    currentDelay *= 2
                }
            }
        }
        throw lastError ?: IllegalStateException("Retry failed")
    }

    private fun resolveLanguage(text: String, preferred: AssistantLanguage): AssistantLanguage {
        if (preferred != AssistantLanguage.AUTO) return preferred

        val lower = text.lowercase()
        val hasOdiaScript = text.any { it.code in 0x0B00..0x0B7F }
        val sambalpuriHints = listOf(
            "sambalpuri", "samalpuri", "juhaar", "juhar", "kenta", "kain", "kan ",
            "bhal achha", "tume", "mui ", "katha", "hisaab", "kandh", "keun"
        )
        if (hasOdiaScript || sambalpuriHints.any { lower.contains(it) }) {
            return AssistantLanguage.SAMBALPURI
        }

        val hasDevanagari = text.any { it.code in 0x0900..0x097F }
        val hindiHints = listOf(
            "namaste", "kaise ho", "kya hai", "batao", "karo", "kholo", "bhejo",
            "mausam", "yaad dilao", "samjhao", "hindi", "mera", "meri", "aaj"
        )
        if (hasDevanagari || hindiHints.any { lower.contains(it) }) {
            return AssistantLanguage.HINDI
        }

        return AssistantLanguage.ENGLISH
    }

    private fun detectDeviceAction(
        query: String,
        notifications: List<CapturedNotification>,
        installedApps: List<InstalledAppInfo>,
        defaultWeatherCity: String
    ): DeviceAction? {
        val lower = query.lowercase()

        // 1. Flashlight
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("टॉर्च")) {
            val turnOff = lower.contains("off") || lower.contains("band") || lower.contains("बंद")
            return DeviceAction.ToggleFlashlight(enable = !turnOff)
        }

        // 2. Notification Read / Reply
        if (lower.contains("reply") && notifications.isNotEmpty()) {
            val latestReplyable = notifications.firstOrNull { it.canReply } ?: notifications.first()
            val replyPayload = extractAfterKeywords(query, listOf("reply with", "reply that", "reply:", "reply"))
                .ifBlank { "I got your message, will respond shortly." }
            return DeviceAction.ReplyNotification(
                notificationKey = latestReplyable.key,
                sender = latestReplyable.senderTitle,
                appName = latestReplyable.appName,
                replyText = replyPayload
            )
        }

        if (lower.contains("notification") || lower.contains("unread") || lower.contains("नोटिफिकेशन")) {
            return DeviceAction.ReadNotifications
        }

        // 3. Call confirmation
        if (lower.startsWith("call ") || lower.contains("make a call") || lower.contains("phone ")) {
            val digits = Regex("""\+?\d[\d\s-]{5,}""").find(query)?.value?.replace("\\s".toRegex(), "")
            if (!digits.isNullOrBlank()) {
                return DeviceAction.MakeCall(phoneNumber = digits)
            }
            val targetName = extractAfterKeywords(query, listOf("call", "phone")).take(32)
            return DeviceAction.MakeCall(
                phoneNumber = "",
                displayName = targetName.ifBlank { "Contact" }
            )
        }

        // 4. SMS preparation
        if (lower.contains("sms") || lower.contains("text message") || lower.startsWith("message ")) {
            val digits = Regex("""\+?\d[\d\s-]{5,}""").find(query)?.value?.replace("\\s".toRegex(), "").orEmpty()
            val body = extractAfterKeywords(query, listOf("saying", "message", "sms", "text"))
                .ifBlank { "Hi, checking in!" }
            return DeviceAction.PrepareSms(phoneNumber = digits, messageBody = body)
        }

        // 5. Settings
        when {
            lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("internet setting") ->
                return DeviceAction.OpenSettings(AndroidSettingType.WIFI)
            lower.contains("bluetooth") ->
                return DeviceAction.OpenSettings(AndroidSettingType.BLUETOOTH)
            lower.contains("brightness") || lower.contains("display setting") ->
                return DeviceAction.OpenSettings(AndroidSettingType.DISPLAY)
            lower.contains("sound setting") || lower.contains("volume setting") ->
                return DeviceAction.OpenSettings(AndroidSettingType.SOUND)
            lower.contains("battery") || lower.contains("realme") || lower.contains("autostart") ->
                return DeviceAction.OpenSettings(AndroidSettingType.BATTERY)
            lower.contains("notification access") ->
                return DeviceAction.OpenSettings(AndroidSettingType.NOTIFICATION_ACCESS)
            lower.contains("open settings") || lower.contains("device settings") ->
                return DeviceAction.OpenSettings(AndroidSettingType.SYSTEM_SETTINGS)
        }

        // 6. Open Installed App
        if (lower.startsWith("open ") || lower.startsWith("launch ") || lower.contains("kholo")) {
            val requestedName = extractAfterKeywords(query, listOf("open", "launch", "kholo")).lowercase()
            val matchedApp = installedApps.firstOrNull { app ->
                requestedName.isNotBlank() && (
                    app.appLabel.lowercase() == requestedName ||
                        app.appLabel.lowercase().contains(requestedName) ||
                        requestedName.contains(app.appLabel.lowercase())
                    )
            }
            if (matchedApp != null) {
                return DeviceAction.OpenApp(matchedApp.packageName, matchedApp.appLabel)
            }
        }

        // 7. Weather
        if (lower.contains("weather") || lower.contains("mausam") || lower.contains("temperature") || lower.contains("पाग")) {
            val city = extractAfterKeywords(query, listOf("weather in", "weather for", "weather of", "mausam"))
                .ifBlank { defaultWeatherCity }
            return DeviceAction.FetchWeather(city = city)
        }

        // 8. Reminder
        if (lower.contains("remind me") || lower.contains("set a reminder") || lower.contains("yaad dilao")) {
            val delayMinutes = Regex("""(\d+)\s*(min|minute|minutes|hour|hours|hr)""")
                .find(lower)
                ?.let { match ->
                    val amount = match.groupValues[1].toLongOrNull() ?: 15L
                    val unit = match.groupValues[2]
                    if (unit.startsWith("h")) amount * 60L else amount
                } ?: 15L
            val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
            val formattedTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(triggerAt))
            val title = extractAfterKeywords(query, listOf("remind me to", "remind me", "set a reminder to", "yaad dilao"))
                .replace(Regex("""in \d+\s*(min|minute|minutes|hour|hours|hr)s?""", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { "Baby AI Reminder" }
            return DeviceAction.CreateReminder(
                title = title,
                triggerAtMillis = triggerAt,
                formattedTime = formattedTime
            )
        }

        // 9. Web search
        if (lower.startsWith("search ") || lower.contains("google ") || lower.contains("search the internet")) {
            val searchQuery = extractAfterKeywords(query, listOf("search the internet for", "search for", "search", "google"))
                .ifBlank { query }
            return DeviceAction.WebSearch(query = searchQuery)
        }

        return null
    }

    private fun extractAfterKeywords(input: String, keywords: List<String>): String {
        val lower = input.lowercase()
        for (kw in keywords) {
            val idx = lower.indexOf(kw)
            if (idx >= 0) {
                return input.substring(idx + kw.length).trim(' ', ':', ',', '"', '\'')
            }
        }
        return ""
    }

    private fun buildSampleResponse(
        query: String,
        language: AssistantLanguage,
        mathResult: Double?,
        action: DeviceAction?,
        history: List<ChatMessage>,
        notifications: List<CapturedNotification>
    ): String {
        val lastUserContext = history.lastOrNull { it.sender == MessageSender.USER && it.text != query }?.text

        if (mathResult != null) {
            val df = DecimalFormat("#,##0.######")
            val formatted = df.format(mathResult)
            return when (language) {
                AssistantLanguage.HINDI -> "[Preview Mode] गणना का परिणाम: $formatted। क्या आप चाहते हैं कि मैं आगे का चरण भी समझाऊँ?"
                AssistantLanguage.SAMBALPURI -> "[Preview Mode] हिसाब र उत्तर: $formatted आय। आउ कुछु बुझबार अछे का?"
                else -> "[Preview Mode] Calculation result: $formatted. Ask if you'd like a step-by-step study breakdown!"
            }
        }

        if (action != null) {
            return when (action) {
                is DeviceAction.OpenApp -> when (language) {
                    AssistantLanguage.HINDI -> "[Preview Mode] मैंने ${action.appLabel} तैयार कर लिया है। नीचे कन्फर्म बटन दबाकर ऐप खोलें।"
                    AssistantLanguage.SAMBALPURI -> "[Preview Mode] मुँइ ${action.appLabel} तैयार करि देलि। तल र कन्फर्म बटन दबइ करि खोलुन।"
                    else -> "[Preview Mode] Ready to launch ${action.appLabel}. Tap Confirm below to open it."
                }
                is DeviceAction.MakeCall -> when (language) {
                    AssistantLanguage.HINDI -> "[Preview Mode] कॉल के लिए तैयार: ${action.displayName ?: action.phoneNumber}। सुरक्षा के लिए कृपया नीचे कन्फर्म करें।"
                    AssistantLanguage.SAMBALPURI -> "[Preview Mode] कॉल करबार लागी तैयार अछे: ${action.displayName ?: action.phoneNumber}। नीचे कन्फर्म करुन।"
                    else -> "[Preview Mode] Prepared call to ${action.displayName ?: action.phoneNumber}. Confirm below to proceed safely."
                }
                is DeviceAction.PrepareSms -> when (language) {
                    AssistantLanguage.HINDI -> "[Preview Mode] SMS ड्राफ्ट तैयार है। भेजने के लिए नीचे SMS ऐप में खोलें।"
                    AssistantLanguage.SAMBALPURI -> "[Preview Mode] SMS ड्राफ्ट तैयार अछे। पठाबार लागी नीचे कन्फर्म करुन।"
                    else -> "[Preview Mode] SMS draft prepared. Tap Confirm below to open your messaging app."
                }
                is DeviceAction.ReadNotifications -> {
                    if (notifications.isEmpty()) {
                        when (language) {
                            AssistantLanguage.HINDI -> "[Preview Mode] अभी कोई नई नोटिफिकेशन उपलब्ध नहीं है, या Notification Access चालू नहीं है। आप Systems टैब से इसे चालू कर सकते हैं।"
                            AssistantLanguage.SAMBALPURI -> "[Preview Mode] एखन कुछु नूआ नोटिफिकेशन नै ना, या Notification Access बंद अछे। Systems टैब नु चालू करुन।"
                            else -> "[Preview Mode] No captured notifications right now, or Notification Access is not enabled yet. You can enable it in the Systems tab."
                        }
                    } else {
                        val preview = notifications.take(3).joinToString("\n") {
                            "• ${it.appName} (${it.senderTitle}): ${it.contentText}"
                        }
                        "[Preview Mode] Recent notifications:\n$preview"
                    }
                }
                is DeviceAction.ReplyNotification ->
                    "[Preview Mode] Draft reply for ${action.sender} on ${action.appName}: \"${action.replyText}\". Confirm below to send."
                is DeviceAction.OpenSettings ->
                    "[Preview Mode] Ready to open ${action.settingType.label}. Tap the action button below."
                is DeviceAction.ToggleFlashlight ->
                    "[Preview Mode] Flashlight ${if (action.enable) "activation" else "deactivation"} ready."
                is DeviceAction.WebSearch ->
                    "[Preview Mode] Ready to search the web for \"${action.query}\". Tap Confirm below to open search results."
                is DeviceAction.CreateReminder ->
                    "[Preview Mode] Reminder queued: \"${action.title}\" for ${action.formattedTime}."
                is DeviceAction.FetchWeather ->
                    "[Preview Mode] Fetching live Open-Meteo weather telemetry for ${action.city}..."
            }
        }

        val lower = query.lowercase()
        val isDraftRequest = lower.contains("email") || lower.contains("write a message") || lower.contains("letter")
        if (isDraftRequest) {
            return when (language) {
                AssistantLanguage.HINDI -> "[Preview Mode] सैंपल संदेश ड्राफ्ट:\n\"नमस्ते, उम्मीद है आप स्वस्थ होंगे। आज के अपडेट के संबंध में आपसे बात करनी थी। कृपया सुविधा अनुसार समय बताएं। धन्यवाद!\"\n(लाइव Gemini जेनरेशन के लिए Firebase AI Logic आवश्यक है।)"
                AssistantLanguage.SAMBALPURI -> "[Preview Mode] सैंपल मेसेज ड्राफ्ट:\n\"जुहार! आशा करुछे तमे भल थिब। आजि र काम बारे कथा हेबार थिला। टाइम हेले जणाब। धन्यवाद!\"\n(लाइव Gemini उत्तर लागी Firebase AI Logic दरकार।)"
                else -> "[Preview Mode] Sample draft:\n\"Hi there, I hope you're doing well. I wanted to follow up regarding our schedule today—let me know a convenient time to connect. Best regards!\"\n(Connect Firebase AI Logic for custom Gemini drafts.)"
            }
        }

        val isDailyBriefing = lower.contains("daily update") || lower.contains("briefing") || lower.contains("update")
        if (isDailyBriefing) {
            val timeStr = SimpleDateFormat("EEEE, MMM d • hh:mm a", Locale.getDefault()).format(Date())
            return when (language) {
                AssistantLanguage.HINDI -> "[Preview Mode] दैनिक अपडेट ($timeStr): सिस्टम ऑनलाइन है, आपके रिमाइंडर और मौसम कार्ड तैयार हैं। लाइव AI समाचार और गहन उत्तरों के लिए Firebase AI Logic सक्षम करें।"
                AssistantLanguage.SAMBALPURI -> "[Preview Mode] आजि र अपडेट ($timeStr): सिस्टम तैयार अछे। मौसम, रिमाइंडर आउ नोटिफिकेशन Systems टैब रे देखुन।"
                else -> "[Preview Mode] Daily Update ($timeStr): Baby AI systems are online. Weather telemetry, reminders, and notifications are active in the Systems tab."
            }
        }

        val contextNote = if (!lastUserContext.isNullOrBlank()) {
            when (language) {
                AssistantLanguage.HINDI -> " (सत्र संदर्भ: \"${lastUserContext.take(36)}\")"
                AssistantLanguage.SAMBALPURI -> " (पिछला कथा: \"${lastUserContext.take(36)}\")"
                else -> " (Session context remembered: \"${lastUserContext.take(36)}\")"
            }
        } else {
            ""
        }

        return when (language) {
            AssistantLanguage.HINDI ->
                "[Preview Mode] नमस्ते! मैं BABY AI हूँ।$contextNote आप मुझसे गणित, मौसम, रिमाइंडर, ऐप खोलने, कॉल/SMS तैयार करने या सामान्य प्रश्नों के बारे में पूछ सकते हैं। लाइव Gemini वार्तालाप के लिए Firebase AI Logic कनेक्ट करना होगा।"
            AssistantLanguage.SAMBALPURI ->
                "[Preview Mode] जुहार! मुँइ BABY AI बोलुछे।$contextNote तमे मते हिसाब, पाग (Weather), रिमाइंडर, ऐप खोलबा या कॉल/SMS लागी कही पारब। लाइव Gemini AI लागी Firebase AI Logic दरकार अछे।"
            else ->
                "[Preview Mode] Hello! I'm Baby AI.$contextNote I can help right now with math calculations, live Open-Meteo weather, reminders, opening apps, call/SMS preparation, notifications, and device settings. Enable Firebase AI Logic for live Gemini knowledge responses."
        }
    }

    private class QuotaExceededException : Exception("HTTP 429 Quota limit exceeded")
}
