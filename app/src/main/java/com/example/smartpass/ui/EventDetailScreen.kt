package com.example.smartpass.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat

data class EventDetailResponse(
    val id: String,
    val name: String,
    val start: String,
    val end: String,
    val venue: String,
    val image: String?,
    val ticketTypes: List<TicketTypeDetail>
)

data class TicketTypeDetail(
    val id: String,
    val name: String,
    val price: Double,
    val description: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    accessToken: String?, 
    eventId: String, 
    onBackClick: () -> Unit = {},
    onProfileClick: () -> Unit = {}
) {
    var eventDetail by remember { mutableStateOf<EventDetailResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    
    // Ticket quantities map: TicketTypeId -> Quantity
    var ticketQuantities by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    
    var isPurchasing by remember { mutableStateOf(false) }
    var purchaseMessage by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val BaseURL = com.example.smartpass.BuildConfig.BASE_URL;


    LaunchedEffect(eventId) {
        withContext(Dispatchers.IO) {
            try {
                val url = URL("${BaseURL}/api/v1/published-events/$eventId")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"

                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(response)
                    
                    val ticketTypesArray = json.optJSONArray("ticketTypes")
                    val ticketTypes = mutableListOf<TicketTypeDetail>()
                    if (ticketTypesArray != null) {
                        for (i in 0 until ticketTypesArray.length()) {
                            val ttObj = ticketTypesArray.getJSONObject(i)
                            ticketTypes.add(
                                TicketTypeDetail(
                                    id = ttObj.optString("id"),
                                    name = ttObj.optString("name"),
                                    price = ttObj.optDouble("price", 0.0),
                                    description = ttObj.optString("description")
                                )
                            )
                        }
                    }

                    val loadedDetail = EventDetailResponse(
                        id = json.optString("id"),
                        name = json.optString("name"),
                        start = json.optString("start"),
                        end = json.optString("end"),
                        venue = json.optString("venue"),
                        image = if (json.isNull("image")) null else json.optString("image"),
                        ticketTypes = ticketTypes
                    )
                    
                    withContext(Dispatchers.Main) {
                        eventDetail = loadedDetail
                        // Initialize quantities
                        val initialQuantities = mutableMapOf<String, Int>()
                        ticketTypes.forEach { initialQuantities[it.id] = 0 }
                        ticketQuantities = initialQuantities
                        isLoading = false
                    }
                } else {
                    withContext(Dispatchers.Main) { isLoading = false }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { isLoading = false }
            }
        }
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val event = eventDetail ?: return

    val totalAmount = event.ticketTypes.sumOf { (ticketQuantities[it.id] ?: 0) * it.price }
    val totalTickets = event.ticketTypes.sumOf { ticketQuantities[it.id] ?: 0 }

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 50
        }
    }
    val topBarContainerColor by animateColorAsState(
        targetValue = if (isScrolled) Surface else Color.Transparent,
        label = "topBarContainerColor"
    )

    Scaffold(
        containerColor = Surface,
        topBar = {
            TopAppBar(
                title = { Text("SMARTPASS", fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp, color = OnSurface) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Menu", tint = OnSurface)
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Transparent)
                            .clickable { onProfileClick() }
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = "Profile", tint = OnSurface.copy(alpha = 0.5f))
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = topBarContainerColor)
            )
        },
        bottomBar = {
            // Glassmorphism Bottom Bar Mock
            if(totalTickets > 0) {
                 Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(24.dp)
                ) {
                    Button(
                        onClick = { 
                            if (accessToken.isNullOrEmpty()) {
                                onProfileClick()
                            } else {
                                coroutineScope.launch {
                                    isPurchasing = true
                                    val deferreds = ticketQuantities.flatMap { (ticketTypeId, quantity) ->
                                        List(quantity) {
                                            async(Dispatchers.IO) {
                                                try {
                                                    val url = URL("${BaseURL}/api/v1/events/$eventId/ticket-types/$ticketTypeId/tickets")
                                                    val connection = url.openConnection() as HttpURLConnection
                                                    connection.requestMethod = "POST"
                                                    connection.setRequestProperty("Authorization", "Bearer $accessToken")
                                                    connection.responseCode in 200..299
                                                } catch(e: Exception) {
                                                    false
                                                }
                                            }
                                        }
                                    }
                                    val results = deferreds.awaitAll()
                                    val successful = results.count { it }
                                    val total = results.size
                                    isPurchasing = false
                                    
                                    if (successful == total && total > 0) {
                                        purchaseMessage = "¡Compra exitosa! Has adquirido $successful entrada(s)."
                                        ticketQuantities = ticketQuantities.mapValues { 0 }
                                    } else {
                                        purchaseMessage = "Se compraron $successful de $total entradas. Verifica tu conexión o disponibilidad."
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        shape = RoundedCornerShape(32.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryContainer)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = "Buy", tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Comprar tickets", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                            Text("$${String.format(Locale.US, "%.2f", totalAmount)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
            } else {
                 Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(24.dp)
                ) {
                    Button(
                        onClick = { /* Buy tickets action disabled */ },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        shape = RoundedCornerShape(32.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryContainer.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = "Buy", tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Seleccionar Tickets", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                            Text("$0.00", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding() + 24.dp), // add space for bottom bar
        ) {
            item {
                EventHeader(event)
            }
            
            item {
                Spacer(modifier = Modifier.height(24.dp))
                EventInfoCards(event)
            }
            
            item {
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = "Seleccionar Tickets",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            items(event.ticketTypes) { ticket ->
                val quantity = ticketQuantities[ticket.id] ?: 0
                val isDark = ticket.name.contains("VIP", ignoreCase = true) || ticket.price > 150.0

                TicketTypeCard(
                    ticketType = ticket,
                    quantity = quantity,
                    isDark = isDark, // Applying a dark card style for premium tickets as per image design
                    onQuantityChange = { newQuantity ->
                        if(newQuantity >= 0) {
                            val newMap = ticketQuantities.toMutableMap()
                            newMap[ticket.id] = newQuantity
                            ticketQuantities = newMap
                        }
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
    
    if (isPurchasing) {
        AlertDialog(
            onDismissRequest = { /* No permitir cancelar mientras procesa */ },
            confirmButton = { },
            title = { Text("Procesando compra") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text("Comprando entradas...")
                }
            }
        )
    }

    purchaseMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { purchaseMessage = null },
            confirmButton = {
                TextButton(onClick = { purchaseMessage = null }) {
                    Text("Aceptar")
                }
            },
            title = { Text("Resultado de la Compra") },
            text = { Text(message) }
        )
    }
}

@Composable
fun EventHeader(event: EventDetailResponse) {
    val bitmap = remember(event.image) {
        if (!event.image.isNullOrEmpty()) {
            try {
                val imageBytes = Base64.decode(event.image, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        } else null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(500.dp) // Large header as per design
            .background(Color.Gray) // Placeholder
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Event Image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        
        // Gradient overlay to fade into background (Surface)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Surface.copy(alpha = 0.2f), Surface.copy(alpha = 0.6f), Surface),
                        startY = 300f
                    )
                )
        )
        
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Primary)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("EXCLUSIVE EXPERIENCE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = event.name.uppercase(),
                fontSize = 40.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                color = OnSurface
            )
        }
    }
}

@Composable
fun EventInfoCards(event: EventDetailResponse) {
    Column(
        modifier = Modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Date & Time
        InfoCard(
            icon = Icons.Default.DateRange,
            label = "FECHA Y HORA",
            title = formatDateMain(event.start),
            subtitle = "Doors open at ${formatTime(event.start)}"
        )
        
        // Location
        InfoCard(
            icon = Icons.Default.LocationOn,
            label = "LUGAR",
            title = event.venue,
            subtitle = "San salvador" // Placeholder if city not in venue
        )
        
        // Safety
        InfoCard(
            icon = Icons.Default.CheckCircle,
            label = "SEGURIDAD",
            title = "Evento verificado",
            subtitle = "Entrada segura y Staff VIP"
        )
    }
}

@Composable
fun InfoCard(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, title: String, subtitle: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLowest),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(label, color = OnSurface.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text(title, color = OnSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, color = OnSurface.copy(alpha = 0.6f), fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun TicketTypeCard(ticketType: TicketTypeDetail, quantity: Int, isDark: Boolean, onQuantityChange: (Int) -> Unit) {
    val containerColor = if (isDark) OnSurface else SurfaceContainerLowest
    val textColor = if (isDark) Surface else OnSurface
    val subtitleColor = if (isDark) Surface.copy(alpha = 0.7f) else OnSurface.copy(alpha = 0.6f)
    val counterBg = if (isDark) Color.White.copy(alpha = 0.1f) else SurfaceContainer

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(32.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(counterBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star, // Use local icon as placeholder
                            contentDescription = "Ticket",
                            tint = if (isDark) Color.White else Primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                             Text(ticketType.name, color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                             if(isDark) {
                                 Spacer(modifier = Modifier.width(8.dp))
                                 Box(
                                     modifier = Modifier
                                         .clip(RoundedCornerShape(8.dp))
                                         .background(Color(0xFFE65100))
                                         .padding(horizontal = 6.dp, vertical = 2.dp)
                                 ) {
                                     Text("LIMITED", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                 }
                             }
                        }
                       
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(ticketType.description, color = subtitleColor, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$${String.format(Locale.US, "%.2f", ticketType.price)}", color = textColor, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                
                // Counter
                Row(
                    modifier = Modifier
                        .background(counterBg, RoundedCornerShape(24.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onQuantityChange(quantity - 1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Text("-", color = if (isDark) Color.White else Primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    
                    Text(
                        quantity.toString(),
                        color = textColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    
                    IconButton(
                        onClick = { onQuantityChange(quantity + 1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Text("+", color = if (isDark) Color.White else Primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

fun formatDateMain(dateString: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
        val formatter = SimpleDateFormat("MMM dd, yyyy", Locale.US)
        val date = parser.parse(dateString)
        date?.let { formatter.format(it) } ?: dateString
    } catch (e: Exception) {
        dateString
    }
}

fun formatTime(dateString: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
        val formatter = SimpleDateFormat("h:mm a", Locale.US)
        val date = parser.parse(dateString)
        date?.let { formatter.format(it) } ?: dateString
    } catch (e: Exception) {
        dateString
    }
}
