package com.capstone.ekalinga.ui.screens.splash

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.theme.MedicalBackground
import com.capstone.ekalinga.ui.theme.MedicalBorder
import com.capstone.ekalinga.ui.theme.MedicalDarkSlate
import com.capstone.ekalinga.ui.theme.MedicalSubtext
import com.capstone.ekalinga.ui.theme.MedicalTealDark
import com.capstone.ekalinga.ui.theme.MedicalTealLight
import com.capstone.ekalinga.ui.theme.MedicalTealPrimary
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun SplashScreen(
    navController: NavController,
    modifier: Modifier = Modifier
) {
    var loadingMessage by remember { mutableStateOf("Getting things ready") }
    var profileLoadFailed by remember { mutableStateOf(false) }
    var retryCount by remember { mutableStateOf(0) }

    LaunchedEffect(retryCount) {
        profileLoadFailed = false
        delay(650)
        val currentUser = FirebaseAuth.getInstance().currentUser
        val destination = if (currentUser == null) {
            Screen.Login.route
        } else {
            loadingMessage = "Opening your care dashboard"
            try {
                val profile = withTimeoutOrNull(5_000) {
                    FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(currentUser.uid)
                        .get()
                        .await()
                }
                if (profile == null) {
                    profileLoadFailed = true
                    loadingMessage = "Your account profile is taking too long to load. Check your connection and retry."
                    return@LaunchedEffect
                }
                val role = profile.getString("role")
                when (role) {
                    "FAMILY" -> Screen.FamilyDashboard.route
                    "SENIOR" -> Screen.Home.route
                    else -> {
                        profileLoadFailed = true
                        loadingMessage = "Your account profile is unavailable. Check your connection and retry."
                        return@LaunchedEffect
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("SplashScreen", "Failed to load current account role", error)
                profileLoadFailed = true
                loadingMessage = "Could not load your account. Check your connection and retry."
                return@LaunchedEffect
            }
        }

        navController.navigate(destination) {
            popUpTo(Screen.Splash.route) { inclusive = true }
            launchSingleTop = true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MedicalBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(350.dp)
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(MedicalTealDark),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 28.dp)
            ) {
                Surface(
                    modifier = Modifier.size(82.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "E-KALINGA",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Care that stays close.",
                    color = Color(0xFFE2EEE7),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
        ) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = MedicalTealPrimary,
                trackColor = MedicalTealLight
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = loadingMessage,
                color = MedicalDarkSlate,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = "Your health information is ready when you are.",
                color = MedicalSubtext,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            if (profileLoadFailed) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = { retryCount += 1 }) {
                    Text("Retry")
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Surface(
            color = Color.White,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .padding(bottom = 28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = MedicalTealPrimary,
                    modifier = Modifier.size(16.dp)
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Private care, shared with your permission",
                    color = MedicalSubtext,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
