package com.example.healthconnectexporter

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.example.healthconnectexporter.data.HealthConnectManager
import com.example.healthconnectexporter.data.SimplaSender
import com.example.healthconnectexporter.ui.MainScreen

class MainActivity : ComponentActivity() {
    private lateinit var healthConnectManager: HealthConnectManager
    private lateinit var simplaSender: SimplaSender

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        healthConnectManager = HealthConnectManager(this)
        simplaSender = SimplaSender(this, healthConnectManager)

        setContent {
            var grantedPermissions by remember { mutableStateOf(setOf<String>()) }

            val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
                contract = androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
                onResult = { granted ->
                    grantedPermissions = granted
                }
            )

            MainScreen(
                isHealthConnectAvailable = healthConnectManager.isAvailable,
                grantedPermissions = grantedPermissions,
                onRequestInstall = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=com.google.android.apps.healthdata")
                    )
                    startActivity(intent)
                },
                onRequestPermissions = {
                    healthConnectPermissionLauncher.launch(healthConnectManager.requiredPermissions)
                },
                healthConnectManager = healthConnectManager,
                simplaSender = simplaSender
            )
        }
    }
}
