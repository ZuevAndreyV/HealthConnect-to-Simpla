package com.example.healthconnectexporter.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import com.example.healthconnectexporter.data.HealthConnectManager
import com.example.healthconnectexporter.data.SimplaSender
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    sdkStatus: Int,
    isHealthConnectAvailable: Boolean,
    grantedPermissions: Set<String>,
    onRequestInstall: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestRoutePermissions: () -> Unit,
    onRequestOpenSettings: () -> Unit,
    healthConnectManager: HealthConnectManager,
    simplaSender: SimplaSender,
    onOpenExplorer: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var workouts by remember { mutableStateOf<List<HealthConnectManager.WorkoutSummary>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val coreGranted = healthConnectManager.corePermissions.all { it in grantedPermissions }
    val routeGranted = healthConnectManager.routePermissions.all { it in grantedPermissions }

    suspend fun load() {
        isLoading = true
        error = null
        try {
            workouts = healthConnectManager.getRecentWorkouts()
        } catch (e: Exception) {
            error = "${e.javaClass.simpleName}: ${e.message}"
        }
        isLoading = false
    }

    LaunchedEffect(coreGranted) {
        if (coreGranted) load()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Health Connect -> Simpla") },
                actions = {
                    TextButton(onClick = onOpenExplorer) { Text("🔍 Explorer") }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (sdkStatus) {
                HealthConnectClient.SDK_UNAVAILABLE -> {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Health Connect недоступен",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "На Android 13 и ниже установите приложение Health Connect " +
                                    "(«Здоровье и спорт») от Google. На Android 14+ оно встроено в систему."
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onRequestInstall) { Text("Установить Health Connect") }
                        }
                    }
                }

                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Требуется обновление", style = MaterialTheme.typography.titleMedium)
                            Text("Обновите Health Connect в Play Store и вернитесь в приложение.")
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onRequestInstall) { Text("Обновить Health Connect") }
                        }
                    }
                }

                else -> {
                    if (!coreGranted) {
                        val missing = healthConnectManager.corePermissions - grantedPermissions
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    "Требуется доступ к данным",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "Health Connect доступен. Не хватает разрешений: " +
                                        "${missing.size} из ${healthConnectManager.corePermissions.size}."
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = onRequestPermissions,
                                    enabled = isHealthConnectAvailable,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Запросить разрешения") }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onRequestOpenSettings,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Открыть настройки Health Connect") }
                            }
                        }
                    } else {
                        if (!routeGranted) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        "GPS-маршруты недоступны",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        "Тренировки читаются, но без GPS-трека. Разрешение на маршруты " +
                                            "запрашивается отдельно."
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = onRequestRoutePermissions,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Разрешить чтение GPS-маршрутов") }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Последние тренировки", style = MaterialTheme.typography.titleLarge)
                            Button(
                                enabled = !isLoading,
                                onClick = { scope.launch { load() } }
                            ) { Text("Обновить") }
                        }

                        error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }

                        when {
                            isLoading -> CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )

                            workouts.isEmpty() -> Text(
                                "Нет данных за последние 30 дней. Нажмите «Обновить» " +
                                    "или проверьте Explorer — там видно источник данных."
                            )

                            else -> LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(workouts, key = { it.id }) { workout ->
                                    WorkoutItem(
                                        workout = workout,
                                        onTestExport = { format ->
                                            simplaSender.sendTestToSimpla(
                                                workout.id,
                                                format,
                                                workout.title,
                                                workout.startTimeMillis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkoutItem(
    workout: HealthConnectManager.WorkoutSummary,
    onTestExport: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(workout.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    workout.startTime,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("ID: ${workout.id}", style = MaterialTheme.typography.bodySmall)
            Text("Источник: ${workout.dataOriginPackage}", style = MaterialTheme.typography.bodySmall)
            Text(
                "GPS-трек: " + if (workout.hasRoute) "Да (${workout.routePointCount} точек)" else "Нет",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onTestExport("GPX") }, modifier = Modifier.weight(1f)) {
                    Text("Тест GPX")
                }
                Button(onClick = { onTestExport("JSON") }, modifier = Modifier.weight(1f)) {
                    Text("Тест JSON")
                }
            }
        }
    }
}
