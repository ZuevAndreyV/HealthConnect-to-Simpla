package com.example.healthconnectexporter.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.healthconnectexporter.data.HealthConnectManager
import com.example.healthconnectexporter.data.HealthConnectManager.SessionDetails
import com.example.healthconnectexporter.data.HealthConnectManager.WorkoutSummary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorerScreen(
    manager: HealthConnectManager,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var granted by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sessions by remember { mutableStateOf<List<WorkoutSummary>>(emptyList()) }
    var selected by remember { mutableStateOf<SessionDetails?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        loading = true
        error = null
        try {
            granted = manager.getGrantedPermissions()
            sessions = manager.getRecentWorkouts(days = 90, limit = 100)
        } catch (e: Exception) {
            error = "${e.javaClass.simpleName}: ${e.message}"
        }
        loading = false
    }

    LaunchedEffect(Unit) { reload() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Explorer") },
                navigationIcon = { TextButton(onClick = onBack) { Text("←") } },
                actions = {
                    TextButton(onClick = { scope.launch { reload() } }) { Text("Обновить") }
                }
            )
        }
    ) { pad ->
        when {
            loading -> Box(
                Modifier.fillMaxSize().padding(pad),
                Alignment.Center
            ) { CircularProgressIndicator() }

            error != null -> Box(
                Modifier.fillMaxSize().padding(pad),
                Alignment.Center
            ) {
                Text("Ошибка: $error", color = MaterialTheme.colorScheme.error)
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SectionTitle("1. SDK и разрешения")
                    Text("SDK status: ${manager.sdkStatus} (3 = AVAILABLE)")
                    Spacer(Modifier.height(8.dp))

                    val missingCore = manager.corePermissions - granted
                    val missingRoute = manager.routePermissions - granted

                    Text("Выдано: ${granted.size} / ${manager.requiredPermissions.size}")

                    if (missingCore.isEmpty()) {
                        Text(
                            "✅ Все базовые разрешения выданы",
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            "⚠️ Не хватает базовых: ${missingCore.size}",
                            color = MaterialTheme.colorScheme.error
                        )
                        missingCore.forEach {
                            Text(
                                "  • ${it.substringAfterLast('.')}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    if (missingRoute.isEmpty()) {
                        Text(
                            "✅ Разрешение на GPS-маршруты выдано",
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            "ℹ️ GPS-маршруты: разрешение не выдано или не поддерживается " +
                                "этой версией Health Connect. Тренировки читаются и без него.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                item {
                    SectionTitle("2. Тренировки в Health Connect (${sessions.size})")
                    if (sessions.isEmpty()) {
                        Text(
                            "Пусто за последние 90 дней. Проверьте: выдано ли READ_EXERCISE, " +
                                "и пишет ли ваше приложение-источник тренировки именно в Health Connect."
                        )
                    }
                }

                items(sessions, key = { it.id }) { s ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "${s.title} · ${s.startTime}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "source: ${s.dataOriginPackage}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                InfoBadge(if (s.hasRoute) "GPS ✓ (${s.routePointCount})" else "GPS ✗")
                                InfoBadge("${(s.endTimeMillis - s.startTimeMillis) / 60000} мин")
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        try {
                                            val details = manager.getSessionDetails(s.id)
                                            if (details == null) {
                                                Toast.makeText(
                                                    context,
                                                    "Не удалось прочитать сессию (нет разрешения?)",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            } else {
                                                selected = details
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                "${e.javaClass.simpleName}: ${e.message}",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Показать детали") }
                        }
                    }
                }

                item {
                    SectionTitle("3. Что смотреть")
                    Text(
                        "• source = com.google.android.apps.healthdata → данные пришли из Google Fit.\n" +
                            "• GPS ✗ → либо провайдер не пишет маршруты в HC, либо не выдано разрешение на маршруты.\n" +
                            "• Откройте детали: видно, какие типы сэмплов реально есть в окне сессии.\n" +
                            "• Дубликаты от разных приложений HC иногда оставляет — это важно знать.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    selected?.let { s ->
        SessionDetailsDialog(s) { selected = null }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun InfoBadge(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun SessionDetailsDialog(s: SessionDetails, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
        title = { Text("Детали сессии") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DetailRow("Источник", s.dataOriginPackage)
                DetailRow("Начало", s.start.toString())
                DetailRow("Конец", s.end.toString())
                DetailRow(
                    "Длительность",
                    "${(s.end.toEpochMilli() - s.start.toEpochMilli()) / 60000} мин"
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                DetailRow("Точек GPS", s.routePoints.size.toString())
                DetailRow(
                    "Пульс",
                    "${s.heartRateSamples} сэмплов" +
                        (s.heartRateAvg?.let { ", ср $it bpm" } ?: "")
                )
                DetailRow("Скорость", "${s.speedSamples} сэмплов")
                DetailRow(
                    "Каденс",
                    "${s.cadenceSamples} сэмплов" +
                        (s.cadenceAvg?.let { ", ср $it spm" } ?: "")
                )
                DetailRow("Мощность", "${s.powerSamples} сэмплов")
                DetailRow("Дистанция", "%.0f м".format(s.distanceMeters))
                DetailRow("Набор высоты", "%.0f м".format(s.elevationGainMeters))
                DetailRow("Активные калории", "%.0f ккал".format(s.activeCalories))
                DetailRow("Всего калорий", "%.0f ккал".format(s.totalCalories))
                DetailRow("Шаги", s.steps.toString())
                if (s.routePoints.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Первая точка:", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "${s.routePoints.first().latitude}, ${s.routePoints.first().longitude}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Последняя точка:", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "${s.routePoints.last().latitude}, ${s.routePoints.last().longitude}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace
        )
    }
}
