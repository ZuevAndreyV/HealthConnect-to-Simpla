package com.example.healthconnectexporter.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseRoute
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class HealthConnectManager(private val context: Context) {

    private val healthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    val isAvailable: Boolean
        get() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

   val requiredPermissions: Set<String> = setOf(
    HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    HealthPermission.getReadPermission(DistanceRecord::class),
    HealthPermission.getReadPermission(HeartRateRecord::class),
    HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
    HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
    HealthPermission.getReadPermission(SpeedRecord::class),
    HealthPermission.getReadPermission(CadenceRecord::class),
    HealthPermission.getReadPermission(PowerRecord::class),
    HealthPermission.getReadPermission(ElevationGainedRecord::class),
    HealthPermission.getReadPermission(StepsRecord::class),
    "android.permission.health.READ_EXERCISE_ROUTES",
)
    suspend fun getRecentWorkouts(limit: Int = 10): List<WorkoutSummary> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList()

        val endTime = Instant.now()
        val startTime = endTime.minusSeconds(30L * 24 * 60 * 60)

        val request = ReadRecordsRequest(
            recordType = ExerciseSessionRecord::class,
            timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
            ascendingOrder = false,
            pageSize = limit
        )

        val response = healthConnectClient.readRecords(request)
        response.records.map { record ->
            val hasRoute = when (record.exerciseRouteResult) {
                is ExerciseRouteResult.Data -> true
                else -> false
            }
            WorkoutSummary(
                id = record.metadata.id,
                startTime = record.startTime.atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")),
                exerciseType = record.title ?: "Тренировка (тип ${record.exerciseType})",
                hasRoute = hasRoute,
                startTimeMillis = record.startTime.toEpochMilli()
            )
        }
    }

    suspend fun getWorkoutRoute(workoutId: String): ExerciseRoute? = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext null
        try {
            val response = healthConnectClient.readRecord(ExerciseSessionRecord::class, workoutId)
            val record = response.record
            when (val routeResult = record.exerciseRouteResult) {
                is ExerciseRouteResult.Data -> routeResult.exerciseRoute
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    data class WorkoutSummary(
        val id: String,
        val startTime: String,
        val exerciseType: String,
        val hasRoute: Boolean,
        val startTimeMillis: Long
    )
}
