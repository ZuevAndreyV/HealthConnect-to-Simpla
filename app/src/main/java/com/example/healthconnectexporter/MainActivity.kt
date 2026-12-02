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

        // Инициализируем Health Connect Client - это регистрирует приложение в системе
        healthConnectManager = HealthConnectManager(this)
        simplaSender = SimplaSender(this, healthConnectManager)

        // Принудительно инициализируем клиент, чтобы приложение появилось в Health Connect
        val sdkStatus = HealthConnectClient.getSdkStatus(this)
        if (sdkStatus == HealthConnectClient.SDK_AVAILABLE) {
            try {
                HealthConnectClient.getOrCreate(this)
            } catch (e: Exception) {
                // Игнорируем ошибки инициализации
            }
        }

        setContent {
            var grantedPermissions by remember { mutableStateOf(setOf<String>()) }

            val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
                contract = androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
                onResult = { granted ->
                    grantedPermissions = granted
                    if (granted.isEmpty()) {
                        Toast.makeText(
                            this,
                            "Разрешения не выданы. Попробуйте открыть Health Connect вручную.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        Toast.makeText(
                            this,
                            "Успешно! Получено разрешений: ${granted.size}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )

            MainScreen(
                sdkStatus = sdkStatus,
                isHealthConnectAvailable = healthConnectManager.isAvailable,
                grantedPermissions = grantedPermissions,
                onRequestInstall = {
                    try {
                        startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("market://details?id=com.google.android.apps.healthdata")
                            )
                        )
                    } catch (e: ActivityNotFoundException) {
                        startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")
                            )
                        )
                    }
                },
                onRequestPermissions = {
                    try {
                        healthConnectPermissionLauncher.launch(healthConnectManager.requiredPermissions)
                    } catch (e: Exception) {
                        Toast.makeText(
                            this,
                            "Ошибка: ${e.message}",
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
