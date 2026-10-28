package com.capstone.ekalinga.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.capstone.ekalinga.ui.screens.assistant.AIAssistantScreen
import com.capstone.ekalinga.ui.screens.appointments.AddAppointmentScreen
import com.capstone.ekalinga.ui.screens.appointments.AppointmentScreen
import com.capstone.ekalinga.ui.screens.auth.LoginScreen
import com.capstone.ekalinga.ui.screens.auth.SignUpScreen
import com.capstone.ekalinga.ui.screens.family.FamilyAccessScreen
import com.capstone.ekalinga.ui.screens.family.FamilyDashboardScreen
import com.capstone.ekalinga.ui.screens.home.HomeScreen
import com.capstone.ekalinga.ui.screens.medication.AddMedicationScreen
import com.capstone.ekalinga.ui.screens.medication.MedicationScreen
import com.capstone.ekalinga.ui.screens.ocr.CameraScreen
import com.capstone.ekalinga.ui.screens.prescriptions.PrescriptionsScreen
import com.capstone.ekalinga.ui.screens.profile.ProfileScreen
import com.capstone.ekalinga.ui.screens.records.AddRecordScreen
import com.capstone.ekalinga.ui.screens.records.HealthRecordsScreen
import com.capstone.ekalinga.ui.screens.records.RecordDetailsScreen
import com.capstone.ekalinga.ui.screens.sos.SOSScreen
import com.capstone.ekalinga.ui.screens.splash.SplashScreen
import com.capstone.ekalinga.ui.screens.notifications.NotificationScreen

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object SignUp : Screen("signup")
    object Home : Screen("home")
    object Assistant : Screen("assistant")
    object Records : Screen("records")
    object AddRecord : Screen("add_record")
    object RecordDetails : Screen("record_details")
    object Medication : Screen("medication")
    object AddMedication : Screen("add_medication")
    object Prescriptions : Screen("prescriptions")
    object Profile : Screen("profile")
    object SOS : Screen("sos")
    object Appointments : Screen("appointments")
    object AddAppointment : Screen("add_appointment")
    object FamilyAccess : Screen("family_access")
    object FamilyDashboard : Screen("family_dashboard")
    object Camera : Screen("camera")
    object Notifications : Screen("notifications")
}

@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Splash.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(animationSpec = tween(180)) },
        exitTransition = { fadeOut(animationSpec = tween(120)) },
        popEnterTransition = { fadeIn(animationSpec = tween(180)) },
        popExitTransition = { fadeOut(animationSpec = tween(120)) }
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(navController = navController)
        }
        composable(Screen.Login.route) {
            LoginScreen(navController = navController)
        }
        composable(Screen.SignUp.route) {
            SignUpScreen(navController = navController)
        }
        composable(Screen.Home.route) {
            HomeScreen(navController = navController)
        }
        composable(Screen.Assistant.route) {
            AIAssistantScreen(navController = navController)
        }
        composable(Screen.Records.route) {
            HealthRecordsScreen(navController = navController)
        }
        composable(
            route = "${Screen.RecordDetails.route}?recordId={recordId}&targetUserId={targetUserId}",
            arguments = listOf(
                navArgument("recordId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("targetUserId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            RecordDetailsScreen(
                navController = navController,
                recordId = backStackEntry.arguments?.getString("recordId").orEmpty(),
                targetUserId = backStackEntry.arguments?.getString("targetUserId")
                    ?.takeIf(String::isNotBlank)
            )
        }
        composable(
            route = "${Screen.AddRecord.route}?type={type}&title={title}&targetUserId={targetUserId}",
            arguments = listOf(
                navArgument("type") {
                    type = NavType.StringType
                    defaultValue = "VITALS"
                },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("targetUserId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) {
            AddRecordScreen(navController = navController)
        }
        composable(Screen.Medication.route) {
            MedicationScreen(navController = navController)
        }
        composable(
            route = "${Screen.AddMedication.route}?medicationId={medicationId}&prefill={prefill}&prescriptionSetupIndex={prescriptionSetupIndex}&targetUserId={targetUserId}",
            arguments = listOf(
                navArgument("medicationId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("prefill") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("prescriptionSetupIndex") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("targetUserId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) {
            AddMedicationScreen(navController = navController)
        }
        composable(Screen.Prescriptions.route) {
            PrescriptionsScreen(navController = navController)
        }
        composable(Screen.Profile.route) {
            ProfileScreen(navController = navController)
        }
        composable(Screen.SOS.route) {
            SOSScreen(navController = navController)
        }
        composable(Screen.Appointments.route) {
            AppointmentScreen(navController = navController)
        }
        composable(
            route = "${Screen.AddAppointment.route}?targetUserId={targetUserId}",
            arguments = listOf(
                navArgument("targetUserId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) {
            AddAppointmentScreen(navController = navController)
        }
        composable(Screen.FamilyAccess.route) {
            FamilyAccessScreen(navController = navController)
        }
        composable(Screen.FamilyDashboard.route) {
            FamilyDashboardScreen(navController = navController)
        }
        composable(Screen.Camera.route) {
            CameraScreen(navController = navController)
        }
        composable(Screen.Notifications.route) {
            NotificationScreen(navController = navController)
        }
    }
}
