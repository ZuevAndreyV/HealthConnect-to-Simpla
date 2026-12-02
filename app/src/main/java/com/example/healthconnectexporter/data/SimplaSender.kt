package com.example.healthconnectexporter.data

import android.content.Context
import android.widget.Toast
import androidx.health.connect.client.records.ExerciseRoute
import androidx.health.connect.client.units.Length
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SimplaSender(
    private val context: Context,
    private val healthConnectManager: HealthConnectManager
) {

    fun sendTestToSimpla(workoutId: String, format: String, workoutTitle: String, startTimeMillis: Long) {
        CoroutineScope(Dispatchers.IO).launch {
            val route = healthConnectManager.getWorkoutRoute(workoutId)
            
            val resultData = if (route != null && route.route.isNotEmpty()) {
                when (format) {
                    "GPX" -> GpxGenerator.generateGpx(route, startTimeMillis, workoutTitle)
                    "JSON" -> generateJson(route, workoutTitle, startTimeMillis)
                    else -> "Неизвестный формат"
                }
            } else {
                "Маршрут (GPS) для этой тренировки не найден в Health Connect."
            }

            withContext(Dispatchers.Main) {
                val preview = if (resultData.length > 300) resultData.take(300) + "\n..." else resultData
                Toast.makeText(
                    context,
                    "Тест выгрузки ($format) для $workoutId:\n$preview", 
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun generateJson(route: ExerciseRoute, title: String, startTime: Long): String {
        val points = route.route.map { loc ->
            // Правильное свойство: .inMeters
            """{"lat": ${loc.latitude}, "lon": ${loc.longitude}, "time": ${loc.time.toEpochMilli()}, "alt": ${loc.altitude?.inMeters}}"""
        }.joinToString(",\n")
        
        return """
            {
              "workout_id": "mock_id",
              "title": "$title",
              "start_time": $startTime,
              "route": [
                $points
              ]
            }
        """.trimIndent()
    }
}
