package com.example.smartpass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import java.text.SimpleDateFormat
import java.util.Locale

val Primary = Color(0xFF183CE6)
val PrimaryContainer = Color(0xFF3D5AFE)
val Surface = Color(0xFFF8F9FC)
val SurfaceContainerLowest = Color(0xFFFFFFFF)
val SurfaceContainer = Color(0xFFEDEEF1)
val OnSurface = Color(0xFF191C1E)

data class Event(
    val id: String,
    val name: String,
    val start: String,
    val end: String,
    val venue: String,
    val image: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onProfileClick: () -> Unit = {},
    onTicketsClick: () -> Unit = {},
    onEventClick: (String) -> Unit = {},
    isStaff: Boolean = false,
    onScanClick: () -> Unit = {},
    accessToken: String? = null,
    onChatClick: () -> Unit = {}
) {
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val BaseURL = com.example.smartpass.BuildConfig.BASE_URL

    // Search state
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Event>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }


    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val url = URL("${BaseURL}/api/v1/published-events")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"

                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    val jsonObject = JSONObject(response)
                    val jsonArray = jsonObject.getJSONArray("content")
                    val loadedEvents = mutableListOf<Event>()
                    for (i in 0 until jsonArray.length()) {
                        val json = jsonArray.getJSONObject(i)
                        loadedEvents.add(
                            Event(
                                id = json.optString("id"),
                                name = json.optString("name"),
                                start = json.optString("start"),
                                end = json.optString("end"),
                                venue = json.optString("venue"),
                                image = if (json.isNull("image")) null else json.optString("image")
                            )
                        )
                    }
                    withContext(Dispatchers.Main) {
                        events = loadedEvents
                        isLoading = false
                    }
                } else {
                    withContext(Dispatchers.Main) { isLoading = false }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) { isLoading = false }
            }
        }
    }

    // Debounced search effect
    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            isSearchActive = false
            return@LaunchedEffect
        }
        isSearching = true
        isSearchActive = true
        delay(500L) // debounce
        withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(searchQuery, "UTF-8")
                val url = URL("${BaseURL}/api/v1/published-events?q=${encoded}")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    val jsonObject = JSONObject(response)
                    val jsonArray = jsonObject.getJSONArray("content")
                    val results = mutableListOf<Event>()
                    for (i in 0 until jsonArray.length()) {
                        val json = jsonArray.getJSONObject(i)
                        results.add(
                            Event(
                                id = json.optString("id"),
                                name = json.optString("name"),
                                start = json.optString("start"),
                                end = json.optString("end"),
                                venue = json.optString("venue"),
                                image = if (json.isNull("image")) null else json.optString("image")
                            )
                        )
                    }
                    withContext(Dispatchers.Main) {
                        searchResults = results
                        isSearching = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        searchResults = emptyList()
                        isSearching = false
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    searchResults = emptyList()
                    isSearching = false
                }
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
        },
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
                    Spacer(modifier = Modifier.height(8.dp))
                    SearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onClear = {
                            searchQuery = ""
                            searchResults = emptyList()
                            isSearchActive = false
                        }
                    )
                }

                // Search results section
                if (isSearchActive) {
                    if (isSearching) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp,
                                    color = Primary
                                )
                            }
                        }
                    } else if (searchResults.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No se encontraron eventos",
                                    color = OnSurface.copy(alpha = 0.5f),
                                    fontSize = 14.sp
                                )
                            }
                        }
                    } else {
                        item {
                            SectionHeader("Resultados", "${searchResults.size} encontrados")
                        }
                        items(searchResults) { event ->
                            Box(modifier = Modifier.clickable { onEventClick(event.id) }) {
                                SearchResultCard(event)
                            }
                        }
                    }
                }

                if (isLoading) {
                    item {
                        CircularProgressIndicator(modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally))
                    }
                } else {
                    if (events.isNotEmpty()) {
                        item {
                            SectionHeader("Destacados", null)
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(modifier = Modifier.clickable { onEventClick(events.first().id) }) {
                                FeaturedCard(events.first())
                            }
                        }

                        if (events.size > 1) {
                            item {
                                SectionHeader("Próximamente", null)
                            }
                            items(events.drop(1)) { event ->
                                Box(modifier = Modifier.clickable { onEventClick(event.id) }) {
                                    UpcomingCard(event)
                                }
                            }
                        }
                    }
                }
                
                item { Spacer(modifier = Modifier.height(100.dp)) }
            }

            // Glassmorphism Bottom Navigation Mock
            if (isStaff) {
                StaffBottomNavBar(
                    activeTab = "HOME",
                    onTabSelected = { tab ->
                        when (tab) {
                            "PROFILE" -> onProfileClick()
                            "SCAN" -> onScanClick()
                            "TICKETS" -> onTicketsClick()
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )
            } else {
                SharedBottomNavBar(
                    activeTab = "HOME",
                    onTabSelected = { tab ->
                        if (tab == "PROFILE") onProfileClick()
                        if (tab == "TICKETS") onTicketsClick()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )
            }

            // Chatbot FAB — visible only for authenticated non-staff users (ATTENDEE)
            if (accessToken != null && !isStaff) {
                FloatingActionButton(
                    onClick = onChatClick,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 24.dp, bottom = 100.dp)
                        .navigationBarsPadding(),
                    containerColor = PrimaryContainer,
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SmartToy,
                        contentDescription = "Abrir SmartBot",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text("Buscar eventos...", color = OnSurface.copy(alpha = 0.5f), fontSize = 16.sp)
        },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = "Buscar", tint = OnSurface.copy(alpha = 0.5f))
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = OnSurface.copy(alpha = 0.5f))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = SurfaceContainer,
            unfocusedContainerColor = SurfaceContainer,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = Primary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun SearchResultCard(event: Event) {
    val bitmap = remember(event.image) {
        if (!event.image.isNullOrEmpty()) {
            try {
                val imageBytes = Base64.decode(event.image, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLowest),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Gray)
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
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    event.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSurface,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    event.venue,
                    fontSize = 12.sp,
                    color = OnSurface.copy(alpha = 0.6f),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    formatDate(event.start),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Primary
                )
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, action: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = OnSurface)
        if (action != null) {
            Text(text = action, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Primary)
        }
    }
}

fun formatDate(dateString: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
        val formatter = SimpleDateFormat("MMM dd, yyyy - HH:mm", Locale.getDefault())
        val date = parser.parse(dateString)
        date?.let { formatter.format(it) } ?: dateString
    } catch (_: Exception) {
        dateString
    }
}

@Composable
fun FeaturedCard(event: Event) {
    val bitmap = remember(event.image) {
        if (!event.image.isNullOrEmpty()) {
            try {
                val imageBytes = Base64.decode(event.image, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(Color.Gray) // Background if no image / null background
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
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
        )
        
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Primary)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("EVENTO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(event.name, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = 34.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                Text(formatDate(event.start), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(event.venue, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
        }
    }
}

@Composable
fun UpcomingCard(event: Event) {
    val bitmap = remember(event.image) {
        if (!event.image.isNullOrEmpty()) {
            try {
                val imageBytes = Base64.decode(event.image, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLowest),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp) // Flat per design system
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(Color.Gray) // Placeholder for AsyncImage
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
            
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(event.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceContainer)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("EVENTO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Primary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(event.venue, fontSize = 12.sp, color = OnSurface.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(formatDate(event.start), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                }
            }
        }
    }
}
