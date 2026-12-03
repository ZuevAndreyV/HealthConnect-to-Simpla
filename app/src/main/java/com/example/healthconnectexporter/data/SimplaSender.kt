package com.example.healthconnectexporter.data

import android.content.Context
import android.widget.Toast
import androidx.health.connect.client.records.ExerciseRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SimplaSender(
    private val context: Context,
    private val healthConnectManager: HealthConnectManager,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun sendTestToSimpla(
        workoutId: String,
        format: String,
        workoutTitle: String,
        startTimeMillis: Long,
    ) {
        scope.launch {
            val resultData = try {
                val route = healthConnectManager.getWorkoutRoute(workoutId)
                if (route != null && route.route.isNotEmpty()) {
                    when (format) {
                        "GPX" -> GpxGenerator.generateGpx(route, startTimeMillis, workoutTitle)
                        "JSON" -> generateJson(route, workoutId, workoutTitle, startTimeMillis)
                        else -> "Неизвестный формат: $format"
                    }
                } else {
                    "Маршрут (GPS) для этой тренировки не найден в Health Connect " +
                        "или не выдано разрешение на маршруты."
                }
            } catch (e: Exception) {
                "Ошибка выгрузки: ${e.javaClass.simpleName} - ${e.message}"
            }

            withContext(Dispatchers.Main) {
                val preview =
                    if (resultData.length > 300) resultData.take(300) + "\n..." else resultData
                Toast.makeText(
                    context,
                    "Тест выгрузки ($format) для $workoutId:\n$preview",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun generateJson(
        route: ExerciseRoute,
        workoutId: String,
        title: String,
        startTime: Long,
    ): String {
        val points = route.route.joinToString(",\n") { loc ->
            """{"lat": ${loc.latitude}, "lon": ${loc.longitude}, """ +
                """"time": ${loc.time.toEpochMilli()}, "alt": ${loc.altitude?.inMeters}}"""
        }

        return """
            {
              "workout_id": "$workoutId",
              "title": "${title.replace("\"", "\\\"")}",
              "start_time": $startTime,
              "route": [
                $points
              ]
            }
        """.trimIndent()
    }
}
