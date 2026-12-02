package com.example.healthconnectexporter

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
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

            val sdkStatus = HealthConnectClient.getSdkStatus(this)

            val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
                contract = androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
                onResult = { granted ->
                    grantedPermissions = granted
                    if (granted.isEmpty()) {
                        Toast.makeText(
                            this,
                            "Разрешения НЕ выданы. Открываю настройки Health Connect...",
                            Toast.LENGTH_LONG
                        ).show()
                        openHealthConnectSettings()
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

    private fun openHealthConnectSettings() {
        try {
            // Способ 1: Прямой intent к Health Connect
            val intent = Intent("androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE").apply {
                setPackage("com.google.android.apps.healthdata")
                putExtra("androidx.health.extra.PERMISSIONS", healthConnectManager.requiredPermissions.toTypedArray())
            }
            startActivity(intent)
        } catch (e: Exception) {
            try {
                // Способ 2: Через настройки приложения
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                Toast.makeText(
                    this,
                    "Откройте 'Данные и доступ' в Health Connect и найдите наше приложение",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e2: Exception) {
                Toast.makeText(
                    this,
                    "Откройте Health Connect вручную и выдайте разрешения",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
