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
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.TrendingUp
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

// ────────────────────────────────────────────────────────────────────────────────
// Data models
// ────────────────────────────────────────────────────────────────────────────────

data class OrganizerStats(
    val totalSalesAmount: Int,
    val totalTicketsValidated: Int,
    val totalEventsCreated: Int
)

data class DashboardEvent(
    val id: String,
    val name: String,
    val start: String,
    val end: String,
    val venue: String,
    val status: String,
    val image: String?
)

// ────────────────────────────────────────────────────────────────────────────────
// Screen
// ────────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    accessToken: String?,
    onProfileClick: () -> Unit = {},
    onTicketsClick: () -> Unit = {},
    onCreateEventClick: () -> Unit = {},
    onStartScanningClick: () -> Unit = {},
    onEventClick: (String) -> Unit = {},
    onViewAllEventsClick: () -> Unit = {}
) {
    var stats by remember { mutableStateOf<OrganizerStats?>(null) }
    var events by remember { mutableStateOf<List<DashboardEvent>>(emptyList()) }
    var isLoadingStats by remember { mutableStateOf(true) }
    var isLoadingEvents by remember { mutableStateOf(true) }
    val BaseURL = com.example.smartpass.BuildConfig.BASE_URL;


    // ── Fetch statistics ──────────────────────────────────────────────────────
    LaunchedEffect(accessToken) {
        if (accessToken != null) {
            isLoadingStats = true
            withContext(Dispatchers.IO) {
                try {
                    val url = URL(
                        "${BaseURL}/api/v1/statistics/organizer" +
                                "?startDate=2026-01-01T00:00:00Z&endDate=2026-12-31T23:59:59Z"
                    )
                    val connection = url.openConnection() as HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("Authorization", "Bearer $accessToken")
                    connection.setRequestProperty("Accept", "application/json")
                    connection.connectTimeout = 15000
                    connection.readTimeout = 15000

                    if (connection.responseCode == 200) {
                        val response = connection.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(response)
                        val loaded = OrganizerStats(
                            totalSalesAmount = json.optInt("totalSalesAmount", 0),
                            totalTicketsValidated = json.optInt("totalTicketsValidated", 0),
                            totalEventsCreated = json.optInt("totalEventsCreated", 0)
                        )
                        withContext(Dispatchers.Main) { stats = loaded }
                    }
                } catch (_: Exception) {
                    // silently ignore; UI handles null state
                } finally {
                    withContext(Dispatchers.Main) { isLoadingStats = false }
                }
            }
        } else {
            isLoadingStats = false
        }
    }

    // ── Fetch events ──────────────────────────────────────────────────────────
    LaunchedEffect(accessToken) {
        if (accessToken != null) {
            isLoadingEvents = true
            withContext(Dispatchers.IO) {
                try {
                    val url = URL("${BaseURL}/api/v1/events")
                    val connection = url.openConnection() as HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("Authorization", "Bearer $accessToken")
                    connection.setRequestProperty("Accept", "application/json")
                    connection.connectTimeout = 15000
                    connection.readTimeout = 15000

                    if (connection.responseCode == 200) {
                        val response = connection.inputStream.bufferedReader().use { it.readText() }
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
                    // silently ignore
                } finally {
                    withContext(Dispatchers.Main) { isLoadingEvents = false }
                }
            }
        } else {
            isLoadingEvents = false
        }
    }

    // ── UI ────────────────────────────────────────────────────────────────────
    Scaffold(
        containerColor = Surface,

        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "SMARTPASS",
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp,
                        color = OnSurface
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
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {

                // ── Hero header ───────────────────────────────────────────────
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Análisis\nde Desempeño",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnSurface,
                        lineHeight = 42.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Supervisa el ecosistema de tu evento en tiempo real.\nOptimiza tu crecimiento y gestiona asistentes sin problemas.",
                        fontSize = 14.sp,
                        color = OnSurface.copy(alpha = 0.55f),
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                }

                // ── Revenue card ──────────────────────────────────────────────
                item {
                    RevenueCard(
                        amount = stats?.totalSalesAmount,
                        isLoading = isLoadingStats
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // ── Validated tickets card ────────────────────────────────────
                item {
                    ValidatedTicketsCard(
                        count = stats?.totalTicketsValidated,
                        isLoading = isLoadingStats
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                }

                // ── Upcoming Events header ────────────────────────────────────
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Eventos próximos",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface
                        )
                        Text(
                            text = "Ver todos →",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Primary,
                            modifier = Modifier.clickable { onViewAllEventsClick() }
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // ── Event list ────────────────────────────────────────────────
                if (isLoadingEvents) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Primary)
                        }
                    }
                } else if (events.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(SurfaceContainerLowest)
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No upcoming events",
                                color = OnSurface.copy(alpha = 0.5f),
                                fontSize = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                } else {
                    items(2) { i ->
                        DashboardEventCard(
                            event = events[i],
                            onClick = { onEventClick(events[i].id) }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            // ── Bottom Nav (Organizer) ────────────────────────────────────────────
            OrganizerBottomNavBar(
                activeTab = "HOME",
                onTabSelected = { tab ->
                    when (tab) {
                        "EVENTS" -> onViewAllEventsClick()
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

// ────────────────────────────────────────────────────────────────────────────────
// Revenue card
// ────────────────────────────────────────────────────────────────────────────────

@Composable
private fun RevenueCard(amount: Int?, isLoading: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(SurfaceContainerLowest)
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column {
            Text(
                text = "RECAUDACIÓN TOTAL",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = OnSurface.copy(alpha = 0.5f),
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (isLoading) {
                CircularProgressIndicator(color = Primary, modifier = Modifier.size(32.dp))
            } else {
                Text(
                    text = "\$${amount ?: 0}.00",
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = OnSurface,
                    letterSpacing = (-1).sp
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.TrendingUp,
                    contentDescription = null,
                    tint = Color(0xFF2ECC71),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "últimos 30 días",
                    fontSize = 13.sp,
                    color = OnSurface.copy(alpha = 0.5f)
                )
            }
        }
    }
}

// ────────────────────────────────────────────────────────────────────────────────
// Validated tickets card
// ────────────────────────────────────────────────────────────────────────────────

@Composable
private fun ValidatedTicketsCard(count: Int?, isLoading: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(SurfaceContainerLowest)
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ConfirmationNumber,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (isLoading) {
                    CircularProgressIndicator(color = Primary, modifier = Modifier.size(28.dp))
                } else {
                    Text(
                        text = "${count ?: 0}",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnSurface
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "TICKETS VALIDADOS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface.copy(alpha = 0.5f),
                    letterSpacing = 1.sp
                )
            }

            // Mini bar chart decoration
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                listOf(0.4f, 0.6f, 0.5f, 0.8f, 0.65f).forEach { fraction ->
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .height((48 * fraction).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Primary.copy(alpha = 0.2f + fraction * 0.5f))
                    )
                }
            }
        }
    }
}

// ────────────────────────────────────────────────────────────────────────────────
// Event card for dashboard
// ────────────────────────────────────────────────────────────────────────────────

@Composable
private fun DashboardEventCard(event: DashboardEvent, onClick: () -> Unit) {
    val bitmap = remember(event.image) {
        if (!event.image.isNullOrEmpty()) {
            try {
                val bytes = Base64.decode(event.image, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) { null }
        } else null
    }

    // Parse month/day from start date
    val (monthLabel, dayLabel) = remember(event.start) {
        try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
            val date = parser.parse(event.start)
            if (date != null) {
                val month = SimpleDateFormat("MMM", Locale.getDefault()).format(date).uppercase()
                val day = SimpleDateFormat("dd", Locale.getDefault()).format(date)
                month to day
            } else "---" to "--"
        } catch (_: Exception) { "---" to "--" }
    }

    val timeLabel = remember(event.start) {
        try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
            val date = parser.parse(event.start)
            if (date != null)
                SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
            else ""
        } catch (_: Exception) { "" }
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLowest),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail with date badge
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                // Image or gradient placeholder
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Event Image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Primary.copy(alpha = 0.6f),
                                        PrimaryContainer.copy(alpha = 0.8f)
                                    )
                                )
                            )
                    )
                }
                // Date badge overlay
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 5.dp, vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(monthLabel, fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(dayLabel, fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = OnSurface.copy(alpha = 0.45f),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = event.venue,
                        fontSize = 12.sp,
                        color = OnSurface.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (timeLabel.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = OnSurface.copy(alpha = 0.45f),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = timeLabel,
                            fontSize = 12.sp,
                            color = OnSurface.copy(alpha = 0.55f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                // Status chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(
                            when (event.status) {
                                "PUBLISHED" -> Primary.copy(alpha = 0.12f)
                                "COMPLETED" -> Color(0xFF2ECC71).copy(alpha = 0.15f)
                                else -> SurfaceContainer
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = event.status,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (event.status) {
                            "PUBLISHED" -> Primary
                            "COMPLETED" -> Color(0xFF27AE60)
                            else -> OnSurface.copy(alpha = 0.6f)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            // Edit icon
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(SurfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = "View Event",
                    tint = OnSurface.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
