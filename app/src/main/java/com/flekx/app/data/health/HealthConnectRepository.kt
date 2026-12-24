package com.flekx.app.data.health

import android.content.Context
import android.content.Intent
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.preferences.UserPreferencesRepository
import com.flekx.app.domain.engine.NutritionMath
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class HealthConnectAvailability {
    AVAILABLE,
    PROVIDER_UPDATE_REQUIRED,
    UNAVAILABLE,
}

data class HealthConnectSyncReport(
    val updatedDays: Int,
    val detectedSources: List<StepSourceSummary>,
    val mergedTodaySteps: Int,
    val activeSourceLabel: String,
    val todayRecordsCount: Int = 0,
    val todayTimeSpanLabel: String = "",
)

@Singleton
class HealthConnectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val biometricsDao: BiometricsDao,
    private val prefsRepo: UserPreferencesRepository,
) {
    val stepsPermission: String = HealthPermission.getReadPermission(StepsRecord::class)
    val weightPermission: String = HealthPermission.getReadPermission(WeightRecord::class)

    val requiredPermissions: Set<String> = setOf(stepsPermission, weightPermission)

    fun checkAvailability(): HealthConnectAvailability = runCatching {
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }.getOrDefault(HealthConnectAvailability.UNAVAILABLE)

    suspend fun hasStepsPermission(): Boolean = withContext(Dispatchers.IO) {
        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) return@withContext false
        runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            stepsPermission in granted
        }.getOrDefault(false)
    }

    suspend fun hasAllPermissions(): Boolean = hasStepsPermission()

    fun createManageDataIntent(): Intent = runCatching {
        HealthConnectClient.getHealthConnectManageDataIntent(context)
    }.getOrElse {
        Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
    }

    suspend fun logManualSteps(date: String, steps: Int) = withContext(Dispatchers.IO) {
        val safeSteps = steps.coerceAtLeast(0)
        val existing = biometricsDao.getDailyMetricsByDate(date)
        biometricsDao.upsertDailyMetrics(
            (existing ?: DailyMetricsEntity(date = date)).copy(steps = safeSteps),
        )
    }

    suspend fun disconnect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (checkAvailability() == HealthConnectAvailability.AVAILABLE) {
                runCatching {
                    HealthConnectClient.getOrCreate(context).permissionController.revokeAllPermissions()
                }
            }
            val existingWithSteps = biometricsDao.getAllDailyMetrics().filter { it.steps != null }
            if (existingWithSteps.isNotEmpty()) {
                biometricsDao.upsertAllDailyMetrics(existingWithSteps.map { it.copy(steps = null) })
            }
            prefsRepo.setLastHealthConnectSyncAt(0L)
            prefsRepo.setPreferredStepsSource(StepSourceResolver.SOURCE_AUTO)
        }
    }

    /**
     * Syncs daily civil-day steps prioritizing Pixel Watch 3 hardware records ONLY
     * (never merging phone pedometer steps in default Auto mode).
     */
    suspend fun syncRecentDays(days: Int = 14): Result<HealthConnectSyncReport> = withContext(Dispatchers.IO) {
        runCatching {
            if (checkAvailability() != HealthConnectAvailability.AVAILABLE) {
                error("Health Connect is unavailable on this device.")
            }
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            if (stepsPermission !in granted) {
                error("Health Connect steps permission not granted.")
            }
            val hasWeightPerm = weightPermission in granted

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val todayKey = today.toString()
            val startDate = today.minusDays((days - 1).coerceAtLeast(0).toLong())
            val nowInstant = Instant.now()

            val allDateKeys = buildList {
                var c = startDate
                while (!c.isAfter(today)) {
                    add(c.toString())
                    c = c.plusDays(1)
                }
            }
            val last7DateKeys = allDateKeys.takeLast(7)

            val periodStart = startDate.atStartOfDay()
            val periodEnd = today.atTime(LocalTime.of(23, 59, 59))
            val periodFilter = TimeRangeFilter.between(periodStart, periodEnd)

            // 1. Read merged stream solely for diagnostics / explicit opt-in option
            val mergedByDate = mutableMapOf<String, Int>()
            val discoveredOrigins = linkedSetOf<String>()
            val periodResult = runCatching {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1),
                    ),
                )
            }.getOrNull()

            if (!periodResult.isNullOrEmpty()) {
                periodResult.forEach { bucket ->
                    val dateKey = bucket.startTime.toLocalDate().toString()
                    mergedByDate[dateKey] = bucket.result[StepsRecord.COUNT_TOTAL]?.toInt() ?: 0
                    bucket.result.dataOrigins.forEach { discoveredOrigins.add(it.packageName) }
                }
            }

            // 2. Paginated raw StepsRecord read (newest first, up to 25 pages) to extract
            //    Pixel Watch 3 hardware records with ZERO phone merging.
            val rawStartInstant = startDate.atStartOfDay(zone).toInstant()
            val rawEndInstant = today.plusDays(1).atStartOfDay(zone).toInstant()
            val todayStartInstant = today.atStartOfDay(zone).toInstant()

            var todayRecordsCount = 0
            var earliestTodayStart: Instant? = null
            var latestTodayEnd: Instant? = null
            val rawEntries = mutableListOf<RawStepEntry>()
            val rawRecordsByOriginAndDate = mutableMapOf<String, MutableMap<String, MutableList<StepsRecord>>>()

            runCatching {
                var pageToken: String? = null
                var page = 0
                do {
                    val response = client.readRecords(
                        ReadRecordsRequest(
                            recordType = StepsRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(rawStartInstant, rawEndInstant),
                            ascendingOrder = false,
                            pageToken = pageToken,
                        ),
                    )
                    response.records.forEach { rec ->
                        val pkg = rec.metadata.dataOrigin.packageName
                        val device = rec.metadata.device
                        val devType = device?.type ?: Device.TYPE_UNKNOWN
                        val devModel = device?.model
                        discoveredOrigins.add(pkg)

                        val recDateKey = rec.startTime.atZone(zone).toLocalDate().toString()
                        rawRecordsByOriginAndDate
                            .getOrPut(pkg) { mutableMapOf() }
                            .getOrPut(recDateKey) { mutableListOf() }
                            .add(rec)

                        rawEntries.add(
                            RawStepEntry(
                                dateKey = recDateKey,
                                startEpochMs = rec.startTime.toEpochMilli(),
                                endEpochMs = rec.endTime.toEpochMilli(),
                                count = rec.count,
                                packageName = pkg,
                                isWatchDevice = devType == Device.TYPE_WATCH || devType == Device.TYPE_FITNESS_BAND,
                                isPhoneDevice = devType == Device.TYPE_PHONE,
                                deviceModel = devModel,
                            ),
                        )

                        if (!rec.endTime.isBefore(todayStartInstant) && rec.startTime.isBefore(rawEndInstant)) {
                            todayRecordsCount++
                            if (earliestTodayStart == null || rec.startTime.isBefore(earliestTodayStart)) {
                                earliestTodayStart = rec.startTime
                            }
                            if (latestTodayEnd == null || rec.endTime.isAfter(latestTodayEnd)) {
                                latestTodayEnd = rec.endTime
                            }
                        }
                    }
                    pageToken = response.pageToken
                    page++
                } while (pageToken != null && page < 25)
            }

            val watchExtraction = StepSourceResolver.computeWatchOnlyStepsByDate(
                records = rawEntries,
                dates = allDateKeys,
            )

            val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
            val todayTimeSpanLabel = if (todayRecordsCount > 0 && earliestTodayStart != null && latestTodayEnd != null) {
                val startStr = earliestTodayStart!!.atZone(zone).format(timeFmt)
                val endStr = latestTodayEnd!!.atZone(zone).format(timeFmt)
                "$startStr – $endStr"
            } else {
                "No records today"
            }

            // 3. Per-origin totals for picker diagnostics & single-source fallback
            val perSourceByDate = linkedMapOf<String, MutableMap<String, Int>>()
            discoveredOrigins.forEach { pkg ->
                val map = mutableMapOf<String, Int>()
                val srcPeriod = runCatching {
                    client.aggregateGroupByPeriod(
                        AggregateGroupByPeriodRequest(
                            metrics = setOf(StepsRecord.COUNT_TOTAL),
                            timeRangeFilter = periodFilter,
                            timeRangeSlicer = Period.ofDays(1),
                            dataOriginFilter = setOf(DataOrigin(pkg)),
                        ),
                    )
                }.getOrNull()

                if (!srcPeriod.isNullOrEmpty()) {
                    srcPeriod.forEach { bucket ->
                        val dateKey = bucket.startTime.toLocalDate().toString()
                        map[dateKey] = bucket.result[StepsRecord.COUNT_TOTAL]?.toInt() ?: 0
                    }
                } else {
                    allDateKeys.forEach { dateKey ->
                        val date = LocalDate.parse(dateKey)
                        val dayStart = date.atStartOfDay(zone).toInstant()
                        val rawDayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
                        val dayEnd = if (rawDayEnd.isAfter(nowInstant)) nowInstant.plusSeconds(60) else rawDayEnd
                        if (dayEnd.isAfter(dayStart)) {
                            runCatching {
                                val res = client.aggregate(
                                    AggregateRequest(
                                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                                        timeRangeFilter = TimeRangeFilter.between(dayStart, dayEnd),
                                        dataOriginFilter = setOf(DataOrigin(pkg)),
                                    ),
                                )
                                map[dateKey] = res[StepsRecord.COUNT_TOTAL]?.toInt() ?: 0
                            }
                        }
                    }
                }

                val rawByDate = rawRecordsByOriginAndDate[pkg].orEmpty()
                allDateKeys.forEach { dateKey ->
                    val rawList = rawByDate[dateKey]
                    if ((map[dateKey] ?: 0) == 0 && !rawList.isNullOrEmpty()) {
                        val dedupedSum = rawList
                            .distinctBy { Triple(it.startTime, it.endTime, it.count) }
                            .sumOf { it.count }
                            .toInt()
                        if (dedupedSum > 0) {
                            map[dateKey] = dedupedSum
                        }
                    }
                }

                perSourceByDate[pkg] = map
            }

            val preferredSource = prefsRepo.preferredStepsSource.first()
            val resolvedStepsByDate = StepSourceResolver.resolveDailySteps(
                dates = allDateKeys,
                mergedByDate = mergedByDate,
                perSourceByDate = perSourceByDate,
                preferredSource = preferredSource,
                watchOnlyByDate = watchExtraction.stepsByDate,
            )

            // 4. Optional weight import (fills days without local manual weight)
            val weightsByDate = mutableMapOf<String, Double>()
            if (hasWeightPerm) {
                runCatching {
                    val weightResponse = client.readRecords(
                        ReadRecordsRequest(
                            recordType = WeightRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(rawStartInstant, nowInstant),
                        ),
                    )
                    weightResponse.records
                        .sortedBy { it.time }
                        .forEach { rec ->
                            val dateKey = rec.time.atZone(zone).toLocalDate().toString()
                            val kg = rec.weight.inKilograms
                            if (kg in 25.0..350.0) {
                                weightsByDate[dateKey] = kg
                            }
                        }
                }
            }

            val existingByDate = biometricsDao.getAllDailyMetrics().associateBy { it.date }.toMutableMap()
            val toUpsert = mutableListOf<DailyMetricsEntity>()
            var updatedDays = 0
            var importedWeight = false

            allDateKeys.forEach { dateKey ->
                val existing = existingByDate[dateKey]
                val hcWeightKg = weightsByDate[dateKey]
                val resolvedWeightKg = existing?.scaleWeightKg ?: hcWeightKg
                if (existing?.scaleWeightKg == null && hcWeightKg != null) {
                    importedWeight = true
                }

                val newSteps = resolvedStepsByDate[dateKey]
                val resolvedSteps = if (newSteps != null) newSteps else existing?.steps

                if (resolvedSteps != existing?.steps || resolvedWeightKg != existing?.scaleWeightKg) {
                    val merged = (existing ?: DailyMetricsEntity(date = dateKey)).copy(
                        steps = resolvedSteps,
                        scaleWeightKg = resolvedWeightKg,
                    )
                    toUpsert.add(merged)
                    existingByDate[dateKey] = merged
                    updatedDays++
                }
            }

            if (toUpsert.isNotEmpty()) {
                biometricsDao.upsertAllDailyMetrics(toUpsert)
            }

            if (importedWeight) {
                val allWeights = biometricsDao.getAllScaleWeights()
                    .mapNotNull { row -> row.scaleWeightKg?.let { row.date to it } }
                val trendMap = NutritionMath.computeEwmaTrendWeights(allWeights)
                val updatedRows = biometricsDao.getAllScaleWeights().map { row ->
                    val prior = NutritionMath.initialPriorTdeeKcal(row.scaleWeightKg ?: 84.0)
                    row.copy(
                        trendWeightKg = trendMap[row.date] ?: row.trendWeightKg,
                        estimatedTdeeKcal = row.estimatedTdeeKcal ?: prior,
                    )
                }
                if (updatedRows.isNotEmpty()) {
                    biometricsDao.upsertAllDailyMetrics(updatedRows)
                }
            }

            prefsRepo.setLastHealthConnectSyncAt(System.currentTimeMillis())

            val detectedSources = StepSourceResolver.buildSourceSummaries(
                perSourceByDate = perSourceByDate,
                todayDateKey = todayKey,
                last7DateKeys = last7DateKeys,
            )
            val mergedToday = mergedByDate[todayKey] ?: 0
            val resolvedToday = resolvedStepsByDate[todayKey] ?: 0
            val activeLabel = StepSourceResolver.activeLabelForSelection(
                preferredSource = preferredSource,
                detectedSources = detectedSources,
                mergedTodaySteps = mergedToday,
                resolvedTodaySteps = resolvedToday,
                detectedWatchModel = watchExtraction.detectedWatchModel,
            )

            HealthConnectSyncReport(
                updatedDays = updatedDays,
                detectedSources = detectedSources,
                mergedTodaySteps = mergedToday,
                activeSourceLabel = activeLabel,
                todayRecordsCount = todayRecordsCount,
                todayTimeSpanLabel = todayTimeSpanLabel,
            )
        }
    }
}
