package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountabilityEvent
import com.example.data.AiCoachCalibration
import com.example.data.AriseRepository
import com.example.data.BodyType
import com.example.data.BodyZone
import com.example.data.DailyActivityLog
import com.example.data.DailyRoutine
import com.example.data.FitnessGoal
import com.example.data.Guild
import com.example.data.HunterProfile
import com.example.data.RankDifficulty
import com.example.data.RoutineCategory
import com.example.data.SystemAiCoachRepository
import com.example.data.UserProfile
import com.example.data.WorkoutLog
import com.example.pose.BodyScanHistoryStore
import com.example.pose.BodyScanResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiCalibrationState {
    data object Idle : AiCalibrationState
    data object Loading : AiCalibrationState
    data class Success(val calibration: AiCoachCalibration) : AiCalibrationState
    data class Error(val message: String) : AiCalibrationState
}

sealed interface AiChatState {
    data object Idle : AiChatState
    data object Loading : AiChatState
    data class Streaming(val text: String) : AiChatState
    data class Success(val text: String) : AiChatState
    data class Error(val message: String) : AiChatState
}

data class StreakCelebration(
    val streakDays: Long,
    val xpEarned: Long,
    val workoutTitle: String,
    val isDayOne: Boolean
)

data class DashboardBundle(
    val profile: UserProfile?,
    val hunter: HunterProfile?,
    val workouts: List<WorkoutLog>,
    val routines: List<DailyRoutine>,
    val dailyLogs: List<DailyActivityLog>
)

data class SocialBundle(
    val leaderboard: List<HunterProfile>,
    val publicGuilds: List<Guild>,
    val myGuilds: List<Guild>,
    val feed: List<AccountabilityEvent>
)

