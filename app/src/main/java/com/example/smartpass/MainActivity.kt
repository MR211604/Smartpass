package com.example.smartpass

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.example.smartpass.ui.HomeScreen
import com.example.smartpass.ui.DashboardScreen
import com.example.smartpass.ui.OrganizerEventsScreen
import com.example.smartpass.ui.ProfileScreen
import com.example.smartpass.ui.TicketsScreen
import com.example.smartpass.ui.TicketDetail
import com.example.smartpass.ui.TicketDetailsScreen
import com.example.smartpass.ui.ChatScreen
import net.openid.appauth.*
import net.openid.appauth.connectivity.ConnectionBuilder
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed class Screen {
    object HOME : Screen()
    object DASHBOARD : Screen()
    object ORGANIZER_EVENTS : Screen()
    object TICKETS : Screen()
    object PROFILE : Screen()
    object CREATE_EVENT : Screen()
    object STAFF_SCAN : Screen()
    object CHAT : Screen()
    data class TICKET_DETAILS(val ticket: TicketDetail) : Screen()
    data class EVENT_DETAILS(val eventId: String) : Screen()
    data class EDIT_EVENT(val eventId: String) : Screen()
}

class MainActivity : AppCompatActivity() {

    private lateinit var authService: AuthorizationService
    private var authState: AuthState = AuthState()

    private var currentAccessToken by mutableStateOf<String?>(null)
    private var currentRefreshToken by mutableStateOf<String?>(null)
    private var currentScreen by mutableStateOf<Screen>(Screen.HOME)
    private var isOrganizer by mutableStateOf(false)
    private var isStaff by mutableStateOf(false)

    val keyCloakURL = com.example.smartpass.BuildConfig.BASE_KEYCLOAK_URL;

