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
import com.example.healthconnectexporter.ui.ExplorerScreen
import com.example.healthconnectexporter.ui.MainScreen

class MainActivity : ComponentActivity() {
    private lateinit var healthConnectManager: HealthConnectManager
    private lateinit var simplaSender: SimplaSender

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        healthConnectManager = HealthConnectManager(this)
        simplaSender = SimplaSender(this, healthConnectManager)

        // ВАЖНО: Принудительно инициализируем HealthConnectClient при каждом запуске.
        // Без этого Health Connect не увидит приложение в списке "Данные и доступ".
        try {
            val status = HealthConnectClient.getSdkStatus(this)
            if (status == HealthConnectClient.SDK_AVAILABLE ||
                status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) {
                HealthConnectClient.getOrCreate(this)
            }
        } catch (e: Exception) {
            // Игнорируем — это нормально, если Health Connect ещё не полностью настроен
        }

        setContent {
            var grantedPermissions by remember { mutableStateOf(setOf<String>()) }
            var showExplorer by remember { mutableStateOf(false) }
            val sdkStatus = HealthConnectClient.getSdkStatus(this)

            val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
                contract = androidx.health.connect.client.PermissionController
                    .createRequestPermissionResultContract(),
                onResult = { granted ->
                    grantedPermissions = granted
                    if (granted.isEmpty()) {
                        Toast.makeText(
                            this,
                            "Разрешения не выданы. Открываю настройки Health Connect...",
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

            if (showExplorer) {
                ExplorerScreen(
                    manager = healthConnectManager,
                    onBack = { showExplorer = false },
                )
            } else {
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
                            healthConnectPermissionLauncher.launch(
                                healthConnectManager.requiredPermissions
                            )
                        } catch (e: Exception) {
                            Toast.makeText(
                                this,
                                "Ошибка: ${e.javaClass.simpleName} - ${e.message}",
                                Toast.LENGTH_LONG
                            ).show()
                            openHealthConnectSettings()
                        }
                    },
                    onRequestOpenSettings = { openHealthConnectSettings() },
                    healthConnectManager = healthConnectManager,
                    simplaSender = simplaSender,
                    onOpenExplorer = { showExplorer = true },
                )
            }
        }
    }

    private fun openHealthConnectSettings() {
        val candidates = listOf(
            "com.google.android.apps.healthdata",
            "com.samsung.android.healthconnect.controller"
        )
        for (pkg in candidates) {
            try {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setClassName(pkg, "$pkg.ui.PermissionsActivity")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intent)
                return
            } catch (e: Exception) {
                // Пробуем следующий пакет
            }
        }
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=com.google.android.apps.healthdata")
                )
            )
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Откройте 'Здоровье и спорт' вручную и найдите наше приложение",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
