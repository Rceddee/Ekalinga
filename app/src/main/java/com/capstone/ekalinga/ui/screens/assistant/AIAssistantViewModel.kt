package com.capstone.ekalinga.ui.screens.assistant

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.ChatController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.ChatMessage
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

private const val TAG = "AIAssistantViewModel"

@HiltViewModel
class AIAssistantViewModel @Inject constructor(
    private val chatController: ChatController,
    private val notificationController: NotificationController,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val currentUser: StateFlow<User?> = chatController.currentUserProfile

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _sendError = MutableStateFlow<String?>(null)
    val sendError: StateFlow<String?> = _sendError.asStateFlow()

    private val _showClearDialog = MutableStateFlow(false)
    val showClearDialog: StateFlow<Boolean> = _showClearDialog.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _unreadNotificationsCount = MutableStateFlow(0)
    val unreadNotificationsCount: StateFlow<Int> = _unreadNotificationsCount.asStateFlow()

    val suggestedPrompts: List<String> = chatController.getSuggestedPrompts()

    private var messagesJob: Job? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    init {
        initTts()
        observeCurrentUserAndMessages()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(Locale.getDefault())
                    if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                        isTtsReady = true
                    }
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            _speakingMessageId.value = null
                        }
                        override fun onError(utteranceId: String?) {
                            _speakingMessageId.value = null
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech: ${e.message}", e)
        }
    }

    private fun observeCurrentUserAndMessages() {
        viewModelScope.launch {
            chatController.currentUserProfile.collectLatest { user ->
                val uid = user?.id ?: chatController.currentUserId
                if (uid != null) {
                    loadMessagesForUser(uid)
                } else {
                    messagesJob?.cancel()
                    _messages.value = emptyList()
                }
                
                // Observe unread notifications
                if (uid != null) {
                    launch {
                        notificationController.getUnreadCount(uid).collectLatest { count ->
                            _unreadNotificationsCount.value = count
                        }
                    }
                }
            }
        }
    }

    private fun loadMessagesForUser(uid: String) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            chatController.getMessages(uid).collectLatest { list ->
                if (list.isEmpty()) {
                    _messages.value = listOf(chatController.createWelcomeMessage(uid))
                } else {
                    _messages.value = list
                }
            }
        }
    }

    fun getActiveUserId(): String? {
        return chatController.currentUserId
            ?: currentUser.value?.id
    }

    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }

    fun sendMessage(customPrompt: String? = null) {
        val textToSend = (customPrompt ?: _inputText.value).trim()
        if (textToSend.isEmpty()) return

        val uid = getActiveUserId()
        if (uid.isNullOrBlank()) {
            _sendError.value = "Sign in again before sending a message."
            return
        }
        _inputText.value = ""
        _isLoading.value = true

        viewModelScope.launch {
            try {
                chatController.sendMessage(uid, textToSend).onFailure { error ->
                    _inputText.value = textToSend
                    _sendError.value = error.localizedMessage ?: "Couldn't send your message. Please try again."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sending message: ${e.message}", e)
                _inputText.value = textToSend
                _sendError.value = "Couldn't send your message. Please try again."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearSendError() {
        _sendError.value = null
    }

    fun toggleSpeak(messageId: String, text: String) {
        if (!isTtsReady || tts == null) return

        if (_speakingMessageId.value == messageId) {
            tts?.stop()
            _speakingMessageId.value = null
        } else {
            tts?.stop()
            _speakingMessageId.value = messageId
            // Clean markdown syntax for smoother verbal delivery
            val spokenText = text
                .replace(Regex("""\[([^]]+)]\([^)]+\)"""), "$1") // Remove markdown links but keep text
                .replace(Regex("[*#_`•]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, messageId)
        }
    }

    fun requestClearChat() {
        _showClearDialog.value = true
    }

    fun dismissClearChat() {
        _showClearDialog.value = false
    }

    fun confirmClearChat() {
        _showClearDialog.value = false
        tts?.stop()
        _speakingMessageId.value = null

        val uid = getActiveUserId() ?: return
        viewModelScope.launch {
            chatController.clearChat(uid)
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.e(TAG, "Error shutting down TTS: ${e.message}", e)
        }
    }
}
