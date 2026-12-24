package com.flekx.app.data.cloud

import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.dao.CoachDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.preferences.UserPreferencesRepository
import com.flekx.app.di.FirebaseServices
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.pipeline.AggregateFunction
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class SyncStats(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
)

data class CloudAggregateSummary(
    val cloudFoodLogsCount: Long = 0L,
    val cloudTotalKcal: Double = 0.0,
    val cloudWorkoutsCount: Long = 0L,
)

@Singleton
class FirestoreCloudSyncRepository @Inject constructor(
    private val firebase: FirebaseServices,
    private val nutritionDao: NutritionDao,
    private val workoutDao: WorkoutDao,
    private val biometricsDao: BiometricsDao,
    private val coachDao: CoachDao,
    private val prefsRepo: UserPreferencesRepository,
) {
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun triggerBackgroundPush() {
        if (firebase.auth?.currentUser == null || firebase.db == null) return
        backgroundScope.launch {
            runCatching { pushLocalToCloud() }
        }
    }

    suspend fun syncBidirectional(): Result<SyncStats> = withContext(Dispatchers.IO) {
        runCatching {
            val pushed = pushLocalToCloud().getOrThrow()
            val pulled = pullCloudToLocal().getOrThrow()
            SyncStats(pushedCount = pushed.pushedCount, pulledCount = pulled.pulledCount)
        }
    }

    suspend fun pushLocalToCloud(): Result<SyncStats> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = firebase.auth ?: error("Firebase is not configured. Add app/google-services.json to enable Cloud Sync.")
            val db = firebase.db ?: error("Firestore is not configured. Add app/google-services.json to enable Cloud Sync.")
            val user = auth.currentUser ?: error("Sign in with Google first to sync to Firestore.")
            val uid = user.uid
            val now = System.currentTimeMillis()
            val userDoc = db.collection("users").document(uid)

            val writes = mutableListOf<Pair<DocumentReference, Map<String, Any?>>>()
            writes.add(
                userDoc to FirestoreMappers.userProfileToMap(
                    email = user.email ?: "user@flekx.app",
                    displayName = user.displayName.orEmpty(),
                    lastSyncedAt = now,
                ),
            )

            nutritionDao.getAllFoodLogs().forEach { entry ->
                writes.add(
                    userDoc.collection("food_logs").document(FirestoreMappers.foodLogDocId(entry)) to
                        FirestoreMappers.foodLogToMap(entry, now),
                )
            }

            nutritionDao.getAllTargets().forEach { target ->
                writes.add(
                    userDoc.collection("nutrition_targets").document(FirestoreMappers.targetDocId(target)) to
                        FirestoreMappers.targetToMap(target, now),
                )
            }

            biometricsDao.getAllDailyMetrics().forEach { metrics ->
                writes.add(
                    userDoc.collection("daily_metrics").document(metrics.date) to
                        FirestoreMappers.dailyMetricsToMap(metrics, now),
                )
            }

            val exerciseNamesById = workoutDao.getAllExercises().associate { it.id to it.name }
            workoutDao.getAllSessions().forEach { session ->
                val sets = workoutDao.getSetsForSession(session.id)
                writes.add(
                    userDoc.collection("workout_sessions").document(FirestoreMappers.workoutSessionDocId(session)) to
                        FirestoreMappers.workoutSessionToMap(session, sets, exerciseNamesById, now),
                )
            }

            coachDao.getAllMemories().forEach { mem ->
                writes.add(
                    userDoc.collection("coach_memory").document(FirestoreMappers.coachMemoryDocId(mem)) to
                        FirestoreMappers.coachMemoryToMap(mem),
                )
            }

            for (chunk in writes.chunked(400)) {
                val batch = db.batch()
                for ((ref, payload) in chunk) {
                    batch.set(ref, payload, SetOptions.merge())
                }
                batch.commit().await()
            }

            prefsRepo.setLastCloudSyncAt(now)
            SyncStats(pushedCount = writes.size)
        }
    }

    suspend fun pullCloudToLocal(): Result<SyncStats> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = firebase.auth ?: error("Firebase is not configured. Add app/google-services.json to enable Cloud Sync.")
            val db = firebase.db ?: error("Firestore is not configured. Add app/google-services.json to enable Cloud Sync.")
            val user = auth.currentUser ?: error("Sign in with Google first to restore from Firestore.")
            val userDoc = db.collection("users").document(user.uid)
            var pulled = 0

            // 1. Food logs (dedup by timestamp)
            val existingTimestamps = nutritionDao.getAllFoodLogs().map { it.timestamp }.toHashSet()
            val foodDocs = userDoc.collection("food_logs").get().await()
            for (doc in foodDocs.documents) {
                val entry = FirestoreMappers.mapToFoodLog(doc.data.orEmpty()) ?: continue
                if (entry.timestamp !in existingTimestamps) {
                    nutritionDao.insertFoodLog(entry)
                    existingTimestamps.add(entry.timestamp)
                    pulled++
                }
            }

            // 2. Nutrition targets
            val existingTargets = nutritionDao.getAllTargets()
                .map { Triple(it.effectiveFromDate, it.goalType, it.kcalTarget) }
                .toHashSet()
            val targetDocs = userDoc.collection("nutrition_targets").get().await()
            for (doc in targetDocs.documents) {
                val target = FirestoreMappers.mapToTarget(doc.data.orEmpty()) ?: continue
                val key = Triple(target.effectiveFromDate, target.goalType, target.kcalTarget)
                if (key !in existingTargets) {
                    nutritionDao.insertTarget(target)
                    existingTargets.add(key)
                    pulled++
                }
            }

            // 3. Daily metrics (date is PK)
            val metricsDocs = userDoc.collection("daily_metrics").get().await()
            val remoteMetrics = metricsDocs.documents.mapNotNull {
                FirestoreMappers.mapToDailyMetrics(it.data.orEmpty())
            }
            if (remoteMetrics.isNotEmpty()) {
                biometricsDao.upsertAllDailyMetrics(remoteMetrics)
                pulled += remoteMetrics.size
            }

            // 4. Workout sessions & sets (dedup by startedAt)
            val existingSessionStarts = workoutDao.getAllSessions().map { it.startedAt }.toHashSet()
            val exerciseIdsByName = workoutDao.getAllExercises().associate { it.name.lowercase() to it.id }
            val sessionDocs = userDoc.collection("workout_sessions").get().await()
            for (doc in sessionDocs.documents) {
                val (session, sets) = FirestoreMappers.mapToWorkoutSessionAndSets(
                    doc.data.orEmpty(),
                    exerciseIdsByName,
                ) ?: continue
                if (session.startedAt !in existingSessionStarts) {
                    val newSessionId = workoutDao.insertSession(session)
                    if (sets.isNotEmpty()) {
                        workoutDao.insertLoggedSets(sets.map { it.copy(sessionId = newSessionId) })
                    }
                    existingSessionStarts.add(session.startedAt)
                    pulled++
                }
            }

            // 5. Coach memory (dedup by category + content)
            val existingMemories = coachDao.getAllMemories().map { it.category to it.content }.toHashSet()
            val memDocs = userDoc.collection("coach_memory").get().await()
            for (doc in memDocs.documents) {
                val mem = FirestoreMappers.mapToCoachMemory(doc.data.orEmpty()) ?: continue
                if ((mem.category to mem.content) !in existingMemories) {
                    coachDao.insertMemory(mem)
                    existingMemories.add(mem.category to mem.content)
                    pulled++
                }
            }

            prefsRepo.setLastCloudSyncAt(System.currentTimeMillis())
            SyncStats(pulledCount = pulled)
        }
    }

    /**
     * Server-side summary via Firestore Enterprise `db.pipeline()` `.aggregate()` stages.
     */
    suspend fun fetchCloudAggregateSummary(): Result<CloudAggregateSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = firebase.auth ?: return@runCatching CloudAggregateSummary()
            val db = firebase.db ?: return@runCatching CloudAggregateSummary()
            val uid = auth.currentUser?.uid ?: return@runCatching CloudAggregateSummary()

            val foodSnap = db.pipeline()
                .collection("users/$uid/food_logs")
                .aggregate(
                    AggregateFunction.countAll().alias("foodCount"),
                    AggregateFunction.sum("kcal").alias("totalKcal"),
                )
                .execute()
                .await()

            val workoutSnap = db.pipeline()
                .collection("users/$uid/workout_sessions")
                .aggregate(
                    AggregateFunction.countAll().alias("workoutCount"),
                )
                .execute()
                .await()

            val foodRow = foodSnap.results.firstOrNull()
            val workoutRow = workoutSnap.results.firstOrNull()

            CloudAggregateSummary(
                cloudFoodLogsCount = (foodRow?.get("foodCount") as? Number)?.toLong() ?: 0L,
                cloudTotalKcal = (foodRow?.get("totalKcal") as? Number)?.toDouble() ?: 0.0,
                cloudWorkoutsCount = (workoutRow?.get("workoutCount") as? Number)?.toLong() ?: 0L,
            )
        }
    }
}
