package health.app

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val ExerciseRead = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
private val DistanceRead = HealthPermission.getReadPermission(DistanceRecord::class)
private val HeartRateRead = HealthPermission.getReadPermission(HeartRateRecord::class)
private val StepsRead = HealthPermission.getReadPermission(StepsRecord::class)

val READ_PERMISSIONS = setOf(ExerciseRead, DistanceRead, HeartRateRead, StepsRead)

private val START_FORMAT = DateTimeFormatter.ofPattern("M/d (E) HH:mm", Locale.KOREAN)

data class RunSession(
    val typeName: String,
    val title: String?,
    val startText: String,
    val durationText: String,
    val distanceKm: Double?,
    val paceText: String?,
    val hrAvg: Long?,
    val hrMax: Long?,
    val steps: Long?,
    val segmentCount: Int,
    val lapCount: Int,
    val routeText: String,
    val sourcePackage: String,
)

class HealthSource(context: Context) {
    private val client = HealthConnectClient.getOrCreate(context)

    suspend fun grantedPermissions(): Set<String> = client.permissionController.getGrantedPermissions()

    /** 최근 운동 세션을 읽고, 세션 시간대의 거리·심박·걸음을 같은 앱 기록으로만 합산한다. */
    suspend fun recentSessions(granted: Set<String>, days: Long): List<RunSession> {
        val end = Instant.now()
        val start = end.minus(Duration.ofDays(days))
        val records = client.readRecords(
            ReadRecordsRequest(
                recordType = ExerciseSessionRecord::class,
                timeRangeFilter = TimeRangeFilter.between(start, end),
                ascendingOrder = false,
            )
        ).records

        // 권한 없는 항목을 합산 요청에 넣으면 전체가 실패하므로 허용된 것만 넣는다
        val metrics = buildSet<AggregateMetric<*>> {
            if (DistanceRead in granted) add(DistanceRecord.DISTANCE_TOTAL)
            if (HeartRateRead in granted) { add(HeartRateRecord.BPM_AVG); add(HeartRateRecord.BPM_MAX) }
            if (StepsRead in granted) add(StepsRecord.COUNT_TOTAL)
        }

        return records.map { r ->
            val agg = if (metrics.isEmpty()) null else client.aggregate(
                AggregateRequest(
                    metrics = metrics,
                    timeRangeFilter = TimeRangeFilter.between(r.startTime, r.endTime),
                    dataOriginFilter = setOf(r.metadata.dataOrigin),
                )
            )
            val duration = Duration.between(r.startTime, r.endTime)
            val km = agg?.get(DistanceRecord.DISTANCE_TOTAL)?.inKilometers
            RunSession(
                typeName = exerciseTypeName(r.exerciseType),
                title = r.title,
                startText = r.startTime.atZone(ZoneId.systemDefault()).format(START_FORMAT),
                durationText = formatDuration(duration),
                distanceKm = km,
                paceText = km?.takeIf { it > 0.05 }?.let { formatPace(duration.seconds / it) },
                hrAvg = agg?.get(HeartRateRecord.BPM_AVG),
                hrMax = agg?.get(HeartRateRecord.BPM_MAX),
                steps = agg?.get(StepsRecord.COUNT_TOTAL),
                segmentCount = r.segments.size,
                lapCount = r.laps.size,
                routeText = when (r.exerciseRouteResult) {
                    is ExerciseRouteResult.Data -> "있음"
                    is ExerciseRouteResult.ConsentRequired -> "있음 (별도 동의 필요)"
                    else -> "없음"
                },
                sourcePackage = r.metadata.dataOrigin.packageName,
            )
        }
    }
}

private fun exerciseTypeName(type: Int): String = when (type) {
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "러닝"
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "러닝머신"
    ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "걷기"
    ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "등산"
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "자전거"
    else -> "기타 운동 ($type)"
}

private fun formatDuration(d: Duration): String {
    val h = d.toHours()
    val m = d.toMinutesPart()
    val s = d.toSecondsPart()
    return if (h > 0) "${h}시간 ${m}분" else "${m}분 ${s}초"
}

private fun formatPace(secondsPerKm: Double): String {
    val total = secondsPerKm.toLong()
    return "%d'%02d\" /km".format(total / 60, total % 60)
}
