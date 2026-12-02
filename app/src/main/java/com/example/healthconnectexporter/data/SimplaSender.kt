package com.example.healthconnectexporter.data

import android.content.Context
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SimplaSender(
    private val context: Context,
    private val healthConnectManager: HealthConnectManager
) {

    /**
     * Генерирует реальные данные (GPX/JSON) и показывает их в Toast.
     * Механизм отправки в Simpla остается заглушкой до получения точного API/Intent.
     */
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

            // Возвращаемся в главный поток для показа Toast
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
            """{"lat": ${loc.latitude}, "lon": ${loc.longitude}, "time": ${loc.time.toEpochMilli()}, "alt": ${loc.altitude?.getMeters()}}"""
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
