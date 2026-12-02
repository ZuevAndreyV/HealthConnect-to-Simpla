package com.example.healthconnectexporter.data

import android.content.Context
import android.widget.Toast

class SimplaSender(private val context: Context) {

    /**
     * ЗАГЛУШКА: Ожидает точный формат запроса или способ передачи от Polar к Simpla.
     * Сейчас генерирует тестовые данные и показывает уведомление.
     */
    fun sendTestToSimpla(workoutId: String, format: String) {
        val mockData = when (format) {
            "GPX" -> "<gpx version=\"1.1\"><trk><name>Test $workoutId</name></trk></gpx>"
            "JSON" -> """{"workout_id": "$workoutId", "source": "mock_health_connect"}"""
            else -> "Unknown format"
        }
        
        // TODO: Здесь будет реальный вызов API или Intent к com.simplerun.app
        // Пример будущего кода:
        // val intent = Intent().apply {
        //     setPackage("com.simplerun.app")
        //     action = "com.simplerun.action.IMPORT_WORKOUT"
        //     putExtra("workout_data", mockData)
        //     putExtra("format", format)
        // }
        // context.startActivity(intent)

        Toast.makeText(
            context, 
            "Тест выгрузки ($format) для $workoutId:\n$mockData", 
            Toast.LENGTH_LONG
        ).show()
    }
}
