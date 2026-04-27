package com.example.smartpass.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

// ─────────────────────────────────────────────────────────────────────────────
// Filter tabs definition
// ─────────────────────────────────────────────────────────────────────────────

private enum class EventFilter(val label: String) {
    ALL("Todos"),
    DRAFTS("Borradores"),
    PAST("Finalizados")
}

// ─────────────────────────────────────────────────────────────────────────────
// Screen
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizerEventsScreen(
    accessToken: String?,
    onDashboardClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onCreateEventClick: () -> Unit = {},
    onEventClick: (String) -> Unit = {}
) {
    var events by remember { mutableStateOf<List<DashboardEvent>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var activeFilter by remember { mutableStateOf(EventFilter.ALL) }
    val BaseURL = com.example.smartpass.BuildConfig.BASE_URL;


    // ── Fetch events ──────────────────────────────────────────────────────────
    LaunchedEffect(accessToken) {
        if (accessToken != null) {
            isLoading = true
            withContext(Dispatchers.IO) {
                try {
                    val url = URL("${BaseURL}/api/v1/events")
                    val conn = url.openConnection() as HttpURLConnection
                    conn.requestMethod = "GET"
                    conn.setRequestProperty("Authorization", "Bearer $accessToken")
                    conn.setRequestProperty("Accept", "application/json")
                    conn.connectTimeout = 15000
                    conn.readTimeout = 15000

                    if (conn.responseCode == 200) {
                        val response = conn.inputStream.bufferedReader().use { it.readText() }
                        val jsonArray = JSONObject(response).getJSONArray("content")
                        val list = mutableListOf<DashboardEvent>()
                        for (i in 0 until jsonArray.length()) {
                            val item = jsonArray.getJSONObject(i)
                            list.add(
                                DashboardEvent(
                                    id = item.optString("id"),
                                    name = item.optString("name"),
                                    start = item.optString("start"),
                                    end = item.optString("end"),
                                    venue = item.optString("venue"),
                                    status = item.optString("status"),
                                    image = if (item.isNull("image")) null else item.optString("image")
                                )
                            )
                        }
                        withContext(Dispatchers.Main) { events = list }
                    }
                } catch (_: Exception) {
                    // silently ignore; list stays empty
                } finally {
                    withContext(Dispatchers.Main) { isLoading = false }
                }
            }
        } else {
            isLoading = false
        }
    }

    // ── Filtered list ─────────────────────────────────────────────────────────
    val filteredEvents = remember(events, activeFilter) {
        when (activeFilter) {
            EventFilter.ALL -> events
            EventFilter.DRAFTS -> events.filter { it.status == "DRAFT" }
            EventFilter.PAST -> events.filter { it.status == "COMPLETED" }
        }
    }

    Scaffold(
        containerColor = Surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Tus eventos",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = Primary
                    )
                },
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
                        Icon(
                            Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = OnSurface.copy(alpha = 0.5f)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
            )
        },
        floatingActionButton = {
            Box(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 72.dp)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Primary, PrimaryContainer)
                        )
                    )
                    .clickable { onCreateEventClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Create Event",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {

                // ── Filter chips ──────────────────────────────────────────────
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EventFilter.entries.forEach { filter ->
                            FilterChip(
                                label = filter.label,
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter }
                            )
                        }
                    }
                }

                // ── Content ───────────────────────────────────────────────────
                if (isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Primary)
                        }
                    }
                } else if (filteredEvents.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 32.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(SurfaceContainerLowest)
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No se encontraron eventos",
                                color = OnSurface.copy(alpha = 0.5f),
                                fontSize = 15.sp
                            )
                        }
                    }
                } else {
                    items(filteredEvents.size) { i ->
                        OrganizerEventCard(
                            event = filteredEvents[i],
                            onClick = { onEventClick(filteredEvents[i].id) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(120.dp)) }
                }
            }

            // ── Bottom Nav (Organizer mode) ────────────────────────────────────
            OrganizerBottomNavBar(
                activeTab = "EVENTS",
                onTabSelected = { tab ->
                    when (tab) {
                        "HOME" -> onDashboardClick()
                        "PROFILE" -> onProfileClick()
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Filter chip component
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(if (selected) Primary else SurfaceContainerLowest)
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else OnSurface.copy(alpha = 0.6f)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Event card for the organizer events list
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun OrganizerEventCard(event: DashboardEvent, onClick: () -> Unit) {
    val bitmap = remember(event.image) {
        if (!event.image.isNullOrEmpty()) {
            try {
                val bytes = Base64.decode(event.image, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) { null }
        } else null
    }

    val dateHeader = remember(event.start) {
        try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
            val date = parser.parse(event.start)
            if (date != null) {
                val month = SimpleDateFormat("MMM dd", Locale.getDefault()).format(date)
                val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
                "$month • $time"
            } else event.start
        } catch (_: Exception) { event.start }
    }

    // Status visual config
    val (statusColor, statusBg, statusLabel) = when (event.status) {
        "PUBLISHED" -> Triple(Color.White, Primary, "PUBLISHED")
        "DRAFT" -> Triple(Color.White, Color(0xFF555555), "DRAFT")
        "COMPLETED" -> Triple(Color.White, Color(0xFFE74C3C), "COMPLETED")
        else -> Triple(OnSurface.copy(0.7f), SurfaceContainer, event.status)
    }


    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .clickable { onClick() }
    ) {
        // ── Image area ────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
        ) {
            // Placeholder gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1A1A2E), Color(0xFF16213E))
                        )
                    )
            )
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Event cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Gradient overlay for text legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.3f))
                        )
                    )
            )

            // Status badge top-left
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(statusBg)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            if (event.status == "DRAFT") {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar evento",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // ── Info area ─────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(SurfaceContainerLowest)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Column {
                // Date + price row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = dateHeader,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Event name
                Text(
                    text = event.name,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = OnSurface,
                    lineHeight = 26.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Venue row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = event.venue,
                        fontSize = 13.sp,
                        color = OnSurface.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
