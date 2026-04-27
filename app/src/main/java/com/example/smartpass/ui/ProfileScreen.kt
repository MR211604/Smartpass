package com.example.smartpass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

data class UserProfile(
    val name: String,
    val email: String,
    val givenName: String?,
    val familyName: String?,
    val isOrganizer: Boolean = false
)

data class PastEvent(
    val title: String,
    val date: String,
    val image: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    accessToken: String?,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onTicketsClick: () -> Unit = {},
    onCreateEventClick: () -> Unit = {},
    isOrganizer: Boolean = false,
    onEventsClick: () -> Unit = {},
    isStaff: Boolean = false,
    onScanClick: () -> Unit = {}
) {
    var userProfile by remember { mutableStateOf<UserProfile?>(null) }
    var pastEvents by remember { mutableStateOf<List<PastEvent>>(emptyList()) }
    var totalTickets by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val BaseURL = com.example.smartpass.BuildConfig.BASE_URL;
    val KeycloakURL = com.example.smartpass.BuildConfig.BASE_KEYCLOAK_URL;


    LaunchedEffect(accessToken) {
        if (accessToken != null) {
            isLoading = true
            error = null
            withContext(Dispatchers.IO) {
                try {
                    val url = URL("${KeycloakURL}/realms/event-ticket-platform/protocol/openid-connect/userinfo")
                    val connection = url.openConnection() as HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("Authorization", "Bearer $accessToken")
                    connection.connectTimeout = 15000
                    connection.readTimeout = 15000

                    if (connection.responseCode == 200) {
                        val response = connection.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(response)
                        
                        var isOrganizer = false
                        if (json.has("realm_access")) {
                            val realmAccess = json.getJSONObject("realm_access")
                            if (realmAccess.has("roles")) {
                                val roles = realmAccess.getJSONArray("roles")
                                for (i in 0 until roles.length()) {
                                    if (roles.getString(i) == "ROLE_ORGANIZER") {
                                        isOrganizer = true
                                        break
                                    }
                                }
                            }
                        }

                        userProfile = UserProfile(
                            name = json.optString("name", "Unknown Name"),
                            email = json.optString("email", "No Email"),
                            givenName = if (json.has("given_name")) json.getString("given_name") else null,
                            familyName = if (json.has("family_name")) json.getString("family_name") else null,
                            isOrganizer = isOrganizer
                        )
                    } else {
                        error = "Failed to fetch profile: ${connection.responseCode}"
                    }

                    // Fetch past events
                    if (userProfile?.isOrganizer == true) {
                        val eventsUrl = URL("${BaseURL}/api/v1/events")
                        val eventsConn = eventsUrl.openConnection() as HttpURLConnection
                        eventsConn.requestMethod = "GET"
                        eventsConn.setRequestProperty("Authorization", "Bearer $accessToken")
                        eventsConn.setRequestProperty("Accept", "application/json")
                        eventsConn.connectTimeout = 15000
                        eventsConn.readTimeout = 15000

                        if (eventsConn.responseCode == 200) {
                            val eventsRes = eventsConn.inputStream.bufferedReader().use { it.readText() }
                            val eventsArray = try {
                                JSONObject(eventsRes).getJSONArray("content")
                            } catch (e: Exception) {
                                org.json.JSONArray(eventsRes)
                            }

                            val list = mutableListOf<PastEvent>()
                            for (i in 0 until eventsArray.length()) {
                                val item = eventsArray.getJSONObject(i)
                                if (item.optString("status") == "COMPLETED") {
                                    val title = item.optString("name", "Unknown")
                                    val dateStr = item.optString("start", "")
                                    val image = if (item.isNull("image")) null else item.optString("image")
                                    list.add(PastEvent(title, dateStr, image))
                                }
                            }
                            pastEvents = list
                        }
                    } else {
                        val ticketsUrl = URL("${BaseURL}/api/v1/tickets")
                        val ticketsConn = ticketsUrl.openConnection() as HttpURLConnection
                        ticketsConn.requestMethod = "GET"
                        ticketsConn.setRequestProperty("Authorization", "Bearer $accessToken")
                        ticketsConn.setRequestProperty("Accept", "application/json")
                        ticketsConn.connectTimeout = 15000
                        ticketsConn.readTimeout = 15000

                        if (ticketsConn.responseCode == 200) {
                            val ticketsRes = ticketsConn.inputStream.bufferedReader().use { it.readText() }
                            val ticketsJson = JSONObject(ticketsRes)
                            val contentArray = ticketsJson.getJSONArray("content")
                            
                            withContext(Dispatchers.Main) {
                                totalTickets = contentArray.length()
                            }

                            val fetchJobs = (0 until contentArray.length()).map { i ->
                                val item = contentArray.getJSONObject(i)
                                val id = item.optString("id")
                                
                                async {
                                    try {
                                        val detailUrl = URL("${BaseURL}/api/v1/tickets/$id")
                                        val detailConn = detailUrl.openConnection() as HttpURLConnection
                                        detailConn.requestMethod = "GET"
                                        detailConn.setRequestProperty("Authorization", "Bearer $accessToken")
                                        detailConn.setRequestProperty("Accept", "application/json")
                                        detailConn.connectTimeout = 15000
                                        detailConn.readTimeout = 15000
                                        
                                        if (detailConn.responseCode == 200) {
                                            val detailRes = detailConn.inputStream.bufferedReader().use { it.readText() }
                                            val detailJson = JSONObject(detailRes)
                                            val eventStatus = detailJson.optString("eventStatus", "")
                                            
                                            if (eventStatus == "COMPLETED") {
                                                val title = detailJson.optString("eventName", "Unknown")
                                                val dateStr = detailJson.optString("eventStart", "")
                                                val image = if (detailJson.isNull("image")) null else detailJson.optString("image")
                                                return@async PastEvent(title, dateStr, image)
                                            }
                                        }
                                    } catch (e: Exception) {
                                        // ignore individual fail
                                    }
                                    null
                                }
                            }
                            
                            val pastEventsList = fetchJobs.awaitAll().filterNotNull()
                            pastEvents = pastEventsList
                        }
                    }
                    
                } catch (e: Exception) {
                    error = e.message
                } finally {
                    isLoading = false
                }
            }
        } else {
            userProfile = null
        }
    }

    Scaffold(
        containerColor = Surface,
        topBar = {
            TopAppBar(
                title = { Text("Perfil de usuario", fontWeight = FontWeight.Bold, color = OnSurface) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Primary)
                    }
                },
                actions = {
                    IconButton(onClick = onLogoutClick) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout", tint = Primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (accessToken == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Welcome to SMARTPASS", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Sign in to access your profile, tickets, and past events.", color = OnSurface.copy(alpha = 0.6f), textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = onLoginClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        shape = RoundedCornerShape(32.dp),
                        modifier = Modifier.padding(horizontal = 32.dp).fillMaxWidth().height(56.dp)
                    ) {
                        Text("Log In with Keycloak", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else if (isLoading) {
                Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Primary)
                }
            } else if (error != null) {
                Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text(error ?: "Error", color = Color.Red, textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item { Spacer(modifier = Modifier.height(24.dp)) }

                    // Profile Image
                    item {
                        ProfileImageComponent()
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // User Info
                    item {
                        Text(userProfile?.name ?: "No Name", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = OnSurface)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(userProfile?.email ?: "No Email", fontSize = 16.sp, color = OnSurface.copy(alpha = 0.6f))
                        Spacer(modifier = Modifier.height(32.dp))
                    }

                    // Stats Cards
                    item {
                        if (userProfile?.isOrganizer == true) {
                            Button(
                                onClick = { onCreateEventClick() },
                                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                                shape = RoundedCornerShape(32.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                            ) {
                                Text("Añadir Evento", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            StatCard("TICKETS", totalTickets.toString(), Modifier.fillMaxWidth())
                        }
                        Spacer(modifier = Modifier.height(40.dp))
                    }

                    item {
                        if (userProfile?.isOrganizer != true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "EVENTOS ASISTIDOS",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface.copy(alpha = 0.7f),
                                    letterSpacing = 1.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    if (userProfile?.isOrganizer != true) {
                        if (pastEvents.isEmpty()) {
                            item {
                                Text("Sin eventos asistidos.", color = OnSurface.copy(alpha = 0.6f))
                                Spacer(modifier = Modifier.height(100.dp))
                            }
                        } else {
                            items(pastEvents.size) { i ->
                                val event = pastEvents[i]
                                val defaultColor = if (i % 2 == 0) Color(0xFF89B3D9) else Color(0xFF6A9DF0)
                                PastEventCard(event.title, formatDateString(event.date), defaultColor, event.image)
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                            item { Spacer(modifier = Modifier.height(100.dp)) }
                        }
                    }

                }
            }

            // Bottom Navigation
            when {
                isOrganizer -> OrganizerBottomNavBar(
                    activeTab = "PROFILE",
                    onTabSelected = { tab ->
                        when (tab) {
                            "HOME" -> onBackClick()
                            "EVENTS" -> onEventsClick()
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
                isStaff -> StaffBottomNavBar(
                    activeTab = "PROFILE",
                    onTabSelected = { tab ->
                        when (tab) {
                            "HOME" -> onBackClick()
                            "SCAN" -> onScanClick()
                            "TICKETS" -> onTicketsClick()
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
                else -> SharedBottomNavBar(
                    activeTab = "PROFILE",
                    onTabSelected = { tab ->
                        if (tab == "HOME") onBackClick()
                        if (tab == "TICKETS") onTicketsClick()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
fun ProfileImageComponent() {
    Box(
        modifier = Modifier.size(130.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(130.dp)
                .clip(CircleShape)
                .background(SurfaceContainerLowest),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Person, contentDescription = null, tint = OnSurface.copy(alpha = 0.3f), modifier = Modifier.size(80.dp))
            // Here you would use AsyncImage for real pictures
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(32.dp))
            .background(SurfaceContainerLowest)
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnSurface.copy(alpha = 0.6f), letterSpacing = 1.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Primary)
    }
}

fun formatDateString(dateStr: String): String {
    if (dateStr.isEmpty()) return ""
    return try {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
        val date = format.parse(dateStr)
        val outFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        if (date != null) outFormat.format(date) else dateStr
    } catch (e: Exception) {
        dateStr
    }
}

@Composable
fun PastEventCard(title: String, date: String, fallbackColor: Color, imageBase64: String?) {
    val bitmap = remember(imageBase64) {
        if (!imageBase64.isNullOrEmpty()) {
            try {
                val imageBytes = Base64.decode(imageBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        } else null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLowest),
        shape = RoundedCornerShape(32.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().height(160.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(fallbackColor.copy(alpha = 0.5f))
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Event Image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = OnSurface.copy(alpha = 0.5f), modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(date, fontSize = 12.sp, color = OnSurface.copy(alpha = 0.6f))
                }
            }
        }
    }
}
