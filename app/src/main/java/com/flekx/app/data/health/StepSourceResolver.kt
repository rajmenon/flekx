package com.flekx.app.data.health

import java.util.Locale
import kotlin.math.roundToInt

data class StepSourceSummary(
    val packageName: String,
    val displayName: String,
    val todaySteps: Int,
    val sevenDayAvgSteps: Int,
)

data class RawStepEntry(
    val dateKey: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val count: Long,
    val packageName: String,
    val isWatchDevice: Boolean,
    val isPhoneDevice: Boolean,
    val deviceModel: String? = null,
)

data class WatchStepExtraction(
    val stepsByDate: Map<String, Int>,
    val detectedWatchModel: String? = null,
)

object StepSourceResolver {
    const val SOURCE_AUTO = ""
    const val SOURCE_MERGED = "merged"

    fun friendlySourceName(packageName: String): String {
        val lower = packageName.lowercase(Locale.US)
        return when {
            lower == "com.fitbit.fitbitmobile" -> "Google Health / Fitbit"
            lower.contains("fitbit") -> "Google Health / Fitbit"
            lower == "com.google.android.apps.fitness" -> "Google Fit"
            lower.contains("health") -> "Google Health"
            lower == "android" ||
                lower == "com.google.android.gms" ||
                lower == "com.google.android.apps.wellbeing" -> "Pixel / Android"
            else -> {
                val tail = packageName.substringAfterLast('.').ifBlank { packageName }
                tail.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
            }
        }
    }

    /**
     * Returns true for dedicated watch / health-platform apps (Fitbit, Google Health, Wear,
     * Google Fit), excluding phone-only pedometer providers like Wellbeing/GMS/Android.
     */
    fun isPreferredWatchOrHealthSource(packageName: String): Boolean {
        val lower = packageName.lowercase(Locale.US)
        if (lower == "android" ||
            lower == "com.google.android.gms" ||
            lower == "com.google.android.apps.wellbeing" ||
            lower == "com.google.android.apps.healthdata"
        ) {
            return false
        }
        return lower.contains("fitbit") ||
            lower.contains("health") ||
            lower.contains("wear") ||
            lower == "com.google.android.apps.fitness"
    }

    /**
     * Extracts strictly watch-recorded step counts per day (zero phone merging).
     * Rejects any record flagged as phone hardware or from phone-only pedometer packages,
     * and deduplicates identical / strictly contained overlapping intervals within the watch stream.
     */
    fun computeWatchOnlyStepsByDate(
        records: List<RawStepEntry>,
        dates: List<String>,
    ): WatchStepExtraction {
        val watchRecords = records.filter { rec ->
            !rec.isPhoneDevice &&
                rec.count > 0L &&
                !isPhoneOnlyPackage(rec.packageName) &&
                (rec.isWatchDevice || rec.deviceModel?.contains("watch", ignoreCase = true) == true)
        }

        val modelLabel = watchRecords
            .mapNotNull { it.deviceModel?.trim()?.takeIf(String::isNotEmpty) }
            .firstOrNull { it.contains("pixel watch 3", ignoreCase = true) }
            ?: watchRecords
                .mapNotNull { it.deviceModel?.trim()?.takeIf(String::isNotEmpty) }
                .firstOrNull()

        val byDate = watchRecords.groupBy { it.dateKey }
        val result = mutableMapOf<String, Int>()

        dates.forEach { dateKey ->
            val list = byDate[dateKey].orEmpty()
            if (list.isNotEmpty()) {
                val sortedUnique = list
                    .distinctBy { Triple(it.startEpochMs, it.endEpochMs, it.count) }
                    .sortedWith(compareBy<RawStepEntry> { it.startEpochMs }.thenByDescending { it.endEpochMs })

                val accepted = mutableListOf<RawStepEntry>()
                for (rec in sortedUnique) {
                    val strictlyContained = accepted.any { prev ->
                        rec.startEpochMs >= prev.startEpochMs && rec.endEpochMs <= prev.endEpochMs
                    }
                    if (!strictlyContained) {
                        accepted.add(rec)
                    }
                }
                result[dateKey] = accepted.sumOf { it.count }.toInt()
            }
        }

        return WatchStepExtraction(
            stepsByDate = result,
            detectedWatchModel = modelLabel,
        )
    }

