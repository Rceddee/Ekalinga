package com.capstone.ekalinga.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.theme.MedicalBorder
import com.capstone.ekalinga.ui.theme.MedicalEmergencyRed
import com.capstone.ekalinga.ui.theme.MedicalRedLight
import com.capstone.ekalinga.ui.theme.MedicalSubtext

/**
 * Robust navigation handler for bottom bar tabs that guarantees
 * returning to Home from any tab or nested screen.
 */
fun NavController.navigateToTab(route: String) {
    if (route == Screen.Home.route) {
        val popped = popBackStack(Screen.Home.route, inclusive = false)
        if (!popped) {
            navigate(Screen.Home.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    } else {
        navigate(route) {
            popUpTo(Screen.Home.route) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}

data class NavItem(
    val title: String,
    val route: String,
    val icon: ImageVector,
    val isEmergency: Boolean = false
)

@Composable
fun BottomNavBar(
    navController: NavController,
    currentRoute: String,
    modifier: Modifier = Modifier
) {
    BottomNavBar(
        currentRoute = currentRoute,
        onNavigate = { route -> navController.navigateToTab(route) },
        modifier = modifier
    )
}

@Composable
fun BottomNavBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        NavItem("Home", Screen.Home.route, Icons.Default.GridView),
        NavItem("Meds", Screen.Medication.route, Icons.Default.Medication),
        NavItem("Rx", Screen.Prescriptions.route, Icons.Default.DocumentScanner),
        NavItem("Visits", Screen.Appointments.route, Icons.Default.CalendarMonth),
        NavItem("Records", Screen.Records.route, Icons.Default.Description),
        NavItem("Family", Screen.FamilyAccess.route, Icons.Default.People),
        NavItem("SOS", Screen.SOS.route, Icons.Default.Warning, isEmergency = true)
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 14.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MedicalBorder,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route ||
                    (item.route == Screen.Home.route && currentRoute == Screen.Assistant.route)
                val interactionSource = remember { MutableInteractionSource() }

                val itemBg = when {
                    item.isEmergency && selected -> MedicalRedLight
                    item.isEmergency -> Color.Transparent
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    else -> Color.Transparent
                }

                val iconColor = when {
                    item.isEmergency -> MedicalEmergencyRed
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MedicalSubtext
                }

                val textColor = when {
                    item.isEmergency -> MedicalEmergencyRed
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MedicalSubtext
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(itemBg)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.material3.ripple(bounded = true, radius = 28.dp)
                        ) {
                            if (!selected) {
                                onNavigate(item.route)
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 1.dp)
                ) {
                    Box(
                        modifier = Modifier.size(25.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = iconColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = item.title,
                        fontSize = 10.5.sp,
                        fontWeight = if (item.isEmergency || selected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        letterSpacing = 0.sp
                    )

                }
            }
        }
    }
}
