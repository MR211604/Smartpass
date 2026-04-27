package com.example.smartpass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import android.util.Log
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.CancellationException

data class TicketDetail(
    val id: String,
    val status: String,
    val typeName: String,
    val eventName: String,
    val eventVenue: String,
    val eventStart: String,
    val image: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketsScreen(
    accessToken: String?,
    onProfileClick: () -> Unit,
    onHomeClick: () -> Unit,
    onTicketDetailsClick: (TicketDetail) -> Unit,
    isStaff: Boolean = false,
    onScanClick: () -> Unit = {}
) {
    var tickets by remember { mutableStateOf<List<TicketDetail>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val BaseURL = com.example.smartpass.BuildConfig.BASE_URL;

    LaunchedEffect(accessToken) {
        if (accessToken == null) return@LaunchedEffect
        
        withContext(Dispatchers.IO) {
            try {
                val url = URL("${BaseURL}/api/v1/tickets")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.setRequestProperty("Authorization", "Bearer $accessToken")
                connection.setRequestProperty("Accept", "application/json")
                connection.connectTimeout = 15000
                connection.readTimeout = 15000

                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    val jsonObject = JSONObject(response)
                    val jsonArray = jsonObject.getJSONArray("content")
                    
                    val fetchJobs = (0 until jsonArray.length()).map { i ->
                        val item = jsonArray.getJSONObject(i)
                        val id = item.optString("id")
                        val typeName = item.optJSONObject("ticketType")?.optString("name") ?: "Reg"
                        
                        async {
                            var eventName = "Unknown"
                            var eventVenue = "Unknown"
                            var eventStart = ""
                            var status = item.optString("status", "PURCHASED")
                            var image: String? = null
                            var eventStatus = ""
                            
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
                                    val ticketStatus = detailJson.optString("status", "")
                                    if (ticketStatus == "PURCHASED") {
                                        eventName = detailJson.optString("eventName", eventName)
                                        eventVenue = detailJson.optString("eventVenue", eventVenue)
                                        eventStart = detailJson.optString("eventStart", eventStart)
                                        status = detailJson.optString("status", status)
                                        image = if (detailJson.isNull("image")) null else detailJson.optString("image")
                                        eventStatus = detailJson.optString("eventStatus", "")
                                    }
                                } else {
                                    Log.e("TicketsScreen", "Detail API Error code: ${detailConn.responseCode} with token: ${accessToken}")
                                }
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                Log.e("TicketsScreen", "API Error on Detail loop", e)
                            }
                            
                            if (eventStatus == "PUBLISHED") {
                                TicketDetail(id, status, typeName, eventName, eventVenue, eventStart, image)
                            } else null
                        }
                    }
                    
                    val details = fetchJobs.awaitAll().filterNotNull()
                    withContext(Dispatchers.Main) {
                        tickets = details
                        isLoading = false
                    }
                } else {
                    Log.e("TicketsScreen", "API connection Error code: ${connection.responseCode} with token: ${accessToken}")
                    withContext(Dispatchers.Main) { isLoading = false }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("TicketsScreen", "API Error", e)
                withContext(Dispatchers.Main) { isLoading = false }
            }
        }
    }

    Scaffold(
        containerColor = Surface,
        topBar = {
            TopAppBar(
                title = { Text("SMARTPASS", fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp, color = OnSurface) },
                actions = {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SurfaceContainer)
                            .clickable(onClick = onProfileClick)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = "Profile", tint = OnSurface.copy(alpha = 0.5f))
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Tus tickets", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = OnSurface)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isLoading) "Loading..." else "${tickets.size} experiencias próximas",
                            fontSize = 16.sp,
                            color = OnSurface.copy(alpha = 0.7f)
                        )
                    }
                }

                if (isLoading) {
                    item {
                        CircularProgressIndicator(modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally))
                    }
                } else {
                    items(tickets) { ticket ->
                        TicketCard(ticket = ticket, onTicketDetailsClick = onTicketDetailsClick)
                    }
                }
                item { Spacer(modifier = Modifier.height(100.dp)) }
            }

            if (isStaff) {
                StaffBottomNavBar(
                    activeTab = "TICKETS",
                    onTabSelected = { tab ->
                        when (tab) {
                            "HOME" -> onHomeClick()
                            "PROFILE" -> onProfileClick()
                            "SCAN" -> onScanClick()
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else {
                SharedBottomNavBar(
                    activeTab = "TICKETS",
                    onTabSelected = { tab ->
                        if (tab == "HOME") onHomeClick()
                        if (tab == "PROFILE") onProfileClick()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
fun TicketCard(ticket: TicketDetail, onTicketDetailsClick: (TicketDetail) -> Unit) {
    val bitmap = remember(ticket.image) {
        if (!ticket.image.isNullOrEmpty()) {
            try {
                val imageBytes = Base64.decode(ticket.image, Base64.DEFAULT)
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
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(PrimaryContainer) // Placeholder image
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Event Image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Primary)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        "ACCESO ${ticket.typeName}".uppercase(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = ticket.eventName,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface,
                    lineHeight = 30.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Fecha: " + formatDate(ticket.eventStart),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = { onTicketDetailsClick(ticket) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    Text("Ver detalles", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}
