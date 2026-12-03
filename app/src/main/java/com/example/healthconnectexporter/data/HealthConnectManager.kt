package com.example.healthconnectexporter.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseRoute
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.reflect.KClass

class HealthConnectManager(context: Context) {

    private val appContext = context.applicationContext
    private val healthConnectClient by lazy { HealthConnectClient.getOrCreate(appContext) }

    val isAvailable: Boolean
        get() = HealthConnectClient.getSdkStatus(appContext) == HealthConnectClient.SDK_AVAILABLE

    val sdkStatus: Int
        get() = HealthConnectClient.getSdkStatus(appContext)

    /** Базовые разрешения: без них приложение бессмысленно. */
    val corePermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
        HealthPermission.getReadPermission(PowerRecord::class),
        HealthPermission.getReadPermission(ElevationGainedRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
    )

    /**
     * Разрешение на GPS-маршрут. Запрашивается отдельным запросом:
     * на части версий провайдера оно отсутствует, и общий запрос разрешений
     * из-за него падает целиком.
     */
    val routePermissions: Set<String> = setOf(
        "android.permission.health.READ_EXERCISE_ROUTES",
    )

    /** Полный набор — используется только для диагностики в Explorer. */
    val requiredPermissions: Set<String> = corePermissions + routePermissions

    suspend fun getGrantedPermissions(): Set<String> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptySet()
        try {
            healthConnectClient.permissionController.getGrantedPermissions()
        } catch (e: Exception) {
            emptySet()
        }
    }

    // ---------- Generic paginated read ----------

    private suspend fun <T : Record> readAllOf(
        clazz: KClass<T>,
        start: Instant,
        end: Instant,
        pageSize: Int = 1000,
        maxPages: Int = 50,
    ): List<T> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList<T>()

        // Нет разрешения — нет данных, но и geen краша: не бросаем SecurityException.
        val needed = HealthPermission.getReadPermission(clazz)
        if (needed !in getGrantedPermissions()) return@withContext emptyList<T>()

        val acc = mutableListOf<T>()
        var token: String? = null
        var pages = 0
        try {
            do {
                val response = healthConnectClient.readRecords(
                    ReadRecordsRequest(
                        recordType = clazz,
                        timeRangeFilter = TimeRangeFilter.between(start, end),
                        pageSize = pageSize,
                        pageToken = token,
                    )
                )
                acc += response.records
                token = response.pageToken
                pages++
            } while (token != null && pages < maxPages)
        } catch (e: SecurityException) {
            return@withContext emptyList<T>()
        }
        acc
    }

    // ---------- Список тренировок ----------

    suspend fun getRecentWorkouts(days: Int = 30, limit: Int = 50): List<WorkoutSummary> {
        val end = Instant.now()
        val start = end.minus(Duration.ofDays(days.toLong()))
        val sessions = readAllOf(ExerciseSessionRecord::class, start, end)
            .sortedByDescending { it.startTime }
            .take(limit)

        return sessions.map { r ->
            val routeSize = when (val rr = r.exerciseRouteResult) {
                is ExerciseRouteResult.Data -> rr.exerciseRoute.route.size
                else -> 0
            }
            WorkoutSummary(
                id = r.metadata.id,
                title = r.title ?: "Тренировка (тип ${r.exerciseType})",
                exerciseType = r.exerciseType,
                startTime = r.startTime.atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")),
                startTimeMillis = r.startTime.toEpochMilli(),
                endTimeMillis = r.endTime.toEpochMilli(),
                hasRoute = routeSize > 0,
                routePointCount = routeSize,
                dataOriginPackage = r.metadata.dataOrigin.packageName,
            )
        }
    }

    // ---------- Один маршрут (нужен SimplaSender) ----------

    suspend fun getWorkoutRoute(workoutId: String): ExerciseRoute? = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext null
        try {
            val session = healthConnectClient
                .readRecord(ExerciseSessionRecord::class, workoutId).record
            when (val rr = session.exerciseRouteResult) {
                is ExerciseRouteResult.Data -> rr.exerciseRoute
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    // ---------- Детали одной сессии ----------

    suspend fun getSessionDetails(sessionId: String): SessionDetails? = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext null
        val session = try {
            healthConnectClient.readRecord(ExerciseSessionRecord::class, sessionId).record
        } catch (e: Exception) {
            return@withContext null
        }

        val buf = Duration.ofMinutes(2)
        val start = session.startTime.minus(buf)
        val end = session.endTime.plus(buf)

        val hr = readAllOf(HeartRateRecord::class, start, end).flatMap { it.samples }
        val speed = readAllOf(SpeedRecord::class, start, end).flatMap { it.samples }
        val power = readAllOf(PowerRecord::class, start, end).flatMap { it.samples }
        val distance = readAllOf(DistanceRecord::class, start, end)
        val elev = readAllOf(ElevationGainedRecord::class, start, end)
        val activeCal = readAllOf(ActiveCaloriesBurnedRecord::class, start, end)
        val totalCal = readAllOf(TotalCaloriesBurnedRecord::class, start, end)
        val steps = readAllOf(StepsRecord::class, start, end)

        val route: ExerciseRoute? = when (val rr = session.exerciseRouteResult) {
            is ExerciseRouteResult.Data -> rr.exerciseRoute
            else -> null
        }

        SessionDetails(
            id = session.metadata.id,
            title = session.title ?: "Тип ${session.exerciseType}",
            start = session.startTime,
            end = session.endTime,
            dataOriginPackage = session.metadata.dataOrigin.packageName,
            routePoints = route?.route ?: emptyList(),
            heartRateSamples = hr.size,
            heartRateAvg = hr.takeIf { it.isNotEmpty() }
                ?.map { it.beatsPerMinute }?.average()?.toInt(),
            speedSamples = speed.size,
            cadenceSamples = 0,        // появится после апгрейда клиента
            cadenceAvg = null,         // появится после апгрейда клиента
            powerSamples = power.size,
            distanceMeters = distance.sumOf { it.distance.inMeters },
            elevationGainMeters = elev.sumOf { it.elevation.inMeters },
            activeCalories = activeCal.sumOf { it.energy.inKilocalories },
            totalCalories = totalCal.sumOf { it.energy.inKilocalories },
            steps = steps.sumOf { it.count },
        )
    }

    // ---------- Модели ----------

    data class WorkoutSummary(
        val id: String,
        val title: String,
        val exerciseType: Int,
        val startTime: String,
        val startTimeMillis: Long,
        val endTimeMillis: Long,
        val hasRoute: Boolean,
        val routePointCount: Int,
        val dataOriginPackage: String,
    )

    data class SessionDetails(
        val id: String,
        val title: String,
        val start: Instant,
        val end: Instant,
        val dataOriginPackage: String,
        val routePoints: List<ExerciseRoute.Location>,
        val heartRateSamples: Int,
        val heartRateAvg: Int?,
        val speedSamples: Int,
        val cadenceSamples: Int,
        val cadenceAvg: Int?,
        val powerSamples: Int,
        val distanceMeters: Double,
        val elevationGainMeters: Double,
        val activeCalories: Double,
        val totalCalories: Double,
        val steps: Long,
    )
}