    private val authLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.let { intent ->
                val response = AuthorizationResponse.fromIntent(intent)
                val ex = AuthorizationException.fromIntent(intent)

                if (response != null) {
                    authState.update(response, ex)
                    exchangeAuthorizationCode(response)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Cambiar a Compose
        setContent {
            when (currentScreen) {
                Screen.HOME -> {
                    HomeScreen(
                        onProfileClick = {
                            if (currentAccessToken == null) {
                                startAuth()
                            } else {
                                currentScreen = Screen.PROFILE
                            }
                        },
                        onTicketsClick = {
                            if (currentAccessToken == null) {
                                startAuth()
                            } else {
                                currentScreen = Screen.TICKETS
                            }
                        },
                        onEventClick = { eventId ->
                            currentScreen = Screen.EVENT_DETAILS(eventId)
                        },
                        isStaff = isStaff,
                        onScanClick = { currentScreen = Screen.STAFF_SCAN },
                        accessToken = currentAccessToken,
                        onChatClick = {
                            if (currentAccessToken == null) {
                                startAuth()
                            } else {
                                currentScreen = Screen.CHAT
                            }
                        }
                    )
                }
                Screen.DASHBOARD -> {
                    DashboardScreen(
                        accessToken = currentAccessToken,
                        onProfileClick = { currentScreen = Screen.PROFILE },
                        onTicketsClick = { currentScreen = Screen.TICKETS },
                        onCreateEventClick = { currentScreen = Screen.CREATE_EVENT },
                        onStartScanningClick = { currentScreen = Screen.TICKETS },
                        onEventClick = { eventId ->
                            currentScreen = Screen.EDIT_EVENT(eventId)
                        },
                        onViewAllEventsClick = { currentScreen = Screen.ORGANIZER_EVENTS }
                    )
                }
                Screen.ORGANIZER_EVENTS -> {
                    OrganizerEventsScreen(
                        accessToken = currentAccessToken,
                        onDashboardClick = { currentScreen = Screen.DASHBOARD },
                        onProfileClick = { currentScreen = Screen.PROFILE },
                        onCreateEventClick = { currentScreen = Screen.CREATE_EVENT },
                        onEventClick = { eventId ->
                            currentScreen = Screen.EDIT_EVENT(eventId)
                        }
                    )
                }
                Screen.PROFILE -> {
                    ProfileScreen(
                        accessToken = currentAccessToken,
                        onLoginClick = { startAuth() },
                        onLogoutClick = { performLogout() },
                        onBackClick = {
                            currentScreen = if (isOrganizer) Screen.DASHBOARD else Screen.HOME
                        },
                        onTicketsClick = {
                            if (currentAccessToken == null) {
                                startAuth()
                            } else {
                                currentScreen = Screen.TICKETS
                            }
                        },
                        onCreateEventClick = { currentScreen = Screen.CREATE_EVENT },
                        isOrganizer = isOrganizer,
                        onEventsClick = { currentScreen = Screen.ORGANIZER_EVENTS },
                        isStaff = isStaff,
                        onScanClick = { currentScreen = Screen.STAFF_SCAN }
                    )
                }
                Screen.CREATE_EVENT -> {
                    com.example.smartpass.ui.CreateEventScreen(
                        accessToken = currentAccessToken,
                        onBackClick = {
                            currentScreen = if (isOrganizer) Screen.DASHBOARD else Screen.PROFILE
                        },
                        onPublishSuccess = {
                            currentScreen = if (isOrganizer) Screen.DASHBOARD else Screen.PROFILE
                        }
                    )
                }
                Screen.TICKETS -> {
                    TicketsScreen(
                        accessToken = currentAccessToken,
                        onProfileClick = { currentScreen = Screen.PROFILE },
                        onHomeClick = {
                            currentScreen = if (isOrganizer) Screen.DASHBOARD else Screen.HOME
                        },
                        onTicketDetailsClick = { ticket -> currentScreen = Screen.TICKET_DETAILS(ticket) },
                        isStaff = isStaff,
                        onScanClick = { currentScreen = Screen.STAFF_SCAN }
                    )
                }
                is Screen.TICKET_DETAILS -> {
                    TicketDetailsScreen(
                        ticket = (currentScreen as Screen.TICKET_DETAILS).ticket,
                        accessToken = currentAccessToken,
                        onBackClick = { currentScreen = Screen.TICKETS }
                    )
                }
                is Screen.EVENT_DETAILS -> {
                    com.example.smartpass.ui.EventDetailScreen(
                        accessToken = currentAccessToken,
                        eventId = (currentScreen as Screen.EVENT_DETAILS).eventId,
                        onBackClick = {
                            currentScreen = if (isOrganizer) Screen.DASHBOARD else Screen.HOME
                        },
                        onProfileClick = {
                            if (currentAccessToken == null) {
                                startAuth()
                            } else {
                                currentScreen = Screen.PROFILE
                            }
                        }
                    )
                }
                Screen.STAFF_SCAN -> {
                    com.example.smartpass.ui.StaffScanScreen(
                        accessToken = currentAccessToken,
                        onHomeClick = { currentScreen = Screen.HOME },
                        onProfileClick = { currentScreen = Screen.PROFILE },
                        onScanClick = { currentScreen = Screen.STAFF_SCAN },
                        onTicketsClick = { currentScreen = Screen.TICKETS }
                    )
                }
                is Screen.EDIT_EVENT -> {
                    com.example.smartpass.ui.EditEventScreen(
                        accessToken = currentAccessToken,
                        eventId = (currentScreen as Screen.EDIT_EVENT).eventId,
                        onBackClick = {
                            currentScreen = Screen.ORGANIZER_EVENTS
                        },
                        onSaveSuccess = {
                            currentScreen = Screen.ORGANIZER_EVENTS
                        },
                        onDeleteSuccess = {
                            currentScreen = Screen.ORGANIZER_EVENTS
                        }
                    )
                }
                Screen.CHAT -> {
                    ChatScreen(
                        accessToken = currentAccessToken ?: "",
                        onBackClick = { currentScreen = Screen.HOME }
                    )
                }
            }
        }

        val appAuthConfig = AppAuthConfiguration.Builder()
            .setConnectionBuilder(ConnectionBuilderForTesting)
            .build()

        authService = AuthorizationService(this, appAuthConfig)
    }

    private fun startAuth() {
        val serviceConfig = AuthorizationServiceConfiguration(
            Uri.parse("${keyCloakURL}/realms/event-ticket-platform/protocol/openid-connect/auth"),
            Uri.parse("${keyCloakURL}/realms/event-ticket-platform/protocol/openid-connect/token")
        )

        val clientId = "event-ticket-platform-app"
        val redirectUri = Uri.parse("com.example.smartpass://oauth2redirect")

        val authRequest = AuthorizationRequest.Builder(
            serviceConfig,
            clientId,
            ResponseTypeValues.CODE,
            redirectUri
        ).setScope("openid profile email").build()

        val authIntent = authService.getAuthorizationRequestIntent(authRequest)
        authLauncher.launch(authIntent)
    }

    private fun exchangeAuthorizationCode(response: AuthorizationResponse) {
        authService.performTokenRequest(
            response.createTokenExchangeRequest()
        ) { tokenResponse, ex ->
            authState.update(tokenResponse, ex)
            if (tokenResponse != null) {
                currentAccessToken = tokenResponse.accessToken
                currentRefreshToken = tokenResponse.refreshToken
                val token = tokenResponse.accessToken
                if (token != null) {
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val url = URL("${keyCloakURL}/realms/event-ticket-platform/protocol/openid-connect/userinfo")
                            val conn = url.openConnection() as HttpURLConnection
                            conn.requestMethod = "GET"
                            conn.setRequestProperty("Authorization", "Bearer $token")
                            conn.connectTimeout = 15000
                            conn.readTimeout = 15000
                            var organizer = false
                            var staff = false
                            if (conn.responseCode == 200) {
                                val body = conn.inputStream.bufferedReader().use { it.readText() }
                                val json = JSONObject(body)
                                if (json.has("realm_access")) {
                                    val roles = json.getJSONObject("realm_access").optJSONArray("roles")
                                    if (roles != null) {
                                        for (i in 0 until roles.length()) {
                                            when (roles.getString(i)) {
                                                "ROLE_ORGANIZER" -> organizer = true
                                                "ROLE_STAFF" -> staff = true
                                            }
                                        }
                                    }
                                }
                            }
                            withContext(Dispatchers.Main) {
                                isOrganizer = organizer
                                isStaff = staff
                                currentScreen = when {
                                    organizer -> Screen.DASHBOARD
                                    staff -> Screen.STAFF_SCAN
                                    else -> Screen.PROFILE
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("Auth", "Error detecting organizer role", e)
                            withContext(Dispatchers.Main) {
                                currentScreen = Screen.PROFILE
                            }
                        }
                    }
                } else {
                    currentScreen = Screen.PROFILE
                }
            } else {
                Log.e("Auth", "Error al intercambiar token", ex)
            }
        }
    }

    private fun performLogout() {
        val refreshToken = currentRefreshToken
        if (refreshToken != null) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val url = URL("${keyCloakURL}/realms/event-ticket-platform/protocol/openid-connect/logout")
                    val connection = url.openConnection() as HttpURLConnection
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")

                    val postData = "client_id=event-ticket-platform-app&refresh_token=$refreshToken"
                    connection.outputStream.write(postData.toByteArray(Charsets.UTF_8))

                    val responseCode = connection.responseCode
                    Log.d("Auth", "Logout response code: $responseCode")
                } catch (e: Exception) {
                    Log.e("Auth", "Error al cerrar sesion", e)
                }

                withContext(Dispatchers.Main) {
                    currentAccessToken = null
                    currentRefreshToken = null
                    isOrganizer = false
                    isStaff = false
                    currentScreen = Screen.HOME
                }
            }
        } else {
            currentAccessToken = null
            currentRefreshToken = null
            isOrganizer = false
            isStaff = false
            currentScreen = Screen.HOME
        }
    }

    private fun refreshAccessToken() {
        val refreshToken = currentRefreshToken ?: return

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val url = URL("${keyCloakURL}/realms/event-ticket-platform/protocol/openid-connect/token")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")

                val postData = "client_id=event-ticket-platform-app&grant_type=refresh_token&refresh_token=$refreshToken"
                connection.outputStream.write(postData.toByteArray(Charsets.UTF_8))

                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(response)
                    val newAccessToken = json.optString("access_token")
                    val newRefreshToken = json.optString("refresh_token", refreshToken)

                    withContext(Dispatchers.Main) {
                        if (newAccessToken.isNotEmpty()) {
                            currentAccessToken = newAccessToken
                        }
                        if (newRefreshToken.isNotEmpty()) {
                            currentRefreshToken = newRefreshToken
                        }
                    }
                } else {
                    Log.e("Auth", "Failed to refresh token: ${connection.responseCode}")
                }
            } catch (e: Exception) {
                Log.e("Auth", "Error refreshing token", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        authService.dispose()
    }
}

object ConnectionBuilderForTesting : ConnectionBuilder {
    override fun openConnection(uri: Uri): HttpURLConnection {
        val connection = URL(uri.toString()).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.instanceFollowRedirects = false
        return connection
    }
}
