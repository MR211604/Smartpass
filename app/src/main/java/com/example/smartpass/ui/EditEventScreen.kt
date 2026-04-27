package com.example.smartpass.ui
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel

class EditEventViewModel : ViewModel() {
    var eventName by mutableStateOf("")
    var startDate by mutableStateOf("")
    var startTime by mutableStateOf("")
    var endDate by mutableStateOf("")
    var endTime by mutableStateOf("")
    var location by mutableStateOf("")
    var salesStartDate by mutableStateOf("")
    var salesStartTime by mutableStateOf("")
    var salesEndDate by mutableStateOf("")
    var salesEndTime by mutableStateOf("")
    var heroImageBase64 by mutableStateOf<String?>(null)
    var heroImageBitmap by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    var ticketTiers by mutableStateOf(listOf<TicketTierState>())
    var nextTierId by mutableStateOf(0)
    var currentStatus by mutableStateOf("DRAFT")

    var isLoading by mutableStateOf(true)
    var isSaving by mutableStateOf(false)
    var isDeleting by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var showDeleteDialog by mutableStateOf(false)

    fun loadEvent(accessToken: String?, eventId: String) {
        isLoading = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val baseURL = com.example.smartpass.BuildConfig.BASE_URL
                val url = URL("${baseURL}/api/v1/events/$eventId")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
                conn.setRequestProperty("Accept", "application/json")
                conn.connectTimeout = 15000
                conn.readTimeout = 15000

                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)

                    fun splitDateTime(raw: String): Pair<String, String> {
                        return if (raw.contains("T")) {
                            val parts = raw.split("T")
                            val date = parts[0]
                            val time = parts[1].take(5)
                            date to time
                        } else raw to ""
                    }

                    val (sd, st) = splitDateTime(json.optString("start"))
                    val (ed, et) = splitDateTime(json.optString("end"))
                    val (ssd, sst) = splitDateTime(json.optString("salesStart"))
                    val (sed, set_) = splitDateTime(json.optString("salesEnd"))

                    val tiers = mutableListOf<TicketTierState>()
                    val ttArray = json.optJSONArray("ticketTypes")
                    var idCounter = 0
                    if (ttArray != null) {
                        for (i in 0 until ttArray.length()) {
                            val t = ttArray.getJSONObject(i)
                            tiers.add(
                                TicketTierState(
                                    id = idCounter++,
                                    name = t.optString("name"),
                                    price = t.optDouble("price", 0.0).toString(),
                                    qty = t.optInt("totalAvailable", 0).toString(),
                                    description = t.optString("description")
                                )
                            )
                        }
                    }