    private fun isPhoneOnlyPackage(packageName: String): Boolean {
        val lower = packageName.lowercase(Locale.US)
        return lower == "android" ||
            lower == "com.google.android.gms" ||
            lower == "com.google.android.apps.wellbeing"
    }

    /**
     * Resolves per-day step counts WITHOUT merging in default [SOURCE_AUTO] mode:
     * - [SOURCE_MERGED]: explicit opt-in to Health Connect's merged stream.
     * - explicit packageName: strictly that single source's aggregated daily total.
     * - [SOURCE_AUTO] ("Pixel Watch Only"):
     *     1. Pure watch hardware records (`watchOnlyByDate`) — zero phone merging.
     *     2. Else a single dedicated Fitbit/Google Health source (never merged with phone!).
     *     3. Else 0 (never falls back to merged phone+watch).
     */
    fun resolveDailySteps(
        dates: List<String>,
        mergedByDate: Map<String, Int>,
        perSourceByDate: Map<String, Map<String, Int>>,
        preferredSource: String,
        watchOnlyByDate: Map<String, Int> = emptyMap(),
    ): Map<String, Int> {
        return when {
            preferredSource == SOURCE_MERGED -> dates.associateWith { date ->
                mergedByDate[date] ?: 0
            }
            preferredSource.isNotBlank() -> {
                val selectedMap = perSourceByDate[preferredSource].orEmpty()
                dates.associateWith { date -> selectedMap[date] ?: 0 }
            }
            else -> {
                val rankedPreferred = perSourceByDate.keys
                    .filter { isPreferredWatchOrHealthSource(it) }
                    .sortedBy { pkg ->
                        val lower = pkg.lowercase(Locale.US)
                        when {
                            lower.contains("fitbit") -> 0
                            lower.contains("health") -> 1
                            lower.contains("wear") -> 2
                            else -> 3
                        }
                    }

                dates.associateWith { date ->
                    val watchSteps = watchOnlyByDate[date] ?: 0
                    if (watchSteps > 0) {
                        watchSteps
                    } else {
                        rankedPreferred
                            .mapNotNull { pkg -> perSourceByDate[pkg]?.get(date)?.takeIf { it > 0 } }
                            .firstOrNull()
                            ?: 0
                    }
                }
            }
        }
    }

    fun buildSourceSummaries(
        perSourceByDate: Map<String, Map<String, Int>>,
        todayDateKey: String,
        last7DateKeys: List<String>,
    ): List<StepSourceSummary> {
        val divisor = last7DateKeys.size.coerceAtLeast(1)
        return perSourceByDate.entries.map { (pkg, byDate) ->
            val todayVal = byDate[todayDateKey] ?: 0
            val avg7 = (last7DateKeys.sumOf { byDate[it] ?: 0 }.toDouble() / divisor).roundToInt()
            StepSourceSummary(
                packageName = pkg,
                displayName = friendlySourceName(pkg),
                todaySteps = todayVal,
                sevenDayAvgSteps = avg7,
            )
        }.sortedWith(compareByDescending<StepSourceSummary> { it.todaySteps }.thenByDescending { it.sevenDayAvgSteps })
    }

    fun activeLabelForSelection(
        preferredSource: String,
        detectedSources: List<StepSourceSummary>,
        mergedTodaySteps: Int,
        resolvedTodaySteps: Int,
        detectedWatchModel: String? = null,
    ): String {
        return when {
            preferredSource == SOURCE_MERGED -> "Health Connect (Merged)"
            preferredSource.isNotBlank() -> friendlySourceName(preferredSource)
            !detectedWatchModel.isNullOrBlank() -> "$detectedWatchModel (Watch Only)"
            detectedSources.any { isPreferredWatchOrHealthSource(it.packageName) } -> {
                val match = detectedSources.firstOrNull {
                    isPreferredWatchOrHealthSource(it.packageName) && it.todaySteps == resolvedTodaySteps && resolvedTodaySteps > 0
                } ?: detectedSources.first { isPreferredWatchOrHealthSource(it.packageName) }
                "${match.displayName} (Watch Only)"
            }
            else -> "Pixel Watch Only"
        }
    }
}
