package com.example.ui

import android.app.Application
import android.location.LocationManager
import android.content.Context
import android.content.pm.PackageManager
import android.Manifest
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiRepository
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.PlaceholderAiRepository
import com.example.data.local.BabyDatabase
import com.example.data.local.ReminderEntity
import com.example.data.preferences.SettingsDataStore
import com.example.data.remote.WeatherRepository
import com.example.domain.model.AndroidSettingType
import com.example.domain.model.AssistantCorePhase
import com.example.domain.model.AssistantCoreState
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.AssistantSettings
import com.example.domain.model.CapturedNotification
import com.example.domain.model.ChatMessage
import com.example.domain.model.DeviceAction
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.MessageSender
import com.example.domain.model.PermissionStatus
import com.example.domain.model.ReminderItem
import com.example.domain.model.WeatherInfo
import com.example.platform.BabyAssistantService
import com.example.platform.DeviceActionExecutor
import com.example.platform.NotificationRepository
import com.example.platform.ReminderScheduler
import com.example.platform.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface WeatherUiState {
    data object Idle : WeatherUiState
    data object Loading : WeatherUiState
    data class Success(val weather: WeatherInfo) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val aiRepository: AiRepository = PlaceholderAiRepository()
    private val settingsStore = SettingsDataStore(appContext)
    private val reminderDao = BabyDatabase.getInstance(appContext).reminderDao()
    private val weatherRepository = WeatherRepository()
    private val actionExecutor = DeviceActionExecutor(appContext)
    val voiceController = VoiceController(appContext)

    val settings: StateFlow<AssistantSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AssistantSettings())

    val reminders: StateFlow<List<ReminderItem>> = reminderDao.observeAll()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notifications: StateFlow<List<CapturedNotification>> = NotificationRepository.notifications

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = "System online. I am BABY AI—your multilingual assistant for English, हिन्दी, and ସମ୍ବଲପୁରୀ. Tap the glowing core or mic to talk, or ask me to calculate, check weather, set reminders, read notifications, or open apps.",
                language = AssistantLanguage.ENGLISH,
                isSamplePreview = !aiRepository.isLiveFirebaseConnected
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _permissionStatus = MutableStateFlow(actionExecutor.getPermissionStatus())
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Idle)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    private val _lastErrorHeadline = MutableStateFlow<String?>(null)
    private val _flashlightOn = MutableStateFlow(false)
    val flashlightOn: StateFlow<Boolean> = _flashlightOn.asStateFlow()

    private val _isOnline = MutableStateFlow(actionExecutor.isNetworkAvailable())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private var activeAiJob: Job? = null
    private var lastUserPrompt: String? = null

    private val voiceSnapshotFlow = combine(
        voiceController.isListening,
        voiceController.isSpeaking,
        voiceController.rmsNormalized,
        voiceController.partialTranscript
    ) { listening, speaking, rms, partial ->
        VoiceSnapshot(listening, speaking, rms, partial)
    }

    val coreState: StateFlow<AssistantCoreState> = combine(
        voiceSnapshotFlow,
        _isThinking,
        _lastErrorHeadline
    ) { voice, thinking, error ->
        when {
            voice.isListening -> AssistantCoreState(
                phase = AssistantCorePhase.LISTENING,
                rmsLevel = voice.rms,
                statusHeadline = "LISTENING",
                statusDetail = voice.partial.ifBlank { "Speak now • English, हिन्दी, ସମ୍ବଲପୁରୀ" }
            )
            thinking -> AssistantCoreState(
                phase = AssistantCorePhase.THINKING,
                rmsLevel = 0.35f,
                statusHeadline = "PROCESSING",
                statusDetail = "Analyzing request & context..."
            )
            voice.isSpeaking -> AssistantCoreState(
                phase = AssistantCorePhase.SPEAKING,
                rmsLevel = 0.65f,
                statusHeadline = "SPEAKING",
                statusDetail = "Voice output active • Tap mute or stop anytime"
            )
            error != null -> AssistantCoreState(
                phase = AssistantCorePhase.ERROR,
                rmsLevel = 0f,
                statusHeadline = "ATTENTION",
                statusDetail = error
            )
            else -> AssistantCoreState(
                phase = AssistantCorePhase.IDLE,
                rmsLevel = 0.12f,
                statusHeadline = "CORE READY",
                statusDetail = "Tap mic to speak or switch to Chat & Systems"
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AssistantCoreState())

    private data class VoiceSnapshot(
        val isListening: Boolean,
        val isSpeaking: Boolean,
        val rms: Float,
        val partial: String
    )

    val isLiveFirebaseConnected: Boolean
        get() = aiRepository.isLiveFirebaseConnected

    init {
        refreshDeviceState()
        observeSettingsToAudio()
        observeVoiceCallbacks()
        loadInitialWeather()
    }

    private fun observeSettingsToAudio() {
        viewModelScope.launch {
            settings.collect { current ->
                voiceController.updateAudioConfig(
                    isMuted = current.isMuted,
                    volumeLevel = current.voiceVolume,
                    rate = current.speechRate
                )
            }
        }
    }

    private fun observeVoiceCallbacks() {
        viewModelScope.launch {
            voiceController.finalTranscripts.collect { spokenText ->
                _lastErrorHeadline.value = null
                sendMessage(spokenText)
            }
        }
        viewModelScope.launch {
            voiceController.voiceErrors.collect { err ->
                _lastErrorHeadline.value = err
                _snackbarEvents.tryEmit(err)
            }
        }
    }

    private fun loadInitialWeather() {
        viewModelScope.launch {
            val city = settingsStore.settingsFlow.first().defaultWeatherCity
            refreshWeather(city)
        }
    }

    fun refreshDeviceState() {
        _permissionStatus.value = actionExecutor.getPermissionStatus()
        _isOnline.value = actionExecutor.isNetworkAvailable()
        viewModelScope.launch(Dispatchers.IO) {
            val apps = actionExecutor.getLaunchableApps()
            _installedApps.value = apps
        }
    }

    fun toggleListening() {
        _lastErrorHeadline.value = null
        refreshDeviceState()
        if (voiceController.isListening.value) {
            voiceController.stopListening()
        } else {
            if (!permissionStatus.value.recordAudioGranted) {
                _lastErrorHeadline.value = "Microphone permission required"
                _snackbarEvents.tryEmit("Please grant Microphone permission to use voice input.")
                return
            }
            voiceController.startListening(settings.value.language)
        }
    }

    fun stopListening() {
        voiceController.stopListening()
    }

    fun stopSpeaking() {
        voiceController.stopSpeaking()
    }

    fun speakMessage(text: String, language: AssistantLanguage) {
        voiceController.speak(text, language)
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        lastUserPrompt = text
        _lastErrorHeadline.value = null
        _isOnline.value = actionExecutor.isNetworkAvailable()

        val userMsg = ChatMessage(
            sender = MessageSender.USER,
            text = text,
            language = settings.value.language
        )
        val assistantId = java.util.UUID.randomUUID().toString()
        val placeholderMsg = ChatMessage(
            id = assistantId,
            sender = MessageSender.ASSISTANT,
            text = "",
            language = settings.value.language,
            isStreaming = true,
            isSamplePreview = !aiRepository.isLiveFirebaseConnected
        )

        _messages.update { it + userMsg + placeholderMsg }

        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _isThinking.value = true
            try {
                aiRepository.sendMessage(
                    userText = text,
                    preferredLanguage = settings.value.language,
                    sessionHistory = _messages.value.dropLast(1),
                    notifications = notifications.value,
                    installedApps = installedApps.value,
                    defaultWeatherCity = settings.value.defaultWeatherCity,
                    isNetworkAvailable = isOnline.value
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Token -> {
                            updateAssistantMessage(assistantId) { msg ->
                                msg.copy(text = event.accumulatedText, isStreaming = true)
                            }
                        }
                        is AiStreamEvent.Completed -> {
                            _isThinking.value = false
                            updateAssistantMessage(assistantId) { msg ->
                                msg.copy(
                                    text = event.fullText,
                                    language = event.detectedLanguage,
                                    isStreaming = false,
                                    isSamplePreview = event.isSamplePreview,
                                    pendingAction = event.detectedAction
                                )
                            }
                            handleAutoAction(assistantId, event.detectedAction)
                            if (settings.value.autoSpeakReplies && !settings.value.isMuted) {
                                voiceController.speak(event.fullText, event.detectedLanguage)
                            }
                        }
                        is AiStreamEvent.Error -> {
                            _isThinking.value = false
                            _lastErrorHeadline.value = event.friendlyMessage
                            updateAssistantMessage(assistantId) { msg ->
                                msg.copy(
                                    text = event.friendlyMessage,
                                    isStreaming = false,
                                    errorMessage = event.friendlyMessage,
                                    canRetry = true
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                _isThinking.value = false
                throw e
            } catch (e: Exception) {
                _isThinking.value = false
                val msg = e.localizedMessage ?: "Unexpected assistant error."
                _lastErrorHeadline.value = msg
                updateAssistantMessage(assistantId) { current ->
                    current.copy(
                        text = msg,
                        isStreaming = false,
                        errorMessage = msg,
                        canRetry = true
                    )
                }
            }
        }
    }

    fun retryLastPrompt() {
        val prompt = lastUserPrompt ?: return
        sendMessage(prompt)
    }

    private fun handleAutoAction(messageId: String, action: DeviceAction?) {
        when (action) {
            is DeviceAction.FetchWeather -> refreshWeather(action.city)
            is DeviceAction.ToggleFlashlight -> executeAction(messageId, action)
            is DeviceAction.CreateReminder -> {
                addReminder(action.title, action.triggerAtMillis)
                markActionExecuted(messageId)
            }
            else -> Unit
        }
    }

    fun executeAction(messageId: String?, action: DeviceAction) {
        val result: Result<String> = when (action) {
            is DeviceAction.OpenApp -> actionExecutor.launchApp(action.packageName)
            is DeviceAction.MakeCall -> actionExecutor.placeConfirmedCall(action.phoneNumber)
            is DeviceAction.PrepareSms -> actionExecutor.prepareSms(action.phoneNumber, action.messageBody)
            is DeviceAction.ReplyNotification -> {
                val target = notifications.value.firstOrNull { it.key == action.notificationKey }
                if (target != null) {
                    actionExecutor.sendNotificationReply(target, action.replyText)
                } else {
                    Result.failure(IllegalStateException("Notification is no longer active."))
                }
            }
            is DeviceAction.ReadNotifications -> {
                if (actionExecutor.isNotificationListenerEnabled()) {
                    Result.success("Displayed recent notifications.")
                } else {
                    actionExecutor.openSystemSetting(AndroidSettingType.NOTIFICATION_ACCESS)
                }
            }
            is DeviceAction.OpenSettings -> actionExecutor.openSystemSetting(action.settingType)
            is DeviceAction.ToggleFlashlight -> {
                actionExecutor.setFlashlight(action.enable).also { res ->
                    if (res.isSuccess) _flashlightOn.value = action.enable
                }
            }
            is DeviceAction.WebSearch -> actionExecutor.openWebSearch(action.query)
            is DeviceAction.CreateReminder -> {
                addReminder(action.title, action.triggerAtMillis)
                Result.success("Reminder saved.")
            }
            is DeviceAction.FetchWeather -> {
                refreshWeather(action.city)
                Result.success("Refreshing weather for ${action.city}.")
            }
        }

        result.onSuccess { feedback ->
            if (messageId != null) markActionExecuted(messageId)
            _snackbarEvents.tryEmit(feedback)
        }.onFailure { err ->
            _snackbarEvents.tryEmit(err.localizedMessage ?: "Action could not be completed.")
        }
    }

    fun dismissAction(messageId: String) {
        updateAssistantMessage(messageId) { it.copy(pendingAction = null) }
    }

    private fun markActionExecuted(messageId: String) {
        updateAssistantMessage(messageId) { it.copy(actionExecuted = true) }
    }

    private fun updateAssistantMessage(id: String, transform: (ChatMessage) -> ChatMessage) {
        _messages.update { list ->
            list.map { if (it.id == id) transform(it) else it }
        }
    }

    fun clearSession() {
        activeAiJob?.cancel()
        _isThinking.value = false
        _lastErrorHeadline.value = null
        voiceController.stopSpeaking()
        _messages.value = listOf(
            ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = "New session started. Ask me anything in English, हिन्दी, or ସମ୍ବଲପୁରୀ.",
                language = settings.value.language,
                isSamplePreview = !aiRepository.isLiveFirebaseConnected
            )
        )
    }

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch { settingsStore.setLanguage(language) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoSpeak(enabled) }
    }

    fun toggleMute() {
        viewModelScope.launch {
            settingsStore.setMuted(!settings.value.isMuted)
        }
    }

    fun setVoiceVolume(volume: Float) {
        viewModelScope.launch { settingsStore.setVoiceVolume(volume) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { settingsStore.setSpeechRate(rate) }
    }

    fun setBackgroundStandby(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setBackgroundStandby(enabled)
            if (enabled) {
                BabyAssistantService.start(appContext)
                _snackbarEvents.tryEmit("Baby AI standby service started.")
            } else {
                BabyAssistantService.stop(appContext)
                _snackbarEvents.tryEmit("Baby AI standby service stopped.")
            }
        }
    }

    fun toggleFlashlightManual() {
        val next = !_flashlightOn.value
        executeAction(null, DeviceAction.ToggleFlashlight(next))
    }

    fun openSetting(settingType: AndroidSettingType) {
        executeAction(null, DeviceAction.OpenSettings(settingType))
    }

    fun launchApp(app: InstalledAppInfo) {
        executeAction(null, DeviceAction.OpenApp(app.packageName, app.appLabel))
    }

    fun sendNotificationQuickReply(notification: CapturedNotification, replyText: String) {
        if (replyText.isBlank()) return
        executeAction(
            null,
            DeviceAction.ReplyNotification(
                notificationKey = notification.key,
                sender = notification.senderTitle,
                appName = notification.appName,
                replyText = replyText.trim()
            )
        )
    }

    fun addReminder(title: String, triggerAtMillis: Long) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) {
                reminderDao.insert(
                    ReminderEntity(
                        title = cleanTitle,
                        triggerAtMillis = triggerAtMillis
                    )
                )
            }
            ReminderScheduler.schedule(appContext, id, cleanTitle, triggerAtMillis)
            _snackbarEvents.tryEmit("Reminder saved: $cleanTitle")
        }
    }

    fun toggleReminderCompleted(item: ReminderItem) {
        viewModelScope.launch(Dispatchers.IO) {
            reminderDao.setCompleted(item.id, !item.isCompleted)
        }
    }

    fun deleteReminder(item: ReminderItem) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                reminderDao.deleteById(item.id)
            }
            ReminderScheduler.cancel(appContext, item.id)
        }
    }

    fun refreshWeather(city: String = settings.value.defaultWeatherCity) {
        val targetCity = city.trim().ifBlank { "Sambalpur" }
        _isOnline.value = actionExecutor.isNetworkAvailable()
        if (!_isOnline.value) {
            _weatherState.value = WeatherUiState.Error("Offline: Connect to Wi-Fi or mobile data to refresh weather.")
            return
        }
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            settingsStore.setDefaultWeatherCity(targetCity)
            val result = withContext(Dispatchers.IO) {
                weatherRepository.fetchWeatherByCity(targetCity)
            }
            _weatherState.value = result.fold(
                onSuccess = { WeatherUiState.Success(it) },
                onFailure = { WeatherUiState.Error(it.localizedMessage ?: "Failed to fetch weather.") }
            )
        }
    }

    fun refreshWeatherFromLocation() {
        _isOnline.value = actionExecutor.isNetworkAvailable()
        if (!_isOnline.value) {
            _weatherState.value = WeatherUiState.Error("Offline: Unable to fetch weather right now.")
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            _snackbarEvents.tryEmit("Location permission not granted; showing city weather instead.")
            refreshWeather()
            return
        }
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val loc = runCatching {
            lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        }.getOrNull()

        if (loc == null) {
            refreshWeather()
            return
        }

        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            val res = withContext(Dispatchers.IO) {
                weatherRepository.fetchWeatherByCoordinates(loc.latitude, loc.longitude)
            }
            _weatherState.value = res.fold(
                onSuccess = { WeatherUiState.Success(it) },
                onFailure = { WeatherUiState.Error(it.localizedMessage ?: "Unable to fetch location weather.") }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.destroy()
    }
}