class AriseViewModel(
    private val repository: AriseRepository,
    private val aiCoach: SystemAiCoachRepository,
    val currentUserId: String,
    private val defaultDisplayName: String,
    private val bodyScanStore: BodyScanHistoryStore? = null
) : ViewModel() {

    private fun <T> Flow<T>.asUiState(tag: String, fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val dashboardState: StateFlow<UiState<DashboardBundle>> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeLeaderboard(currentUserId),
        repository.observeWorkouts(currentUserId),
        repository.observeRoutines(currentUserId),
        repository.observeDailyLogs(currentUserId)
    ) { profile, hunters, workouts, routines, logs ->
        val myHunter = hunters.firstOrNull { it.userId == currentUserId }
        DashboardBundle(
            profile = profile,
            hunter = myHunter,
            workouts = workouts,
            routines = routines,
            dailyLogs = logs
        )
    }.asUiState(TAG, "Failed to sync System HUD data")

    val socialState: StateFlow<UiState<SocialBundle>> = combine(
        repository.observeLeaderboard(currentUserId),
        repository.observePublicGuilds(currentUserId),
        repository.observeMyGuilds(currentUserId),
        repository.observePublicFeed(currentUserId),
        repository.observeSquadFeed(currentUserId)
    ) { leaderboard, publicGuilds, myGuilds, publicFeed, squadFeed ->
        val mergedFeed = (publicFeed + squadFeed)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        SocialBundle(
            leaderboard = leaderboard,
            publicGuilds = publicGuilds,
            myGuilds = myGuilds,
            feed = mergedFeed
        )
    }.asUiState(TAG, "Failed to sync Guild & Hunter Rankings")

    private val _aiCalibrationState = MutableStateFlow<AiCalibrationState>(AiCalibrationState.Idle)
    val aiCalibrationState: StateFlow<AiCalibrationState> = _aiCalibrationState.asStateFlow()

    private val _aiChatState = MutableStateFlow<AiChatState>(AiChatState.Idle)
    val aiChatState: StateFlow<AiChatState> = _aiChatState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _streakCelebration = MutableStateFlow<StreakCelebration?>(null)
    val streakCelebration: StateFlow<StreakCelebration?> = _streakCelebration.asStateFlow()

    private val _isSavingOnboarding = MutableStateFlow(false)
    val isSavingOnboarding: StateFlow<Boolean> = _isSavingOnboarding.asStateFlow()

    private val _selectedHeatmapDate = MutableStateFlow(repository.todayDateKey())
    val selectedHeatmapDate: StateFlow<String> = _selectedHeatmapDate.asStateFlow()

    private val _bodyScanHistory = MutableStateFlow(bodyScanStore?.loadHistory(currentUserId) ?: emptyList())
    val bodyScanHistory: StateFlow<List<BodyScanResult>> = _bodyScanHistory.asStateFlow()

    private val _latestBodyScan = MutableStateFlow(bodyScanStore?.loadLatestScan(currentUserId))
    val latestBodyScan: StateFlow<BodyScanResult?> = _latestBodyScan.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureInitializedProfile(defaultDisplayName)
            result.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to initialize Hunter profile."
            }
        }
    }

    fun todayDateKey(): String = repository.todayDateKey()

    fun selectHeatmapDate(dateKey: String) {
        _selectedHeatmapDate.value = dateKey
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun dismissStreakCelebration() {
        _streakCelebration.value = null
    }

    fun saveBodyScanResult(result: BodyScanResult) {
        val updated = bodyScanStore?.saveScan(currentUserId, result)
            ?: (listOf(result) + _bodyScanHistory.value).take(5)
        _bodyScanHistory.value = updated
        _latestBodyScan.value = result
        _bannerMessage.value = "[SYSTEM RANK ASSIGNED] ${result.bodyRank.label} (${result.physiqueScore}/100) • Focus: ${result.priorityWeakZone.label}"
    }

    fun applyScannedFocusZone(zone: BodyZone) {
        val profile = (dashboardState.value as? UiState.Success)?.data?.profile ?: return
        val existingZones = profile.targetBodyZones.map { BodyZone.fromRaw(it) }
        val updatedZones = (listOf(zone) + existingZones.filterNot { it == zone }).take(4)
        viewModelScope.launch {
            repository.updateBiometricsAndProfile(
                displayName = profile.displayName,
                goal = FitnessGoal.fromRaw(profile.fitnessGoal),
                targetBodyZones = updatedZones,
                bodyType = BodyType.fromRaw(profile.bodyType),
                heightCm = profile.heightCm,
                age = profile.age,
                restingHeartRate = profile.restingHeartRate,
                hrvMs = profile.hrvMs,
                sleepHours = profile.sleepHours,
                fatiguePercent = profile.fatiguePercent,
                bodyWeightKg = profile.bodyWeightKg,
                dailySteps = profile.dailySteps,
                sorenessLevel = profile.sorenessLevel
            ).onSuccess {
                _bannerMessage.value = "[SYSTEM] ${zone.label} set as your primary Body Focus Zone!"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to update focus zone."
            }
        }
    }

    fun completeBodyOnboarding(
        displayName: String,
        bodyType: BodyType,
        heightCm: Double,
        bodyWeightKg: Double,
        age: Long,
        goal: FitnessGoal,
        targetZones: List<BodyZone>,
        onCompleted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSavingOnboarding.value = true
            repository.completeBodyOnboarding(
                displayName = displayName,
                bodyType = bodyType,
                heightCm = heightCm,
                bodyWeightKg = bodyWeightKg,
                age = age,
                goal = goal,
                targetBodyZones = targetZones
            ).onSuccess {
                _bannerMessage.value = "[SYSTEM AWAKENED] Exercises tailored for ${bodyType.label}!"
                onCompleted()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to save body profile."
            }
            _isSavingOnboarding.value = false
        }
    }

    fun updateBiometricsAndProfile(
        displayName: String,
        goal: FitnessGoal,
        targetZones: List<BodyZone>,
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
    ) {
        viewModelScope.launch {
            repository.updateBiometricsAndProfile(
                displayName = displayName,
                goal = goal,
                targetBodyZones = targetZones.ifEmpty { listOf(BodyZone.FULL_BODY) },
                bodyType = bodyType,
                heightCm = heightCm,
                age = age,
                restingHeartRate = restingHeartRate,
                hrvMs = hrvMs,
                sleepHours = sleepHours,
                fatiguePercent = fatiguePercent,
                bodyWeightKg = bodyWeightKg,
                dailySteps = dailySteps,
                sorenessLevel = sorenessLevel
            ).onSuccess {
                _bannerMessage.value = "[SYSTEM] Biometric & body telemetry calibrated."
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to update biometrics."
            }
        }
    }

    fun logWorkout(
        title: String,
        bodyZone: BodyZone,
        rankDifficulty: RankDifficulty,
        durationMinutes: Long,
        totalVolumeKg: Double,
        setsCompleted: Long,
        repsCompleted: Long,
        rpe: Long,
        exercisesSummary: String?,
        aiAdjusted: Boolean = false,
        isFullDayExerciseComplete: Boolean = false
    ) {
        val dash = (dashboardState.value as? UiState.Success)?.data ?: return
        val social = (socialState.value as? UiState.Success)?.data
        val today = todayDateKey()
        val todayLog = dash.dailyLogs.firstOrNull { it.dateKey == today }
        val activeRoutines = dash.routines.filter { it.active }
        val completedToday = activeRoutines.count { it.lastCompletedDate == today }
        val activeGuild = resolveActiveGuild(dash.profile, social)

        viewModelScope.launch {
            repository.logWorkout(
                title = title,
                bodyZone = bodyZone,
                rankDifficulty = rankDifficulty,
                durationMinutes = durationMinutes,
                totalVolumeKg = totalVolumeKg,
                setsCompleted = setsCompleted,
                repsCompleted = repsCompleted,
                rpe = rpe,
                exercisesSummary = exercisesSummary,
                aiAdjusted = aiAdjusted,
                isFullDayExerciseComplete = isFullDayExerciseComplete,
                currentProfile = dash.profile,
                currentHunter = dash.hunter,
                todayLog = todayLog,
                activeRoutinesCount = activeRoutines.size,
                completedTodayCount = completedToday,
                guild = activeGuild
            ).onSuccess { completion ->
                when {
                    completion.completedDayOneStreak -> {
                        _bannerMessage.value = "[DAY 1 STREAK COMPLETE!] +${completion.xpEarned} XP awarded!"
                        _streakCelebration.value = StreakCelebration(
                            streakDays = completion.newStreakDays,
                            xpEarned = completion.xpEarned,
                            workoutTitle = title,
                            isDayOne = true
                        )
                    }
                    completion.streakCompletedToday -> {
                        _bannerMessage.value = "[DAY ${completion.newStreakDays} STREAK COMPLETE!] +${completion.xpEarned} XP!"
                        _streakCelebration.value = StreakCelebration(
                            streakDays = completion.newStreakDays,
                            xpEarned = completion.xpEarned,
                            workoutTitle = title,
                            isDayOne = false
                        )
                    }
                    else -> {
                        _bannerMessage.value = "[QUEST CLEARED] +${completion.xpEarned} XP! Finish Today's full Weekly Plan to advance your Day Streak."
                    }
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to log workout."
            }
        }
    }

    fun addRoutine(
        title: String,
        scheduledTime: String,
        category: RoutineCategory,
        targetBodyZone: BodyZone?,
        xpReward: Long
    ) {
        viewModelScope.launch {
            repository.addRoutine(title, scheduledTime, category, targetBodyZone, xpReward)
                .onSuccess {
                    _bannerMessage.value = "[SYSTEM] Daily routine quest registered."
                }
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Failed to add routine."
                }
        }
    }

    fun completeRoutineToday(
        routine: DailyRoutine,
        verifiedByLiveDrill: Boolean = false,
        proofNote: String? = null
    ) {
        val dash = (dashboardState.value as? UiState.Success)?.data ?: return
        val social = (socialState.value as? UiState.Success)?.data
        val today = todayDateKey()
        val todayLog = dash.dailyLogs.firstOrNull { it.dateKey == today }
        val todayWorkoutsCount = dash.workouts.count { it.dateKey == today }
        val activeGuild = resolveActiveGuild(dash.profile, social)

        viewModelScope.launch {
            repository.toggleRoutineCompletionToday(
                routine = routine,
                allRoutines = dash.routines,
                currentProfile = dash.profile,
                currentHunter = dash.hunter,
                todayLog = todayLog,
                guild = activeGuild,
                workoutsTodayCount = todayWorkoutsCount,
                verifiedByLiveDrill = verifiedByLiveDrill,
                proofNote = proofNote
            ).onSuccess { completedNow ->
                if (completedNow) {
                    val tag = if (todayWorkoutsCount > 0 || verifiedByLiveDrill) "[VERIFIED CLEAR]" else "[HABIT CLEAR]"
                    _bannerMessage.value = "$tag ${routine.title} (+${routine.xpReward} XP)"
                } else {
                    _bannerMessage.value = "Already cleared today."
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to complete routine."
            }
        }
    }

    fun deleteRoutine(routineId: String) {
        viewModelScope.launch {
            repository.deleteRoutine(routineId)
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Failed to delete routine."
                }
        }
    }

    fun runAiCalibration() {
        val dash = (dashboardState.value as? UiState.Success)?.data ?: return
        val profile = dash.profile ?: UserProfile(userId = currentUserId, displayName = defaultDisplayName)
        val today = todayDateKey()
        val activeRoutines = dash.routines.filter { it.active }
        val completedToday = activeRoutines.count { it.lastCompletedDate == today }
        val compliance = if (activeRoutines.isEmpty()) 100 else (completedToday * 100) / activeRoutines.size

        viewModelScope.launch {
            _aiCalibrationState.value = AiCalibrationState.Loading
            val result = aiCoach.generateBiometricCalibration(
                profile = profile,
                hunter = dash.hunter,
                recentWorkouts = dash.workouts,
                routines = dash.routines,
                todayCompliance = compliance
            )
            result.onSuccess { cal ->
                _aiCalibrationState.value = AiCalibrationState.Success(cal)
            }.onFailure { err ->
                _aiCalibrationState.value = AiCalibrationState.Error(
                    err.localizedMessage ?: "System Architect calibration failed."
                )
            }
        }
    }

    fun applyAiSuggestedRoutine(cal: AiCoachCalibration) {
        addRoutine(
            title = cal.suggestedRoutineTitle,
            scheduledTime = cal.suggestedRoutineTime,
            category = cal.suggestedRoutineCategory,
            targetBodyZone = cal.targetBodyZone,
            xpReward = 75L
        )
    }

    fun askAiCoach(question: String) {
        val clean = question.trim()
        if (clean.isBlank()) return
        val dash = (dashboardState.value as? UiState.Success)?.data ?: return
        val profile = dash.profile ?: UserProfile(userId = currentUserId, displayName = defaultDisplayName)
        val today = todayDateKey()
        val activeRoutines = dash.routines.filter { it.active }
        val completedToday = activeRoutines.count { it.lastCompletedDate == today }
        val compliance = if (activeRoutines.isEmpty()) 100 else (completedToday * 100) / activeRoutines.size

        viewModelScope.launch {
            _aiChatState.value = AiChatState.Loading
            var latestText = ""
            try {
                aiCoach.streamSystemCoachResponse(
                    userQuestion = clean,
                    profile = profile,
                    hunter = dash.hunter,
                    recentWorkouts = dash.workouts,
                    todayCompliance = compliance
                ).collect { accumulated ->
                    latestText = accumulated
                    _aiChatState.value = AiChatState.Streaming(accumulated)
                }
                _aiChatState.value = if (latestText.isNotBlank()) {
                    AiChatState.Success(latestText)
                } else {
                    AiChatState.Error("System Architect returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI stream timed out", e)
                _aiChatState.value = AiChatState.Error("Coach response timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI stream failed", e)
                _aiChatState.value = AiChatState.Error(e.localizedMessage ?: "Coach stream failed.")
            }
        }
    }

    fun createGuild(name: String, focusGoal: String, isPrivate: Boolean) {
        viewModelScope.launch {
            repository.createGuild(
                name = name,
                focusGoal = focusGoal,
                visibility = if (isPrivate) "INVITE_ONLY" else "PUBLIC"
            ).onSuccess {
                _bannerMessage.value = "[SYSTEM] Accountability Guild founded."
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to create guild."
            }
        }
    }

    fun joinGuild(guild: Guild) {
        viewModelScope.launch {
            repository.joinGuild(guild)
                .onSuccess {
                    _bannerMessage.value = "[SYSTEM] Joined ${guild.name}."
                }
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Failed to join guild."
                }
        }
    }

    fun joinGuildByCode(code: String) {
        viewModelScope.launch {
            repository.joinGuildByInviteCode(code)
                .onSuccess {
                    _bannerMessage.value = "[SYSTEM] Guild invite accepted."
                }
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Invalid invite code."
                }
        }
    }

    fun sendRallyBoost(hunter: HunterProfile) {
        viewModelScope.launch {
            repository.sendRallyBoost(hunter)
                .onSuccess {
                    _bannerMessage.value = "[RALLY BOOST] Sent System energy to ${hunter.hunterName}!"
                }
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Failed to boost hunter."
                }
        }
    }

    fun postGuildCheckin(guild: Guild, message: String) {
        val dash = (dashboardState.value as? UiState.Success)?.data ?: return
        val today = todayDateKey()
        val activeRoutines = dash.routines.filter { it.active }
        val completedToday = activeRoutines.count { it.lastCompletedDate == today }
        val compliance = if (activeRoutines.isEmpty()) 100L else ((completedToday * 100L) / activeRoutines.size)

        viewModelScope.launch {
            repository.postCustomCheckin(guild, dash.hunter, message, compliance)
                .onSuccess {
                    _bannerMessage.value = "[GUILD] Check-in broadcasted to squad."
                }
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Failed to post check-in."
                }
        }
    }

    private fun resolveActiveGuild(profile: UserProfile?, social: SocialBundle?): Guild? {
        if (social == null) return null
        val targetId = profile?.activeGuildId
        return social.myGuilds.firstOrNull { it.id == targetId } ?: social.myGuilds.firstOrNull()
    }

    private companion object {
        const val TAG = "AriseVM"
    }
}