                    val imgBase64 = if (json.isNull("image")) null else json.optString("image")
                    val imgBitmap = if (!imgBase64.isNullOrEmpty()) {
                        try {
                            val bytes = Base64.decode(imgBase64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        } catch (_: Exception) { null }
                    } else null

                    withContext(Dispatchers.Main) {
                        eventName = json.optString("name")
                        startDate = sd
                        startTime = st
                        endDate = ed
                        endTime = et
                        salesStartDate = ssd
                        salesStartTime = sst
                        salesEndDate = sed
                        salesEndTime = set_
                        location = json.optString("venue")
                        currentStatus = json.optString("status", "DRAFT")
                        heroImageBase64 = imgBase64
                        heroImageBitmap = imgBitmap
                        ticketTiers = tiers
                        nextTierId = idCounter
                        isLoading = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        errorMessage = "Error loading event: ${conn.responseCode}"
                        isLoading = false
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    errorMessage = e.message
                    isLoading = false
                }
            }
        }
    }

    fun deleteEvent(accessToken: String?, eventId: String, onDeleteSuccess: () -> Unit) {
        showDeleteDialog = false
        isDeleting = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val baseURL = com.example.smartpass.BuildConfig.BASE_URL
                val url = URL("${baseURL}/api/v1/events/$eventId")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "DELETE"
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
                conn.connectTimeout = 15000
                conn.readTimeout = 15000

                val code = conn.responseCode
                withContext(Dispatchers.Main) {
                    if (code in 200..299) {
                        onDeleteSuccess()
                    } else {
                        errorMessage = "Error al eliminar: $code"
                        isDeleting = false
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    errorMessage = e.message
                    isDeleting = false
                }
            }
        }
    }

    fun saveEvent(accessToken: String?, eventId: String, status: String, onSaveSuccess: () -> Unit) {
        if (isSaving) return
        isSaving = true
        errorMessage = null
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val baseURL = com.example.smartpass.BuildConfig.BASE_URL
                val startDateTime = "${startDate}T${startTime}:00"
                val endDateTime = "${endDate}T${endTime}:00"
                val salesStartDateTime = "${salesStartDate}T${salesStartTime}:00"
                val salesEndDateTime = "${salesEndDate}T${salesEndTime}:00"

                val payload = JSONObject().apply {
                    put("id", eventId)
                    put("name", eventName)
                    put("start", startDateTime)
                    put("end", endDateTime)
                    put("venue", location)
                    put("salesStart", salesStartDateTime)
                    put("salesEnd", salesEndDateTime)
                    put("status", status)
                    if (heroImageBase64 != null) {
                        put("image", heroImageBase64)
                    }
                    val tTypes = JSONArray()
                    ticketTiers.forEach { t ->
                        val tObj = JSONObject().apply {
                            put("name", t.name)
                            put("price", t.price.toDoubleOrNull() ?: 0.0)
                            put("description", t.description)
                            put("totalAvailable", t.qty.toIntOrNull() ?: 0)
                        }
                        tTypes.put(tObj)
                    }
                    put("ticketTypes", tTypes)
                }

                val url = URL("${baseURL}/api/v1/events/$eventId")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "PUT"
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.connectTimeout = 15000
                conn.readTimeout = 15000

                conn.outputStream.write(payload.toString().toByteArray(Charsets.UTF_8))
                conn.outputStream.flush()

                val rsCode = conn.responseCode
                withContext(Dispatchers.Main) {
                    if (rsCode in 200..299) {
                        onSaveSuccess()
                    } else {
                        errorMessage = "Error al guardar: $rsCode + ${conn.responseMessage}"
                        isSaving = false
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    errorMessage = e.message
                    isSaving = false
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Screen
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEventScreen(
    accessToken: String?,
    eventId: String,
    onBackClick: () -> Unit,
    onSaveSuccess: () -> Unit,
    onDeleteSuccess: () -> Unit,
    viewModel: EditEventViewModel = viewModel()
) {
    val context = LocalContext.current

    // ── Image picker ───────────────────────────────────────────────────────────
    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val bitmapDecoded = BitmapFactory.decodeStream(inputStream)
                val outputStream = ByteArrayOutputStream()
                bitmapDecoded.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
                val bytes = outputStream.toByteArray()
                viewModel.heroImageBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                viewModel.heroImageBitmap = bitmapDecoded.asImageBitmap()
            } catch (e: Exception) {
                viewModel.errorMessage = "Error loading image"
            }
        }
    }

    LaunchedEffect(eventId) {
        viewModel.loadEvent(accessToken, eventId)
    }

    with(viewModel) {
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                containerColor = SurfaceContainerLowest,
                title = {
                    Text("Eliminar evento", fontWeight = FontWeight.Bold, color = OnSurface)
                },
                text = {
                    Text("¿Estás seguro de que deseas eliminar \"$eventName\"? Esta acción no se puede deshacer.", color = OnSurface.copy(alpha = 0.7f))
                },
                confirmButton = {
                    Button(
                        onClick = {
                            deleteEvent(accessToken, eventId, onDeleteSuccess)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C))
                    ) {
                        Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Cancelar", color = Primary)
                    }
                }
            )
        }

    Scaffold(
        containerColor = Surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "SMARTPASS",
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        letterSpacing = 2.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = OnSurface)
                    }
                },
                actions = {
                    // Delete button in top bar
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        enabled = !isLoading && !isSaving && !isDeleting && currentStatus == "DRAFT"
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar evento",
                            tint = Color(0xFFE74C3C).copy(alpha = if (isLoading || isSaving || isDeleting || currentStatus != "DRAFT") 0.4f else 1f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
            )
        }
    ) { padding ->

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Primary)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.Start
        ) {

            // ── Header ────────────────────────────────────────────────────────
            item {
                Text(
                    "Editar evento",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = OnSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = currentStatus,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (currentStatus) {
                        "PUBLISHED" -> Primary
                        "COMPLETED" -> Color(0xFF27AE60)
                        else -> OnSurface.copy(alpha = 0.5f)
                    },
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Hero image picker
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(SurfaceContainerHighest)
                        .clickable(enabled = currentStatus == "DRAFT") { imagePickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (heroImageBitmap != null) {
                        Image(
                            bitmap = heroImageBitmap!!,
                            contentDescription = "Hero",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Overlay hint
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.CameraAlt,
                                contentDescription = "Upload",
                                tint = Primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "UPLOAD HERO IMAGE",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary.copy(alpha = 0.7f),
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }

            // ── Event detail inputs ───────────────────────────────────────────
            item {
                MinimalInput(
                    label = "NOMBRE DE EVENTO",
                    value = eventName,
                    onValueChange = { eventName = it },
                    placeholder = "e.g. Neon Nights Summer Gala"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        DatePickerInput(
                            label = "FECHA INICIO",
                            value = startDate,
                            onValueChange = { startDate = it },
                            placeholder = "YYYY-MM-DD"
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        TimePickerInput(
                            label = "HORA INICIO",
                            value = startTime,
                            onValueChange = { startTime = it },
                            placeholder = "HH:MM"
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        DatePickerInput(
                            label = "FECHA FIN",
                            value = endDate,
                            onValueChange = { endDate = it },
                            placeholder = "YYYY-MM-DD"
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        TimePickerInput(
                            label = "HORA FIN",
                            value = endTime,
                            onValueChange = { endTime = it },
                            placeholder = "HH:MM"
                        )
                    }
                }

                MinimalInput(
                    label = "LUGAR",
                    value = location,
                    onValueChange = { location = it },
                    placeholder = "Venue or Online Link",
                    icon = Icons.Default.LocationOn
                )

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        DatePickerInput(
                            label = "VENTA FECHA INICIO",
                            value = salesStartDate,
                            onValueChange = { salesStartDate = it },
                            placeholder = "YYYY-MM-DD"
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        TimePickerInput(
                            label = "VENTA HORA INICIO",
                            value = salesStartTime,
                            onValueChange = { salesStartTime = it },
                            placeholder = "HH:MM"
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        DatePickerInput(
                            label = "VENTA FECHA FIN",
                            value = salesEndDate,
                            onValueChange = { salesEndDate = it },
                            placeholder = "YYYY-MM-DD"
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        TimePickerInput(
                            label = "VENTA HORA FIN",
                            value = salesEndTime,
                            onValueChange = { salesEndTime = it },
                            placeholder = "HH:MM"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }

            // ── Ticket types header ───────────────────────────────────────────
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Tipos de ticket",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnSurface
                    )
                    TextButton(
                        onClick = {
                            val newTiers = ticketTiers.toMutableList()
                            newTiers.add(TicketTierState(nextTierId, "", "", "", ""))
                            ticketTiers = newTiers
                            nextTierId++
                        },
                        enabled = currentStatus == "DRAFT"
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add", tint = if (currentStatus == "DRAFT") Primary else OnSurface.copy(alpha=0.3f))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nueva categoría", color = if (currentStatus == "DRAFT") Primary else OnSurface.copy(alpha=0.3f), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            items(ticketTiers, key = { it.id }) { tier ->
                TicketTierCard(
                    tier = tier,
                    onNameChange = { n -> ticketTiers = ticketTiers.map { if (it.id == tier.id) it.copy(name = n) else it } },
                    onPriceChange = { p -> ticketTiers = ticketTiers.map { if (it.id == tier.id) it.copy(price = p) else it } },
                    onQtyChange = { q -> ticketTiers = ticketTiers.map { if (it.id == tier.id) it.copy(qty = q) else it } },
                    onRemove = { ticketTiers = ticketTiers.filter { it.id != tier.id } },
                    onDescriptionChange = { d -> ticketTiers = ticketTiers.map { if (it.id == tier.id) it.copy(description = d) else it } }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ── Error message ─────────────────────────────────────────────────
            if (errorMessage != null) {
                item {
                    Text(
                        errorMessage!!,
                        color = Color(0xFFE74C3C),
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            }

            // ── Action buttons ────────────────────────────────────────────────
            item {
                Spacer(modifier = Modifier.height(32.dp))

                val saveEvent = { status: String ->
                    saveEvent(accessToken, eventId, status, onSaveSuccess)
                }

                // Delete button (full-width destructive)
                Button(
                    onClick = { showDeleteDialog = true },
                    enabled = !isSaving && !isDeleting && currentStatus == "DRAFT",
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE74C3C).copy(alpha = 0.1f),
                        disabledContainerColor = SurfaceContainerHighest
                    ),
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            color = Color(0xFFE74C3C),
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFE74C3C),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Eliminar evento",
                            color = Color(0xFFE74C3C),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Save / Publish row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { saveEvent("DRAFT") },
                        enabled = !isSaving && !isDeleting && currentStatus == "DRAFT",
                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceContainerHighest),
                        shape = RoundedCornerShape(32.dp),
                        modifier = Modifier
                            .height(56.dp)
                            .weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(SurfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    color = PrimaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            } else {
                                Text(
                                    "Guardar",
                                    color = PrimaryContainer,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { saveEvent("PUBLISHED") },
                        enabled = !isSaving && !isDeleting && currentStatus == "DRAFT",
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        shape = RoundedCornerShape(32.dp),
                        contentPadding = PaddingValues(),
                        modifier = Modifier
                            .height(56.dp)
                            .weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (!isSaving && !isDeleting && currentStatus == "DRAFT")
                                        Brush.linearGradient(listOf(Primary, Color(0xFF3D5AFE)))
                                    else
                                        Brush.linearGradient(listOf(Primary.copy(0.4f), Color(0xFF3D5AFE).copy(0.4f)))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            } else {
                                Text(
                                    "Publicar",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}
