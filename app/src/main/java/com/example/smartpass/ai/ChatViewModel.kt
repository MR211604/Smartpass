package com.example.smartpass.ai

import ai.koog.agents.core.agent.AIAgent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(
    val content: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

class ChatViewModel : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var agent: AIAgent<String, String>? = null
    private var currentAccessToken: String? = null

    /**
     * Initializes (or re-initializes) the agent with the given access token.
     * Called when the chat screen is first displayed.
     */
    fun initialize(accessToken: String) {
        if (currentAccessToken != accessToken || agent == null) {
            currentAccessToken = accessToken
            agent = SmartPassAgent.createAgent(accessToken)

            // Add welcome message on first init
            if (_messages.value.isEmpty()) {
                _messages.value = listOf(
                    ChatMessage(
                        content = "¡Hola! 👋 Soy SmartBot, tu asistente de eventos. " +
                                "Puedo ayudarte a:\n\n" +
                                "🎵 Buscar eventos disponibles\n" +
                                "📋 Ver detalles y precios de tickets\n" +
                                "🎟️ Comprar tickets automáticamente\n\n" +
                                "¿En qué puedo ayudarte?",
                        isUser = false
                    )
                )
            }
        }
    }

    /**
     * Sends a user message to the AI agent and appends the response.
     */
    fun sendMessage(userMessage: String) {
        if (userMessage.isBlank() || _isLoading.value) return

        val currentAgent = agent ?: return

        // Add user message
        val updatedMessages = _messages.value + ChatMessage(content = userMessage, isUser = true)
        _messages.value = updatedMessages

        _isLoading.value = true

        viewModelScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    currentAgent.run(userMessage)
                }

                val assistantMessage = ChatMessage(
                    content = response,
                    isUser = false
                )
                _messages.value = _messages.value + assistantMessage
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error running agent", e)
                val errorMessage = ChatMessage(
                    content = "⚠️ Ocurrió un error al procesar tu mensaje. " +
                            "Por favor, intenta de nuevo.\n\n" +
                            "Detalle: ${e.localizedMessage ?: "Error desconocido"}",
                    isUser = false
                )
                _messages.value = _messages.value + errorMessage
            } finally {
                _isLoading.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        agent = null
    }
}
