package com.example.faceattendanceapp



import android.R.attr.name
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.navigation.compose.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Modifier

@Composable
fun MainScreen() {

    val navController = rememberNavController()

    Scaffold(
        bottomBar = {
            NavigationBar {

                NavigationBarItem(
                    selected = false,
                    onClick = { navController.navigate("home") },
                    icon = { Icon(Icons.Default.Home, null) },
                    label = { Text("Home") }
                )

                NavigationBarItem(
                    selected = false,
                    onClick = { navController.navigate("register") },
                    icon = { Icon(Icons.Default.PersonAdd, null) },
                    label = { Text("Register") }
                )

                NavigationBarItem(
                    selected = false,
                    onClick = { navController.navigate("scan") },
                    icon = { Icon(Icons.Default.CameraAlt, null) },
                    label = { Text("Scan") }
                )
            }
        }
    ) { padding ->

        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {

            composable("home") { HomeScreen() }

            composable("register") { RegisterScreen(navController) }

            composable("scan") {
                CameraScreen()
            }

            composable("capture/{name}") { backStackEntry ->
                val name = backStackEntry.arguments?.getString("name") ?: ""
                CameraScreen()
            }
        }
    }
}