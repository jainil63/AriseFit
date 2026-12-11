package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AriseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun todayDateKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    private fun yesterdayDateKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return sdf.format(cal.time)
    }

    private fun <T> Flow<T>.handleStreamErrors(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- OBSERVE STREAMS ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .handleStreamErrors(OperationType.GET, path, userId)
        )
    }

    fun observeWorkouts(userId: String): Flow<List<WorkoutLog>> = flow {
        val path = "users/$userId/workouts"
        emitAll(
            db.collection("users").document(userId).collection("workouts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WorkoutLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeRoutines(userId: String): Flow<List<DailyRoutine>> = flow {
        val path = "users/$userId/routines"
        emitAll(
            db.collection("users").document(userId).collection("routines")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DailyRoutine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.scheduledTime }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeDailyLogs(userId: String): Flow<List<DailyActivityLog>> = flow {
        val path = "users/$userId/daily_logs"
        emitAll(
            db.collection("users").document(userId).collection("daily_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DailyActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeLeaderboard(userId: String): Flow<List<HunterProfile>> = flow {
        val path = "hunters"
        emitAll(
            db.collection("hunters")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(HunterProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalXp }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observePublicGuilds(userId: String): Flow<List<Guild>> = flow {
        val path = "guilds"
        emitAll(
            db.collection("guilds")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Guild::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.memberUids.size }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeMyGuilds(userId: String): Flow<List<Guild>> = flow {
        val path = "guilds"
        emitAll(
            db.collection("guilds")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Guild::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observePublicFeed(userId: String): Flow<List<AccountabilityEvent>> = flow {
        val path = "accountability_feed"
        emitAll(
            db.collection("accountability_feed")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AccountabilityEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeSquadFeed(userId: String): Flow<List<AccountabilityEvent>> = flow {
        val path = "accountability_feed"
        emitAll(
            db.collection("accountability_feed")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AccountabilityEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleStreamErrors(OperationType.LIST, path, userId)
        )
    }

    // --- BOOTSTRAP PROFILE ---
    suspend fun ensureInitializedProfile(defaultName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = defaultName.trim().ifBlank { "Shadow Hunter" }.take(30).coerceAtLeastLength(2)
        var currentPath = "users/$uid"
        var currentOp = OperationType.WRITE
        return try {
            val userDocRef = db.collection("users").document(uid)
            val hunterDocRef = db.collection("hunters").document(uid)

            currentOp = OperationType.GET
            currentPath = userDocRef.path
            val userSnap = userDocRef.get().await()
            if (!userSnap.exists()) {
                currentOp = OperationType.CREATE
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "fitnessGoal" to FitnessGoal.MONARCH_BALANCE.name,
                    "targetBodyZones" to listOf(BodyZone.CHEST.name, BodyZone.BACK.name, BodyZone.LEGS.name),
                    "restingHeartRate" to 58L,
                    "hrvMs" to 72L,
                    "sleepHours" to 7.5,
                    "fatiguePercent" to 25L,
                    "bodyWeightKg" to 72.0,
                    "heightCm" to 172.0,
                    "age" to 24L,
                    "bodyType" to BodyType.MEDIUM.name,
                    "onboardingCompleted" to false,
                    "dailySteps" to 8000L,
                    "sorenessLevel" to 3L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDocRef.set(payload).await()
            }

            currentOp = OperationType.GET
            currentPath = hunterDocRef.path
            val hunterSnap = hunterDocRef.get().await()
            if (!hunterSnap.exists()) {
                currentOp = OperationType.CREATE
                val hunterPayload = mapOf(
                    "userId" to uid,
                    "hunterName" to cleanName,
                    "rankTier" to HunterRankTier.E.name,
                    "level" to 1L,
                    "totalXp" to 0L,
                    "complianceRate" to 0L,
                    "streakDays" to 0L,
                    "weeklyWorkouts" to 0L,
                    "strStat" to 10L,
                    "agiStat" to 10L,
                    "vitStat" to 10L,
                    "endStat" to 10L,
                    "disStat" to 10L,
                    "boostsReceived" to 0L,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                hunterDocRef.set(hunterPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, currentOp, currentPath)
            Result.failure(e)
        }
    }

    // --- FIRST-TIME BODY ONBOARDING ---
    suspend fun completeBodyOnboarding(
        displayName: String,
        bodyType: BodyType,
        heightCm: Double,
        bodyWeightKg: Double,
        age: Long,
        goal: FitnessGoal,
        targetBodyZones: List<BodyZone>
    ): Result<Unit> {
        var path = "users/unknown"
        var op = OperationType.UPDATE
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Shadow Hunter" }.take(30).coerceAtLeastLength(2)
            ensureInitializedProfile(cleanName).getOrThrow()

            path = "users/$uid"
            op = OperationType.UPDATE
            val updates = mapOf(
                "displayName" to cleanName,
                "bodyType" to bodyType.name,
                "heightCm" to heightCm.coerceIn(100.0, 250.0),
                "bodyWeightKg" to bodyWeightKg.coerceIn(25.0, 350.0),
                "age" to age.coerceIn(13L, 100L),
                "fitnessGoal" to goal.name,
                "targetBodyZones" to targetBodyZones.map { it.name }.take(8).ifEmpty { listOf(BodyZone.FULL_BODY.name) },
                "onboardingCompleted" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()

            path = "hunters/$uid"
            op = OperationType.UPDATE
            db.collection("hunters").document(uid).update(
                mapOf(
                    "hunterName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    // --- UPDATE BIOMETRICS & PROFILE ---
    suspend fun updateBiometricsAndProfile(
        displayName: String,
        goal: FitnessGoal,
        targetBodyZones: List<BodyZone>,
        bodyType: BodyType,
        heightCm: Double,
        age: Long,
        restingHeartRate: Long,
        hrvMs: Long,
        sleepHours: Double,
        fatiguePercent: Long,
        bodyWeightKg: Double,
        dailySteps: Long,
        sorenessLevel: Long
    ): Result<Unit> {
        var path = "users/unknown"
        var op = OperationType.UPDATE
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Hunter" }.take(30).coerceAtLeastLength(2)
            ensureInitializedProfile(cleanName).getOrThrow()
            path = "users/$uid"
            op = OperationType.UPDATE
            val updates = mapOf(
                "displayName" to cleanName,
                "fitnessGoal" to goal.name,
                "targetBodyZones" to targetBodyZones.map { it.name }.take(8),
                "bodyType" to bodyType.name,
                "heightCm" to heightCm.coerceIn(100.0, 250.0),
                "age" to age.coerceIn(13L, 100L),
                "onboardingCompleted" to true,
                "restingHeartRate" to restingHeartRate.coerceIn(30L, 220L),
                "hrvMs" to hrvMs.coerceIn(5L, 250L),
                "sleepHours" to sleepHours.coerceIn(0.0, 24.0),
                "fatiguePercent" to fatiguePercent.coerceIn(0L, 100L),
                "bodyWeightKg" to bodyWeightKg.coerceIn(25.0, 350.0),
                "dailySteps" to dailySteps.coerceIn(0L, 150000L),
                "sorenessLevel" to sorenessLevel.coerceIn(1L, 10L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            path = "hunters/$uid"
            op = OperationType.UPDATE
            db.collection("hunters").document(uid).update(
                mapOf(
                    "hunterName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    // --- LOG WORKOUT + SYNC HEATMAP + SYNC HUNTER RANK + STREAK ---
    suspend fun logWorkout(
        title: String,
        bodyZone: BodyZone,
        rankDifficulty: RankDifficulty,
        durationMinutes: Long,
        totalVolumeKg: Double,
        setsCompleted: Long,
        repsCompleted: Long,
        rpe: Long,
        exercisesSummary: String?,
        aiAdjusted: Boolean,
        isFullDayExerciseComplete: Boolean = false,
        currentProfile: UserProfile?,
        currentHunter: HunterProfile?,
        todayLog: DailyActivityLog?,
        activeRoutinesCount: Int,
        completedTodayCount: Int,
        guild: Guild?
    ): Result<WorkoutCompletionResult> {
        var path = "users/unknown/workouts"
        var op = OperationType.CREATE
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "${bodyZone.label} Quest" }.take(80)
            val dateKey = todayDateKey()
            val baseXp = (durationMinutes.coerceIn(1L, 600L) * 4L) + (setsCompleted.coerceIn(1L, 100L) * 6L)
            val earnedXp = (baseXp * rankDifficulty.xpMultiplier).toLong().coerceIn(25L, 10000L)
            val previousStreak = currentHunter?.streakDays ?: 0L

            val docRef = db.collection("users").document(uid).collection("workouts").document()
            path = docRef.path
            op = OperationType.CREATE
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "bodyZone" to bodyZone.name,
                "rankDifficulty" to rankDifficulty.name,
                "durationMinutes" to durationMinutes.coerceIn(1L, 600L),
                "totalVolumeKg" to totalVolumeKg.coerceIn(0.0, 200000.0),
                "setsCompleted" to setsCompleted.coerceIn(1L, 100L),
                "repsCompleted" to repsCompleted.coerceIn(1L, 2000L),
                "xpEarned" to earnedXp,
                "rpe" to rpe.coerceIn(1L, 10L),
                "dateKey" to dateKey,
                "exercisesSummary" to exercisesSummary?.trim()?.take(300)?.ifBlank { null },
                "aiAdjusted" to aiAdjusted,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()

            // Update daily_logs for interactive heatmap
            path = "users/$uid/daily_logs/$dateKey"
            op = OperationType.WRITE
            updateDailyLogInternal(
                uid = uid,
                dateKey = dateKey,
                existingLog = todayLog,
                deltaWorkouts = 1L,
                deltaXp = earnedXp,
                addedBodyZone = bodyZone.name,
                routinesCompleted = completedTodayCount.toLong(),
                routinesTotal = activeRoutinesCount.toLong(),
                readinessScore = currentProfile?.computeReadinessScore()?.toLong()
            )

            // Sync Hunter profile stats, rank & streak (only increment streak when day's exercises are completed fully)
            path = "hunters/$uid"
            op = OperationType.WRITE
            val updatedHunter = syncHunterStatsInternal(
                uid = uid,
                currentHunter = currentHunter,
                displayName = currentProfile?.displayName ?: "Hunter",
                addedXp = earnedXp,
                bodyZone = bodyZone,
                compliancePercent = computeCompliancePercent(completedTodayCount, activeRoutinesCount),
                workoutIncrement = 1L,
                countsTowardWorkoutStreak = isFullDayExerciseComplete
            )
            val newStreak = updatedHunter.third
            val isDayOneComplete = isFullDayExerciseComplete && previousStreak == 0L && newStreak == 1L

            // Post to guild feed if user is in a guild
            if (guild != null) {
                path = "accountability_feed"
                op = OperationType.CREATE
                val streakNote = if (isFullDayExerciseComplete) "Day $newStreak Streak Complete! " else ""
                postAccountabilityEventInternal(
                    uid = uid,
                    guild = guild,
                    hunterName = updatedHunter.first,
                    rankTier = updatedHunter.second,
                    eventType = "WORKOUT",
                    summary = "${streakNote}Cleared ${rankDifficulty.label} $cleanTitle (${bodyZone.label}) • +$earnedXp XP",
                    xpEarned = earnedXp,
                    compliancePercent = computeCompliancePercent(completedTodayCount, activeRoutinesCount)
                )
            }

            Result.success(
                WorkoutCompletionResult(
                    xpEarned = earnedXp,
                    newStreakDays = newStreak,
                    completedDayOneStreak = isDayOneComplete,
                    streakCompletedToday = isFullDayExerciseComplete
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    // --- DAILY ROUTINES ---
    suspend fun addRoutine(
        title: String,
        scheduledTime: String,
        category: RoutineCategory,
        targetBodyZone: BodyZone?,
        xpReward: Long
    ): Result<Unit> {
        var path = "users/unknown/routines"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "Daily Quest" }.take(80)
            val cleanTime = scheduledTime.trim().ifBlank { "07:00" }.take(10).padStart(4, '0')
            val docRef = db.collection("users").document(uid).collection("routines").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "scheduledTime" to cleanTime,
                "category" to category.name,
                "targetBodyZone" to targetBodyZone?.name,
                "xpReward" to xpReward.coerceIn(5L, 500L),
                "active" to true,
                "streakCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRoutineCompletionToday(
        routine: DailyRoutine,
        allRoutines: List<DailyRoutine>,
        currentProfile: UserProfile?,
        currentHunter: HunterProfile?,
        todayLog: DailyActivityLog?,
        guild: Guild?,
        workoutsTodayCount: Int = 0,
        verifiedByLiveDrill: Boolean = false,
        proofNote: String? = null
    ): Result<Boolean> {
        var path = "users/unknown/routines/${routine.id}"
        var op = OperationType.UPDATE
        return try {
            val uid = requireUserId()
            require(routine.id.isNotBlank()) { "Routine ID cannot be blank" }
            val today = todayDateKey()
            val wasCompletedToday = routine.lastCompletedDate == today
            if (wasCompletedToday) {
                return Result.success(false)
            }

            val requiresExerciseProof =
                routine.category == RoutineCategory.FITNESS.name || !routine.targetBodyZone.isNullOrBlank()
            if (requiresExerciseProof && workoutsTodayCount <= 0 && !verifiedByLiveDrill) {
                return Result.failure(
                    IllegalStateException("Fitness routines require a logged workout today or completing the live drill.")
                )
            }

            val newStreak = (routine.streakCount + 1L).coerceAtMost(10000L)
            val docRef = db.collection("users").document(uid).collection("routines").document(routine.id)
            path = docRef.path
            op = OperationType.UPDATE
            docRef.update(
                mapOf(
                    "lastCompletedDate" to today,
                    "streakCount" to newStreak,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val activeList = allRoutines.filter { it.active }
            val totalActive = activeList.size.coerceAtLeast(1)
            val completedAfter = activeList.count { it.id == routine.id || it.lastCompletedDate == today }
            val compliance = computeCompliancePercent(completedAfter, totalActive)

            path = "users/$uid/daily_logs/$today"
            op = OperationType.WRITE
            updateDailyLogInternal(
                uid = uid,
                dateKey = today,
                existingLog = todayLog,
                deltaWorkouts = 0L,
                deltaXp = routine.xpReward,
                addedBodyZone = routine.targetBodyZone,
                routinesCompleted = completedAfter.toLong(),
                routinesTotal = totalActive.toLong(),
                readinessScore = currentProfile?.computeReadinessScore()?.toLong()
            )

            path = "hunters/$uid"
            op = OperationType.WRITE
            val updatedHunter = syncHunterStatsInternal(
                uid = uid,
                currentHunter = currentHunter,
                displayName = currentProfile?.displayName ?: "Hunter",
                addedXp = routine.xpReward,
                bodyZone = routine.targetBodyZone?.let { BodyZone.fromRaw(it) },
                compliancePercent = compliance,
                workoutIncrement = 0L,
                countsTowardWorkoutStreak = false
            )

            if (guild != null) {
                val evtType = if (compliance == 100L) "ROUTINE_CLEAR" else "CHECKIN"
                val proofTag = when {
                    workoutsTodayCount > 0 || verifiedByLiveDrill -> "[VERIFIED]"
                    else -> "[HABIT LOG]"
                }
                val cleanNote = proofNote?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
                val noteSuffix = if (cleanNote != null) " — \"$cleanNote\"" else ""
                val summaryText = if (compliance == 100L) {
                    "$proofTag 100% Daily Routine Compliance achieved! (+${routine.xpReward} XP)$noteSuffix"
                } else {
                    "$proofTag Completed: ${routine.title} ($compliance% compliance)$noteSuffix"
                }
                path = "accountability_feed"
                op = OperationType.CREATE
                postAccountabilityEventInternal(
                    uid = uid,
                    guild = guild,
                    hunterName = updatedHunter.first,
                    rankTier = updatedHunter.second,
                    eventType = evtType,
                    summary = summaryText,
                    xpEarned = routine.xpReward,
                    compliancePercent = compliance
                )
            }

            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRoutine(routineId: String): Result<Unit> {
        var path = "users/unknown/routines/$routineId"
        return try {
            val uid = requireUserId()
            require(routineId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("routines").document(routineId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- GUILDS & SOCIAL ACCOUNTABILITY ---
    suspend fun createGuild(
        name: String,
        focusGoal: String,
        visibility: String
    ): Result<String> {
        var path = "guilds"
        var op = OperationType.CREATE
        return try {
            val uid = requireUserId()
            ensureInitializedProfile(auth.currentUser?.displayName ?: "Shadow Hunter").getOrThrow()
            val cleanName = name.trim().ifBlank { "Ahjin Guild" }.take(40).coerceAtLeastLength(2)
            val cleanGoal = focusGoal.trim().ifBlank { "100% Daily Compliance" }.take(40).coerceAtLeastLength(2)
            val cleanVis = if (visibility == "INVITE_ONLY") "INVITE_ONLY" else "PUBLIC"
            val guildRef = db.collection("guilds").document()
            val inviteCode = "SYS" + guildRef.id.take(5).uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "X")
            path = guildRef.path
            op = OperationType.CREATE

            val guildPayload = mapOf(
                "name" to cleanName,
                "inviteCode" to inviteCode,
                "leaderId" to uid,
                "memberUids" to listOf(uid),
                "focusGoal" to cleanGoal,
                "visibility" to cleanVis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            guildRef.set(guildPayload).await()

            path = "guild_invites/$inviteCode"
            op = OperationType.CREATE
            db.collection("guild_invites").document(inviteCode).set(
                mapOf(
                    "guildId" to guildRef.id,
                    "leaderId" to uid,
                    "guildName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            path = "users/$uid"
            op = OperationType.UPDATE
            db.collection("users").document(uid).update(
                mapOf("activeGuildId" to guildRef.id, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            path = "hunters/$uid"
            op = OperationType.UPDATE
            db.collection("hunters").document(uid).update(
                mapOf("guildId" to guildRef.id, "updatedAt" to FieldValue.serverTimestamp())
            ).await()

            Result.success(guildRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun joinGuild(guild: Guild): Result<Unit> {
        var path = "guilds/${guild.id}"
        var op = OperationType.UPDATE
        return try {
            val uid = requireUserId()
            require(guild.id.isNotBlank())
            ensureInitializedProfile(auth.currentUser?.displayName ?: "Shadow Hunter").getOrThrow()
            if (!guild.memberUids.contains(uid)) {
                path = "guilds/${guild.id}"
                op = OperationType.UPDATE
                db.collection("guilds").document(guild.id).update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            path = "users/$uid"
            op = OperationType.UPDATE
            db.collection("users").document(uid).update(
                mapOf("activeGuildId" to guild.id, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            path = "hunters/$uid"
            op = OperationType.UPDATE
            db.collection("hunters").document(uid).update(
                mapOf("guildId" to guild.id, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun joinGuildByInviteCode(codeInput: String): Result<String> {
        val code = codeInput.trim().uppercase(Locale.US)
        var path = "guild_invites/$code"
        var op = OperationType.GET
        return try {
            val uid = requireUserId()
            require(code.length in 4..12 && code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invite code must be 4-12 alphanumeric characters."
            }
            ensureInitializedProfile(auth.currentUser?.displayName ?: "Shadow Hunter").getOrThrow()
            val inviteSnap = db.collection("guild_invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("No guild found for code $code."))
            }
            val guildId = inviteSnap.getString("guildId")
                ?: return Result.failure(IllegalStateException("Invalid invite record."))
            path = "guilds/$guildId"
            op = OperationType.UPDATE
            db.collection("guilds").document(guildId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            path = "users/$uid"
            op = OperationType.UPDATE
            db.collection("users").document(uid).update(
                mapOf("activeGuildId" to guildId, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            path = "hunters/$uid"
            op = OperationType.UPDATE
            db.collection("hunters").document(uid).update(
                mapOf("guildId" to guildId, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(guildId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun sendRallyBoost(targetHunter: HunterProfile): Result<Unit> {
        val path = "hunters/${targetHunter.userId}"
        return try {
            val uid = requireUserId()
            require(targetHunter.userId != uid) { "Cannot boost yourself." }
            db.collection("hunters").document(targetHunter.userId).update(
                mapOf(
                    "boostsReceived" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun postCustomCheckin(
        guild: Guild,
        hunter: HunterProfile?,
        message: String,
        compliancePercent: Long
    ): Result<Unit> {
        val path = "accountability_feed"
        return try {
            val uid = requireUserId()
            val cleanMsg = message.trim().ifBlank { "Daily system check-in completed." }.take(200)
            postAccountabilityEventInternal(
                uid = uid,
                guild = guild,
                hunterName = hunter?.hunterName ?: "Hunter",
                rankTier = hunter?.rankTier ?: HunterRankTier.E.name,
                eventType = "CHECKIN",
                summary = cleanMsg,
                xpEarned = 10L,
                compliancePercent = compliancePercent.coerceIn(0L, 100L)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- INTERNAL HELPERS ---
    private suspend fun updateDailyLogInternal(
        uid: String,
        dateKey: String,
        existingLog: DailyActivityLog?,
        deltaWorkouts: Long,
        deltaXp: Long,
        addedBodyZone: String?,
        routinesCompleted: Long,
        routinesTotal: Long,
        readinessScore: Long?
    ) {
        val docRef = db.collection("users").document(uid).collection("daily_logs").document(dateKey)
        val snap = docRef.get().await()
        val serverLog = if (snap.exists()) {
            snap.toObject(DailyActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
            null
        }
        val baseLog = serverLog ?: existingLog
        val newWorkouts = ((baseLog?.workoutsCount ?: 0L) + deltaWorkouts).coerceIn(0L, 50L)
        val newXp = ((baseLog?.xpEarned ?: 0L) + deltaXp).coerceIn(0L, 50000L)
        val safeTotal = routinesTotal.coerceIn(0L, 100L)
        val safeDone = routinesCompleted.coerceIn(0L, 100L)
        val compliance = if (safeTotal > 0L) ((safeDone * 100L) / safeTotal).coerceIn(0L, 100L) else (baseLog?.compliancePercent ?: 0L)
        val zones = (baseLog?.bodyZonesTrained ?: emptyList()).toMutableList()
        if (!addedBodyZone.isNullOrBlank() && !zones.contains(addedBodyZone) && zones.size < 10) {
            zones.add(addedBodyZone)
        }
        val intensity = when {
            newWorkouts >= 2L || (newWorkouts >= 1L && compliance >= 80L) -> 4L
            newWorkouts >= 1L || compliance >= 75L -> 3L
            compliance >= 40L || newXp >= 100L -> 2L
            newXp > 0L || safeDone > 0L -> 1L
            else -> 0L
        }

        if (!snap.exists()) {
            val payload = mapOf(
                "userId" to uid,
                "dateKey" to dateKey,
                "workoutsCount" to newWorkouts,
                "routinesCompleted" to safeDone,
                "routinesTotal" to safeTotal,
                "compliancePercent" to compliance,
                "xpEarned" to newXp,
                "intensityLevel" to intensity,
                "bodyZonesTrained" to zones,
                "readinessScore" to readinessScore?.coerceIn(0L, 100L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
        } else {
            val updates = mapOf(
                "workoutsCount" to newWorkouts,
                "routinesCompleted" to safeDone,
                "routinesTotal" to safeTotal,
                "compliancePercent" to compliance,
                "xpEarned" to newXp,
                "intensityLevel" to intensity,
                "bodyZonesTrained" to zones,
                "readinessScore" to readinessScore?.coerceIn(0L, 100L),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.update(updates).await()
        }
    }

    private suspend fun syncHunterStatsInternal(
        uid: String,
        currentHunter: HunterProfile?,
        displayName: String,
        addedXp: Long,
        bodyZone: BodyZone?,
        compliancePercent: Long,
        workoutIncrement: Long,
        countsTowardWorkoutStreak: Boolean = workoutIncrement > 0L
    ): Triple<String, String, Long> {
        val hunterRef = db.collection("hunters").document(uid)
        val snap = hunterRef.get().await()
        val existingHunter = if (snap.exists()) {
            snap.toObject(HunterProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
            null
        }
        val base = existingHunter ?: currentHunter

        val newXp = ((base?.totalXp ?: 0L) + addedXp).coerceIn(0L, 100000000L)
        val newLevel = (1L + (newXp / 350L)).coerceIn(1L, 999L)
        val newRank = HunterRankTier.fromXp(newXp).name
        val cleanName = (base?.hunterName ?: displayName).trim().ifBlank { "Hunter" }.take(30).coerceAtLeastLength(2)
        val today = todayDateKey()
        val yesterday = yesterdayDateKey()
        val prevActive = base?.lastActiveDate
        val prevStreak = base?.streakDays ?: 0L
        val newStreak = if (countsTowardWorkoutStreak) {
            when {
                prevActive == today -> prevStreak.coerceAtLeast(1L)
                prevActive == yesterday -> (prevStreak + 1L).coerceAtMost(10000L)
                else -> 1L
            }
        } else {
            prevStreak
        }
        val strGain = if (bodyZone in listOf(BodyZone.CHEST, BodyZone.BACK, BodyZone.SHOULDERS, BodyZone.ARMS, BodyZone.FULL_BODY)) 2L else 0L
        val agiGain = if (bodyZone in listOf(BodyZone.CARDIO, BodyZone.FULL_BODY)) 2L else 0L
        val vitGain = if (bodyZone == BodyZone.CORE || workoutIncrement == 0L) 1L else 0L
        val endGain = if (bodyZone in listOf(BodyZone.LEGS, BodyZone.CARDIO, BodyZone.FULL_BODY)) 2L else 0L
        val disGain = if (workoutIncrement == 0L || compliancePercent >= 75L) 2L else 1L

        val strVal = ((base?.strStat ?: 10L) + strGain).coerceIn(1L, 999L)
        val agiVal = ((base?.agiStat ?: 10L) + agiGain).coerceIn(1L, 999L)
        val vitVal = ((base?.vitStat ?: 10L) + vitGain).coerceIn(1L, 999L)
        val endVal = ((base?.endStat ?: 10L) + endGain).coerceIn(1L, 999L)
        val disVal = ((base?.disStat ?: 10L) + disGain).coerceIn(1L, 999L)
        val weeklyVal = ((base?.weeklyWorkouts ?: 0L) + workoutIncrement).coerceIn(0L, 200L)

        if (!snap.exists()) {
            val createPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "hunterName" to cleanName,
                "rankTier" to newRank,
                "level" to newLevel,
                "totalXp" to newXp,
                "complianceRate" to compliancePercent.coerceIn(0L, 100L),
                "streakDays" to newStreak,
                "weeklyWorkouts" to weeklyVal,
                "strStat" to strVal,
                "agiStat" to agiVal,
                "vitStat" to vitVal,
                "endStat" to endVal,
                "disStat" to disVal,
                "boostsReceived" to 0L,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (countsTowardWorkoutStreak) {
                createPayload["lastActiveDate"] = today
            }
            hunterRef.set(createPayload).await()
        } else {
            val updates = mutableMapOf<String, Any>(
                "hunterName" to cleanName,
                "rankTier" to newRank,
                "level" to newLevel,
                "totalXp" to newXp,
                "complianceRate" to compliancePercent.coerceIn(0L, 100L),
                "streakDays" to newStreak,
                "weeklyWorkouts" to weeklyVal,
                "strStat" to strVal,
                "agiStat" to agiVal,
                "vitStat" to vitVal,
                "endStat" to endVal,
                "disStat" to disVal,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (countsTowardWorkoutStreak) {
                updates["lastActiveDate"] = today
            }
            hunterRef.update(updates).await()
        }
        return Triple(cleanName, newRank, newStreak)
    }

    private suspend fun postAccountabilityEventInternal(
        uid: String,
        guild: Guild,
        hunterName: String,
        rankTier: String,
        eventType: String,
        summary: String,
        xpEarned: Long,
        compliancePercent: Long
    ) {
        val eventRef = db.collection("accountability_feed").document()
        val visibility = if (guild.visibility == "PUBLIC") "PUBLIC" else "SQUAD"
        val payload = mapOf(
            "guildId" to guild.id,
            "userId" to uid,
            "hunterName" to hunterName.take(30).coerceAtLeastLength(2),
            "rankTier" to rankTier,
            "eventType" to eventType,
            "summary" to summary.take(200),
            "xpEarned" to xpEarned.coerceIn(0L, 50000L),
            "compliancePercent" to compliancePercent.coerceIn(0L, 100L),
            "visibility" to visibility,
            "memberUids" to guild.memberUids.take(50),
            "createdAt" to FieldValue.serverTimestamp()
        )
        eventRef.set(payload).await()
    }

    private fun computeCompliancePercent(done: Int, total: Int): Long {
        if (total <= 0) return 100L
        return ((done * 100L) / total).coerceIn(0L, 100L)
    }

    private fun String.coerceAtLeastLength(min: Int): String {
        return if (this.length >= min) this else this.padEnd(min, '_')
    }
}
