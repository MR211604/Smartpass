package com.example.smartpass.ai

import ai.koog.agents.core.tools.annotations.Tool
import ai.koog.agents.core.tools.annotations.LLMDescription
import ai.koog.agents.core.tools.reflect.ToolSet
import com.example.smartpass.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * ToolSet that provides the Koog AI agent with the ability to:
 * - Search and list published events
 * - Get detailed event information (including ticket types and prices)
 * - Purchase tickets on behalf of the authenticated user
 */
@LLMDescription("Herramientas para consultar eventos publicados en SmartPass y comprar tickets")
class EventTools(private val accessToken: String) : ToolSet {

    private val baseUrl = BuildConfig.BASE_URL

    @Tool
    @LLMDescription("Lista todos los eventos publicados disponibles en la plataforma. Retorna nombre, fecha, lugar e ID de cada evento.")
    fun listAllEvents(): String {
        return try {
            val url = URL("$baseUrl/api/v1/published-events")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            if (connection.responseCode == 200) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonObject = JSONObject(response)
                val jsonArray = jsonObject.getJSONArray("content")

                val events = StringBuilder()
                for (i in 0 until jsonArray.length()) {
                    val event = jsonArray.getJSONObject(i)
                    events.appendLine(
                        "- ID: ${event.optString("id")}, " +
                        "Nombre: ${event.optString("name")}, " +
                        "Inicio: ${event.optString("start")}, " +
                        "Fin: ${event.optString("end")}, " +
                        "Lugar: ${event.optString("venue")}"
                    )
                }
                if (events.isEmpty()) "No hay eventos disponibles actualmente." else events.toString()
            } else {
                "Error al obtener eventos: código ${connection.responseCode}"
            }
        } catch (e: Exception) {
            "Error de conexión al obtener eventos: ${e.message}"
        }
    }

    @Tool
    @LLMDescription("Busca eventos publicados por nombre o término de búsqueda. Retorna eventos que coincidan con la consulta.")
    fun searchEvents(
        @LLMDescription("Término de búsqueda para filtrar eventos por nombre") query: String
    ): String {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("$baseUrl/api/v1/published-events?q=$encoded")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            if (connection.responseCode == 200) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonObject = JSONObject(response)
                val jsonArray = jsonObject.getJSONArray("content")

                if (jsonArray.length() == 0) {
                    return "No se encontraron eventos que coincidan con '$query'."
                }

                val events = StringBuilder("Eventos encontrados para '$query':\n")
                for (i in 0 until jsonArray.length()) {
                    val event = jsonArray.getJSONObject(i)
                    events.appendLine(
                        "- ID: ${event.optString("id")}, " +
                        "Nombre: ${event.optString("name")}, " +
                        "Inicio: ${event.optString("start")}, " +
                        "Fin: ${event.optString("end")}, " +
                        "Lugar: ${event.optString("venue")}"
                    )
                }
                events.toString()
            } else {
                "Error al buscar eventos: código ${connection.responseCode}"
            }
        } catch (e: Exception) {
            "Error de conexión al buscar eventos: ${e.message}"
        }
    }

    @Tool
    @LLMDescription("Obtiene información detallada de un evento específico, incluyendo tipos de tickets disponibles con precios y descripción. Usa esto para dar recomendaciones de tickets al usuario.")
    fun getEventDetails(
        @LLMDescription("El ID del evento del cual obtener detalles") eventId: String
    ): String {
        return try {
            val url = URL("$baseUrl/api/v1/published-events/$eventId")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            if (connection.responseCode == 200) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)

                val details = StringBuilder()
                details.appendLine("=== Detalles del Evento ===")
                details.appendLine("Nombre: ${json.optString("name")}")
                details.appendLine("Inicio: ${json.optString("start")}")
                details.appendLine("Fin: ${json.optString("end")}")
                details.appendLine("Lugar: ${json.optString("venue")}")

                val ticketTypes = json.optJSONArray("ticketTypes")
                if (ticketTypes != null && ticketTypes.length() > 0) {
                    details.appendLine("\nTipos de tickets disponibles:")
                    for (i in 0 until ticketTypes.length()) {
                        val tt = ticketTypes.getJSONObject(i)
                        details.appendLine(
                            "  - ID: ${tt.optString("id")}, " +
                            "Nombre: ${tt.optString("name")}, " +
                            "Precio: $${tt.optDouble("price", 0.0)}, " +
                            "Descripción: ${tt.optString("description")}"
                        )
                    }
                } else {
                    details.appendLine("\nNo hay tipos de tickets configurados para este evento.")
                }

                details.toString()
            } else {
                "Error al obtener detalles del evento: código ${connection.responseCode}"
            }
        } catch (e: Exception) {
            "Error de conexión al obtener detalles: ${e.message}"
        }
    }

    @Tool
    @LLMDescription("Compra un ticket para un evento. Requiere el ID del evento y el ID del tipo de ticket. IMPORTANTE: Siempre confirma con el usuario antes de ejecutar esta acción, mostrándole el nombre del evento, tipo de ticket y precio.")
    fun purchaseTicket(
        @LLMDescription("El ID del evento para el cual comprar el ticket") eventId: String,
        @LLMDescription("El ID del tipo de ticket que se desea comprar") ticketTypeId: String
    ): String {
        return try {
            val url = URL("$baseUrl/api/v1/events/$eventId/ticket-types/$ticketTypeId/tickets")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            val responseCode = connection.responseCode
            if (responseCode in 200..299) {
                "✅ ¡Compra exitosa! Tu ticket ha sido adquirido correctamente. Puedes verlo en la sección 'Mis Tickets' de la aplicación."
            } else {
                val errorBody = try {
                    connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                } catch (_: Exception) { "" }
                "❌ Error al comprar el ticket (código $responseCode). $errorBody. Puede que el ticket no esté disponible o hubo un problema con la autenticación."
            }
        } catch (e: Exception) {
            "❌ Error de conexión al intentar comprar el ticket: ${e.message}"
        }
    }
}
