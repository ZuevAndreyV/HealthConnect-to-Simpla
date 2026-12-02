package com.example.healthconnectexporter

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.health.connect.client.HealthConnectClient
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
            
            // Получаем точный статус Health Connect на устройстве
            val sdkStatus = HealthConnectClient.getSdkStatus(this)

            val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
                contract = androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
                onResult = { granted ->
                    grantedPermissions = granted
                    Toast.makeText(this, "Успешно! Получено разрешений: ${granted.size}", Toast.LENGTH_SHORT).show()
                }
            )

            MainScreen(
                sdkStatus = sdkStatus,
                isHealthConnectAvailable = healthConnectManager.isAvailable,
                grantedPermissions = grantedPermissions,
                onRequestInstall = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=com.google.android.apps.healthdata")
                    )
                    try {
                        startActivity(intent)
                    } catch (e: ActivityNotFoundException) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")))
                    }
                },
                onRequestPermissions = {
                    try {
                        // Пытаемся открыть экран разрешений
                        healthConnectPermissionLauncher.launch(healthConnectManager.requiredPermissions)
                    } catch (e: Exception) {
                        // Если экран не открылся, показываем точную ошибку
                        Toast.makeText(
                            this, 
                            "Ошибка запуска: ${e.javaClass.simpleName} - ${e.message}", 
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                healthConnectManager = healthConnectManager,
                simplaSender = simplaSender
            )
        }
    }
}
