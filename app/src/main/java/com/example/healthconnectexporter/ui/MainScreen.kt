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
    onRequestOpenSettings: () -> Unit,
    healthConnectManager: HealthConnectManager,
    simplaSender: SimplaSender,
    onOpenExplorer: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var workouts by remember { mutableStateOf<List<HealthConnectManager.WorkoutSummary>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Health Connect -> Simpla") },
                actions = {
                    TextButton(onClick = onOpenExplorer) {
                        Text("🔍 Explorer")
                    }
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
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Health Connect не установлен", style = MaterialTheme.typography.titleMedium)
                            Text("Установите приложение 'Здоровье и спорт' от Google.")
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onRequestInstall) {
                                Text("Установить Health Connect")
                            }
                        }
                    }
                }
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Требуется обновление", style = MaterialTheme.typography.titleMedium)
                            Text("Обновите 'Здоровье и спорт' в Play Store.")
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onRequestInstall) {
                                Text("Обновить Health Connect")
                            }
                        }
                    }
                }
                else -> {
                    val allPermissionsGranted =
                        healthConnectManager.requiredPermissions.all { it in grantedPermissions }

                    if (!allPermissionsGranted) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Требуется доступ к данным", style = MaterialTheme.typography.titleMedium)
                                Text("Статус SDK: Доступен. Нажмите кнопку ниже для выдачи разрешений.")
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = onRequestPermissions,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Запросить разрешения")
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onRequestOpenSettings,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Открыть настройки Health Connect вручную")
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Последние тренировки", style = MaterialTheme.typography.titleLarge)
                            Button(onClick = {
                                scope.launch {
                                    isLoading = true
                                    workouts = healthConnectManager.getRecentWorkouts()
                                    isLoading = false
                                }
                            }) {
                                Text("Обновить")
                            }
                        }

                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        } else if (workouts.isEmpty()) {
                            Text("Нет данных. Нажмите 'Обновить' или добавьте тренировку в Health Connect.")
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(workouts) { workout ->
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
    onTestExport: (String) -> Unit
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
                "GPS-трек: " + if (workout.hasRoute)
                    "Да (${workout.routePointCount} точек)" else "Нет",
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
