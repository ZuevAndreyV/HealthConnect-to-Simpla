package com.example.healthconnectexporter

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import com.example.healthconnectexporter.data.HealthConnectManager
import com.example.healthconnectexporter.data.SimplaSender
import com.example.healthconnectexporter.ui.ExplorerScreen
import com.example.healthconnectexporter.ui.MainScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var healthConnectManager: HealthConnectManager
    private lateinit var simplaSender: SimplaSender

    /** Реально выданные разрешения. Обновляются в onResume и после каждого запроса. */
    private val grantedPermissions = mutableStateOf<Set<String>>(emptySet())
    private val showExplorer = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        healthConnectManager = HealthConnectManager(this)
        simplaSender = SimplaSender(this, healthConnectManager)

        // Никакой "принудительной инициализации" клиента не требуется:
        // в списке Health Connect приложение появляется по объявленным uses-permission.

        setContent {
            val granted by grantedPermissions
            val explorer by showExplorer
            val sdkStatus = healthConnectManager.sdkStatus

            val corePermissionLauncher = rememberLauncherForActivityResult(
                contract = PermissionController.createRequestPermissionResultContract(),
                onResult = { result ->
                    refreshGrantedPermissions()
                    if (result.isEmpty()) {
                        toast("Разрешения не выданы. Выдайте их в Health Connect вручную.")
                    } else {
                        toast("Выдано разрешений: ${result.size}")
                    }
                }
            )

            // Маршруты запрашиваем ОТДЕЛЬНО: если провайдер не поддерживает
            // это разрешение, основной доступ всё равно будет получен.
            val routePermissionLauncher = rememberLauncherForActivityResult(
                contract = PermissionController.createRequestPermissionResultContract(),
                onResult = { result ->
                    refreshGrantedPermissions()
                    if (result.isEmpty()) {
                        toast("Доступ к GPS-маршрутам не выдан. Тренировки будут читаться без трека.")
                    } else {
                        toast("Доступ к GPS-маршрутам получен")
                    }
                }
            )

            if (explorer) {
                ExplorerScreen(
                    manager = healthConnectManager,
                    onBack = { showExplorer.value = false },
                )
            } else {
                MainScreen(
                    sdkStatus = sdkStatus,
                    isHealthConnectAvailable = healthConnectManager.isAvailable,
                    grantedPermissions = granted,
                    onRequestInstall = { openHealthConnectStore() },
                    onRequestPermissions = {
                        if (!healthConnectManager.isAvailable) {
                            toast("Health Connect недоступен. Установите или обновите его.")
                            openHealthConnectStore()
                        } else {
                            try {
                                corePermissionLauncher.launch(healthConnectManager.corePermissions)
                            } catch (e: Exception) {
                                toast("Ошибка запроса: ${e.javaClass.simpleName} - ${e.message}")
                                openHealthConnectSettings()
                            }
                        }
                    },
                    onRequestRoutePermissions = {
                        try {
                            routePermissionLauncher.launch(healthConnectManager.routePermissions)
                        } catch (e: Exception) {
                            toast(
                                "Это устройство/версия Health Connect не поддерживает " +
                                    "разрешение на маршруты: ${e.javaClass.simpleName}"
                            )
                        }
                    },
                    onRequestOpenSettings = { openHealthConnectSettings() },
                    healthConnectManager = healthConnectManager,
                    simplaSender = simplaSender,
                    onOpenExplorer = { showExplorer.value = true },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Пользователь мог выдать/отозвать доступ в настройках Health Connect.
        refreshGrantedPermissions()
    }

    private fun refreshGrantedPermissions() {
        if (!::healthConnectManager.isInitialized) return
        if (!healthConnectManager.isAvailable) {
            grantedPermissions.value = emptySet()
            return
        }
        lifecycleScope.launch {
            grantedPermissions.value = try {
                healthConnectManager.getGrantedPermissions()
            } catch (e: Exception) {
                emptySet()
            }
        }
    }

    /** Настройки Health Connect: системный интент → приложение HC → Play Store. */
    private fun openHealthConnectSettings() {
        // 1. Штатный интент (Android 14+ открывает системный раздел,
        //    Android 13- — приложение Health Connect).
        try {
            startActivity(
                Intent(ACTION_HEALTH_CONNECT_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        } catch (e: Exception) {
            // идём дальше
        }

        // 2. Запуск самого приложения Health Connect.
        for (pkg in listOf(HC_PACKAGE_GOOGLE, HC_PACKAGE_SAMSUNG, HC_PACKAGE_SYSTEM)) {
            try {
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return
                }
            } catch (e: Exception) {
                // пробуем следующий пакет
            }
        }

        // 3. Последний шанс — Play Store.
        if (!openHealthConnectStore()) {
            toast("Откройте настройки Health Connect вручную: Настройки → Здоровье и спорт")
        }
    }

    private fun openHealthConnectStore(): Boolean {
        return try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$HC_PACKAGE_GOOGLE"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$HC_PACKAGE_GOOGLE")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            } catch (e2: Exception) {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    }

    companion object {
        // Строкой, чтобы не зависеть от наличия константы в конкретной версии клиента.
        private const val ACTION_HEALTH_CONNECT_SETTINGS =
            "android.health.connect.action.HEALTH_CONNECT_SETTINGS"

        private const val HC_PACKAGE_GOOGLE = "com.google.android.apps.healthdata"
        private const val HC_PACKAGE_SAMSUNG = "com.samsung.android.healthconnect.controller"
        private const val HC_PACKAGE_SYSTEM = "com.android.healthconnect.controller"
    }
}
