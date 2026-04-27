package com.example.smartpass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ─────────────────────────────────────────────────────────────────────────────
// Standard bottom nav (regular users)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SharedBottomNavBar(
    activeTab: String,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BottomNavContainer(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SharedNavBarItem(
                label = "INICIO",
                icon = if (activeTab == "HOME") Icons.Filled.Home else Icons.Outlined.Home,
                selected = activeTab == "HOME",
                onClick = { onTabSelected("HOME") }
            )
            SharedNavBarItem(
                label = "TICKETS",
                icon = Icons.Outlined.ConfirmationNumber,
                selected = activeTab == "TICKETS",
                onClick = { onTabSelected("TICKETS") }
            )
            SharedNavBarItem(
                label = "PERFIL",
                icon = if (activeTab == "PROFILE") Icons.Filled.Person else Icons.Outlined.Person,
                selected = activeTab == "PROFILE",
                onClick = { onTabSelected("PROFILE") }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Organizer bottom nav — Analytics · Events · User (3 tabs)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun OrganizerBottomNavBar(
    activeTab: String,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BottomNavContainer(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SharedNavBarItem(
                label = "METRICAS",
                icon = if (activeTab == "HOME") Icons.Filled.BarChart else Icons.Outlined.BarChart,
                selected = activeTab == "HOME",
                onClick = { onTabSelected("HOME") }
            )
            SharedNavBarItem(
                label = "EVENTOS",
                icon = if (activeTab == "EVENTS") Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth,
                selected = activeTab == "EVENTS",
                onClick = { onTabSelected("EVENTS") }
            )
            SharedNavBarItem(
                label = "PERFIL",
                icon = if (activeTab == "PROFILE") Icons.Filled.Person else Icons.Outlined.Person,
                selected = activeTab == "PROFILE",
                onClick = { onTabSelected("PROFILE") }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Shared container (glassmorphism pill)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun BottomNavContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .shadow(
                elevation = 24.dp,
                shape = RoundedCornerShape(40.dp),
                ambientColor = OnSurface.copy(alpha = 0.06f),
                spotColor = OnSurface.copy(alpha = 0.06f)
            )
            .clip(RoundedCornerShape(40.dp))
            .background(SurfaceContainerLowest.copy(alpha = 0.95f))
            .padding(vertical = 8.dp)
    ) {
        content()
    }
}

@Composable
private fun SharedNavBarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Icon(
            icon, 
            contentDescription = label, 
            tint = if (selected) Color.White else OnSurface.copy(alpha = 0.5f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (selected) Color.White else OnSurface.copy(alpha = 0.5f),
            fontWeight = FontWeight.Bold
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Staff bottom nav — HOME · [QR Scan] · PROFILE
// The central QR button is raised above the pill container
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun StaffBottomNavBar(
    activeTab: String,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BottomNavContainer(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SharedNavBarItem(
                label = "INICIO",
                icon = if (activeTab == "HOME") Icons.Filled.Home else Icons.Outlined.Home,
                selected = activeTab == "HOME",
                onClick = { onTabSelected("HOME") }
            )
            SharedNavBarItem(
                label = "TICKETS",
                icon = Icons.Outlined.ConfirmationNumber,
                selected = activeTab == "TICKETS",
                onClick = { onTabSelected("TICKETS") }
            )
            SharedNavBarItem(
                label = "SCAN",
                icon = Icons.Filled.QrCodeScanner,
                selected = activeTab == "SCAN",
                onClick = { onTabSelected("SCAN") }
            )
            SharedNavBarItem(
                label = "PERFIL",
                icon = if (activeTab == "PROFILE") Icons.Filled.Person else Icons.Outlined.Person,
                selected = activeTab == "PROFILE",
                onClick = { onTabSelected("PROFILE") }
            )
        }
    }
}
