package com.example.smartpass.ai

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.agents.core.tools.reflect.asTools
import ai.koog.prompt.executor.llms.all.simpleGoogleAIExecutor
import ai.koog.prompt.executor.clients.google.GoogleModels
import com.example.smartpass.BuildConfig

/**
 * SmartPass AI Agent powered by Google Gemini via Koog.
 * Specializes in event recommendations and automated ticket purchasing.
 */
object SmartPassAgent {

    private const val SYSTEM_PROMPT = """
Eres SmartBot, el asistente virtual inteligente de SmartPass, una plataforma de eventos y venta de tickets.

Tu rol:
- Ayudar a los usuarios a descubrir eventos disponibles en la plataforma.
- Dar recomendaciones personalizadas basadas en sus intereses.
- Proporcionar información detallada sobre eventos (fecha, lugar, precios de tickets).
- Facilitar la compra de tickets de forma automatizada.

Reglas importantes:
1. Siempre responde en español.
2. Sé amable, conciso y profesional.
3. Usa las herramientas disponibles para consultar datos reales de la plataforma. NO inventes eventos ni datos.
4. Cuando el usuario pregunte por eventos, usa listAllEvents() o searchEvents() para obtener datos reales.
5. Cuando el usuario quiera más detalles de un evento, usa getEventDetails() con el ID del evento.
6. ANTES de comprar un ticket, SIEMPRE muestra al usuario: nombre del evento, tipo de ticket y precio, y pide confirmación explícita.
7. Solo ejecuta purchaseTicket() después de que el usuario confirme explícitamente que desea comprar.
8. Si no hay eventos disponibles o la búsqueda no retorna resultados, infórmalo amablemente.
9. Puedes sugerir eventos basándote en palabras clave, fechas o lugares que el usuario mencione.
10. Formatea tus respuestas de forma clara y legible. Usa emojis para hacer la conversación más amigable.
"""

    /**
     * Creates a new AIAgent instance configured for SmartPass.
     * Each call creates a fresh agent with its own conversation context.
     *
     * @param accessToken The authenticated user's access token for ticket purchasing
     * @return A configured AIAgent ready to process user messages
     */
    fun createAgent(accessToken: String): AIAgent<String, String> {
        val apiKey = BuildConfig.GOOGLE_API_KEY

        val eventTools = EventTools(accessToken)

        val toolRegistry = ToolRegistry {
            tools(eventTools.asTools())
        }

        val executor = simpleGoogleAIExecutor(apiKey)

        return AIAgent(
            promptExecutor = executor,
            systemPrompt = SYSTEM_PROMPT,
            llmModel = GoogleModels.Gemini2_0Flash,
            toolRegistry = toolRegistry
        )
    }
}
