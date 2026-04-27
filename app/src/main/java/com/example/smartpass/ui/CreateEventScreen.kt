package com.example.smartpass.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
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
import androidx.compose.ui.graphics.ImageBitmap

val SurfaceContainerHighest = Color(0xFFE3E5E8)

data class TicketTierState(
    val id: Int,
    val name: String,
    val price: String,
    val qty: String,
    val description: String
)

class CreateEventViewModel : ViewModel() {
    var heroImageBase64 by mutableStateOf<String?>(null)
        private set
    var heroImageBitmap by mutableStateOf<ImageBitmap?>(null)
        private set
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
    var ticketTiers by mutableStateOf(listOf(
        TicketTierState(0, "General", "50.0", "1000", "Entrada general de pie"),
        TicketTierState(1, "VIP", "120.0", "200", "Ubicación en primera fila")
    ))
    var nextTierId by mutableStateOf(2)
    
    var isPublishing by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)

    fun onImageSelected(base64: String?, bitmap: ImageBitmap?, error: String?) {
        heroImageBase64 = base64
        heroImageBitmap = bitmap
        errorMessage = error
    }

    fun reset() {
        heroImageBase64 = null
        heroImageBitmap = null
        eventName = ""
        startDate = ""
        startTime = ""
        endDate = ""
        endTime = ""
        location = ""
        salesStartDate = ""
        salesStartTime = ""
        salesEndDate = ""
        salesEndTime = ""
        ticketTiers = listOf(
            TicketTierState(0, "General", "50.0", "1000", "Entrada general de pie"),
            TicketTierState(1, "VIP", "120.0", "200", "Ubicación en primera fila")
        )
        nextTierId = 2
        isPublishing = false
        errorMessage = null
    }

    fun saveEvent(accessToken: String?, status: String, onSuccess: () -> Unit) {
        if (isPublishing) return
        isPublishing = true
        errorMessage = null
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val baseURL = com.example.smartpass.BuildConfig.BASE_URL
                val startDateTime = "${startDate}T${startTime}:00"
                val endDateTime = "${endDate}T${endTime}:00"
                val salesStartDateTime = "${salesStartDate}T${salesStartTime}:00"
                val salesEndDateTime = "${salesEndDate}T${salesEndTime}:00"

                val payload = JSONObject().apply {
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

                val url = URL("${baseURL}/api/v1/events")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true

                conn.outputStream.write(payload.toString().toByteArray(Charsets.UTF_8))
                conn.outputStream.flush()

                val rsCode = conn.responseCode
                if (rsCode in 200..299) {
                    withContext(Dispatchers.Main) {
                        reset()
                        onSuccess()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        errorMessage = "Failed to publish: $rsCode"
                        isPublishing = false
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    errorMessage = e.message
                    isPublishing = false
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEventScreen(
    accessToken: String?,
    onBackClick: () -> Unit,
    onPublishSuccess: () -> Unit,
    viewModel: CreateEventViewModel = viewModel()
) {
    val context = LocalContext.current

    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val bitmapDecoded = BitmapFactory.decodeStream(inputStream)
                val outputStream = ByteArrayOutputStream()
                bitmapDecoded.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
                val bytes = outputStream.toByteArray()
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val imageBitmap = bitmapDecoded.asImageBitmap()
                viewModel.onImageSelected(base64, imageBitmap, null)
            } catch (e: Exception) {
                viewModel.onImageSelected(null, null, "Error loading image")
            }
        }
    }

    Scaffold(
        containerColor = Surface,
        topBar = {
            TopAppBar(
                title = { Text("SMARTPASS", fontWeight = FontWeight.Bold, color = OnSurface, letterSpacing = 2.sp) },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.reset()
                        onBackClick()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = OnSurface)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.Start
        ) {

            // Event Visuals
            item {
                Text("Crear evento nuevo", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = OnSurface)
                Spacer(modifier = Modifier.height(16.dp))
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(SurfaceContainerHighest)
                        .clickable { imagePickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (viewModel.heroImageBitmap != null) {
                        Image(
                            bitmap = viewModel.heroImageBitmap!!,
                            contentDescription = "Hero",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Upload", tint = Primary.copy(alpha=0.7f), modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("UPLOAD HERO IMAGE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Primary.copy(alpha=0.7f), letterSpacing = 1.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }

            // Event Details Inputs
            item {
                MinimalInput(label = "NOMBRE EVENTO", value = viewModel.eventName, onValueChange = { viewModel.eventName = it }, placeholder = "e.g. Neon Nights Summer Gala")
                
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        DatePickerInput(label = "FECHA INICIO", value = viewModel.startDate, onValueChange = { viewModel.startDate = it }, placeholder = "YYYY-MM-DD")
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        TimePickerInput(label = "HORA INICIO", value = viewModel.startTime, onValueChange = { viewModel.startTime = it }, placeholder = "HH:MM")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        DatePickerInput(label = "FECHA FIN", value = viewModel.endDate, onValueChange = { viewModel.endDate = it }, placeholder = "YYYY-MM-DD")
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        TimePickerInput(label = "HORA FIN", value = viewModel.endTime, onValueChange = { viewModel.endTime = it }, placeholder = "HH:MM")
                    }
                }

                MinimalInput(label = "VENUE", value = viewModel.location, onValueChange = { viewModel.location = it }, placeholder = "Venue or Online Link", icon = Icons.Default.LocationOn)

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        DatePickerInput(label = "VENTA FECHA INICIO", value = viewModel.salesStartDate, onValueChange = { viewModel.salesStartDate = it }, placeholder = "YYYY-MM-DD")
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        TimePickerInput(label = "VENTA HORA INICIO", value = viewModel.salesStartTime, onValueChange = { viewModel.salesStartTime = it }, placeholder = "HH:MM")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        DatePickerInput(label = "VENTA FECHA FIN", value = viewModel.salesEndDate, onValueChange = { viewModel.salesEndDate = it }, placeholder = "YYYY-MM-DD")
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        TimePickerInput(label = "VENTA HORA FIN", value = viewModel.salesEndTime, onValueChange = { viewModel.salesEndTime = it }, placeholder = "HH:MM")
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }

            // Ticket Types
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Tipos de ticket", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = OnSurface)
                    TextButton(onClick = {
                        val newTiers = viewModel.ticketTiers.toMutableList()
                        newTiers.add(TicketTierState(viewModel.nextTierId, "", "", "", ""))
                        viewModel.ticketTiers = newTiers
                        viewModel.nextTierId++
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Add", tint = Primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nueva categoría", color = Primary, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            items(viewModel.ticketTiers, key = { it.id }) { tier ->
                TicketTierCard(
                    tier = tier,
                    onNameChange = { n -> viewModel.ticketTiers = viewModel.ticketTiers.map { if (it.id == tier.id) it.copy(name = n) else it } },
                    onPriceChange = { p -> viewModel.ticketTiers = viewModel.ticketTiers.map { if (it.id == tier.id) it.copy(price = p) else it } },
                    onQtyChange = { q -> viewModel.ticketTiers = viewModel.ticketTiers.map { if (it.id == tier.id) it.copy(qty = q) else it } },
                    onDescriptionChange = { d -> viewModel.ticketTiers = viewModel.ticketTiers.map { if (it.id == tier.id) it.copy(description = d) else it } },
                    onRemove = { 
                        viewModel.ticketTiers = viewModel.ticketTiers.filter { it.id != tier.id }
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Error
            if (viewModel.errorMessage != null) {
                item {
                    Text(viewModel.errorMessage!!, color = Color.Red, modifier = Modifier.padding(vertical = 16.dp))
                }
            }

            // Actions
            item {
                Spacer(modifier = Modifier.height(32.dp))
                
                val saveEvent = { status: String ->
                    viewModel.saveEvent(accessToken, status, onPublishSuccess)
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { saveEvent("DRAFT") },
                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceContainerHighest),
                        shape = RoundedCornerShape(32.dp),
                        modifier = Modifier.height(56.dp).width(120.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(SurfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            if (viewModel.isPublishing) {
                                CircularProgressIndicator(color = PrimaryContainer, modifier = Modifier.size(24.dp))
                            } else {
                                Text("Guardar", color = PrimaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Button(
                        onClick = { saveEvent("PUBLISHED") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        shape = RoundedCornerShape(32.dp),
                        contentPadding = PaddingValues(),
                        modifier = Modifier.height(56.dp).width(140.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(listOf(Primary, Color(0xFF3D5AFE)))),
                            contentAlignment = Alignment.Center
                        ) {
                            if (viewModel.isPublishing) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            } else {
                                Text("Publicar", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MinimalInput(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnSurface.copy(alpha=0.6f), letterSpacing = 1.sp)
        Spacer(modifier = Modifier.height(8.dp))
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = OnSurface.copy(alpha=0.3f)) },
            trailingIcon = {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = OnSurface.copy(alpha=0.5f))
                }
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = SurfaceContainerLowest,
                unfocusedContainerColor = SurfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun DatePickerInput(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val context = LocalContext.current
    val calendar = java.util.Calendar.getInstance()
    val datePickerDialog = android.app.DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val date = String.format("%04d-%02d-%02d", year, month + 1, dayOfMonth)
            onValueChange(date)
        },
        calendar.get(java.util.Calendar.YEAR),
        calendar.get(java.util.Calendar.MONTH),
        calendar.get(java.util.Calendar.DAY_OF_MONTH)
    )

    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnSurface.copy(alpha=0.6f), letterSpacing = 1.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Box {
            TextField(
                value = value,
                onValueChange = {},
                readOnly = true,
                placeholder = { Text(placeholder, color = OnSurface.copy(alpha=0.3f)) },
                trailingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = OnSurface.copy(alpha=0.5f)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = SurfaceContainerHighest,
                    unfocusedContainerColor = SurfaceContainerHighest,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Box(modifier = Modifier.matchParentSize().clickable { datePickerDialog.show() })
        }
    }
}

@Composable
fun TimePickerInput(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val context = LocalContext.current
    val calendar = java.util.Calendar.getInstance()
    val timePickerDialog = android.app.TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            val time = String.format("%02d:%02d", hourOfDay, minute)
            onValueChange(time)
        },
        calendar.get(java.util.Calendar.HOUR_OF_DAY),
        calendar.get(java.util.Calendar.MINUTE),
        true
    )

    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnSurface.copy(alpha=0.6f), letterSpacing = 1.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Box {
            TextField(
                value = value,
                onValueChange = {},
                readOnly = true,
                placeholder = { Text(placeholder, color = OnSurface.copy(alpha=0.3f)) },
                trailingIcon = { Icon(Icons.Default.WatchLater, contentDescription = null, tint = OnSurface.copy(alpha=0.5f)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = SurfaceContainerHighest,
                    unfocusedContainerColor = SurfaceContainerHighest,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Box(modifier = Modifier.matchParentSize().clickable { timePickerDialog.show() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketTierCard(tier: TicketTierState, onNameChange: (String) -> Unit, onPriceChange: (String) -> Unit, onQtyChange: (String) -> Unit, onDescriptionChange: (String) -> Unit, onRemove: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLowest),
        shape = RoundedCornerShape(32.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, SurfaceContainerHighest, RoundedCornerShape(32.dp))
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("NOMBRE CATEGORIA", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnSurface.copy(alpha=0.6f))
            TextField(
                value = tier.name,
                onValueChange = onNameChange,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                textStyle = LocalTextStyle.current.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("DESCRIPCION", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnSurface.copy(alpha=0.6f))
            TextField(
                value = tier.description,
                onValueChange = onDescriptionChange,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Primary,
                    unfocusedIndicatorColor = SurfaceContainerHighest
                ),
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PRECIO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnSurface.copy(alpha=0.6f))
                    TextField(
                        value = tier.price,
                        onValueChange = onPriceChange,
                        prefix = { Text("$", fontWeight = FontWeight.Bold) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Primary,
                            unfocusedIndicatorColor = SurfaceContainerHighest
                        )
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("CANTIDAD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnSurface.copy(alpha=0.6f))
                    TextField(
                        value = tier.qty,
                        onValueChange = onQtyChange,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Primary,
                            unfocusedIndicatorColor = SurfaceContainerHighest
                        )
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = OnSurface.copy(alpha=0.4f))
                }
            }
        }
    }
}
