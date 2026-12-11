package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BodyType(
    val label: String,
    val subtitle: String,
    val defaultGoal: FitnessGoal
) {
    TOO_MUCH_FATTY("Too Much Fatty", "Joint-safe fat burn & steady metabolic base", FitnessGoal.FAT_LOSS),
    FATTY("Fatty", "Metabolic conditioning & fat-loss recomp", FitnessGoal.FAT_LOSS),
    MEDIUM("Medium", "Balanced hypertrophy & athletic power", FitnessGoal.MONARCH_BALANCE),
    SKINNY("Skinny", "Lean muscle building & compound strength", FitnessGoal.HYPERTROPHY),
    TOO_SKINNY("Too Skinny", "Mass & strength overload with smart recovery", FitnessGoal.STRENGTH);

    companion object {
        fun fromRaw(raw: String?): BodyType =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class BodyZone(val label: String, val statTag: String) {
    CHEST("Chest", "STR"),
    BACK("Back", "STR"),
    SHOULDERS("Shoulders", "STR"),
    ARMS("Arms", "STR"),
    CORE("Core", "VIT"),
    LEGS("Legs", "END"),
    CARDIO("Cardio", "AGI"),
    FULL_BODY("Full Body", "ALL");

    companion object {
        fun fromRaw(raw: String?): BodyZone =
            entries.firstOrNull { it.name == raw } ?: FULL_BODY
    }
}

enum class RankDifficulty(val label: String, val xpMultiplier: Double) {
    E("E-Rank", 1.0),
    D("D-Rank", 1.25),
    C("C-Rank", 1.5),
    B("B-Rank", 1.85),
    A("A-Rank", 2.25),
    S("S-Rank", 3.0);

    companion object {
        fun fromRaw(raw: String?): RankDifficulty =
            entries.firstOrNull { it.name == raw } ?: C
    }
}

enum class FitnessGoal(val label: String) {
    HYPERTROPHY("Hypertrophy"),
    STRENGTH("Strength"),
    FAT_LOSS("Fat Loss"),
    ENDURANCE("Endurance"),
    MONARCH_BALANCE("Monarch Balance");

    companion object {
        fun fromRaw(raw: String?): FitnessGoal =
            entries.firstOrNull { it.name == raw } ?: MONARCH_BALANCE
    }
}

enum class RoutineCategory(val label: String) {
    FITNESS("Fitness"),
    NUTRITION("Nutrition"),
    RECOVERY("Recovery"),
    FOCUS("Focus"),
    HABIT("Habit");

    companion object {
        fun fromRaw(raw: String?): RoutineCategory =
            entries.firstOrNull { it.name == raw } ?: HABIT
    }
}

enum class HunterRankTier(val displayTitle: String, val minXp: Long) {
    E("E-Rank Awakened", 0L),
    D("D-Rank Striker", 600L),
    C("C-Rank Vanguard", 1600L),
    B("B-Rank Commander", 3200L),
    A("A-Rank Elite", 6000L),
    S("S-Rank National", 11000L),
    MONARCH("Shadow Monarch", 20000L);

    companion object {
        fun fromXp(xp: Long): HunterRankTier {
            return entries.lastOrNull { xp >= it.minXp } ?: E
        }

        fun fromRaw(raw: String?): HunterRankTier =
            entries.firstOrNull { it.name == raw } ?: E
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Hunter",
    val fitnessGoal: String = FitnessGoal.MONARCH_BALANCE.name,
    val targetBodyZones: List<String> = listOf(BodyZone.CHEST.name, BodyZone.BACK.name, BodyZone.LEGS.name),
    val restingHeartRate: Long = 58L,
    val hrvMs: Long = 72L,
    val sleepHours: Double = 7.5,
    val fatiguePercent: Long = 25L,
    val bodyWeightKg: Double = 72.0,
    val heightCm: Double = 172.0,
    val age: Long = 24L,
    val bodyType: String = BodyType.MEDIUM.name,
    val onboardingCompleted: Boolean = false,
    val dailySteps: Long = 8000L,
    val sorenessLevel: Long = 3L,
    val activeGuildId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun computeBmi(): Double {
        val hMeters = (heightCm.coerceIn(100.0, 250.0)) / 100.0
        return (bodyWeightKg.coerceIn(25.0, 350.0) / (hMeters * hMeters)).coerceIn(10.0, 70.0)
    }

    fun bmiLabel(): String {
        val bmi = computeBmi()
        return when {
            bmi < 18.5 -> "Underweight"
            bmi < 25.0 -> "Balanced"
            bmi < 30.0 -> "Elevated Mass"
            else -> "High Mass"
        }
    }

    fun computeReadinessScore(): Int {
        val sleepScore = ((sleepHours / 8.0).coerceIn(0.0, 1.15) * 35.0)
        val hrvScore = (((hrvMs - 20).coerceIn(0L, 100L) / 100.0) * 30.0)
        val fatiguePenalty = (fatiguePercent.coerceIn(0L, 100L) * 0.25)
        val rhrBonus = ((85L - restingHeartRate.coerceIn(40L, 85L)) / 45.0) * 15.0
        val sorenessPenalty = (sorenessLevel.coerceIn(1L, 10L) - 1) * 1.5
        return (20.0 + sleepScore + hrvScore + rhrBonus - fatiguePenalty - sorenessPenalty)
            .toInt()
            .coerceIn(15, 100)
    }
}

@Keep
@IgnoreExtraProperties
data class WorkoutLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val bodyZone: String = BodyZone.FULL_BODY.name,
    val rankDifficulty: String = RankDifficulty.C.name,
    val durationMinutes: Long = 30L,
    val totalVolumeKg: Double = 0.0,
    val setsCompleted: Long = 12L,
    val repsCompleted: Long = 100L,
    val xpEarned: Long = 150L,
    val rpe: Long = 7L,
    val dateKey: String = "",
    val exercisesSummary: String? = null,
    val aiAdjusted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyRoutine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val scheduledTime: String = "07:00",
    val category: String = RoutineCategory.HABIT.name,
    val targetBodyZone: String? = null,
    val xpReward: Long = 50L,
    val active: Boolean = true,
    val lastCompletedDate: String? = null,
    val streakCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val workoutsCount: Long = 0L,
    val routinesCompleted: Long = 0L,
    val routinesTotal: Long = 0L,
    val compliancePercent: Long = 0L,
    val xpEarned: Long = 0L,
    val intensityLevel: Long = 0L,
    val bodyZonesTrained: List<String> = emptyList(),
    val readinessScore: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HunterProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val hunterName: String = "Hunter",
    val rankTier: String = HunterRankTier.E.name,
    val level: Long = 1L,
    val totalXp: Long = 0L,
    val complianceRate: Long = 0L,
    val streakDays: Long = 0L,
    val weeklyWorkouts: Long = 0L,
    val strStat: Long = 10L,
    val agiStat: Long = 10L,
    val vitStat: Long = 10L,
    val endStat: Long = 10L,
    val disStat: Long = 10L,
    val guildId: String? = null,
    val boostsReceived: Long = 0L,
    val lastActiveDate: String? = null,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Guild(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val leaderId: String = "",
    val memberUids: List<String> = emptyList(),
    val focusGoal: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccountabilityEvent(
    @DocumentId val id: String = "",
    val guildId: String = "",
    val userId: String = "",
    val hunterName: String = "",
    val rankTier: String = HunterRankTier.E.name,
    val eventType: String = "CHECKIN",
    val summary: String = "",
    val xpEarned: Long = 0L,
    val compliancePercent: Long = 0L,
    val visibility: String = "PUBLIC",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AiCoachCalibration(
    val readinessVerdict: String,
    val motivationalMessage: String,
    val adjustedWorkoutTitle: String,
    val targetBodyZone: BodyZone,
    val recommendedRank: RankDifficulty,
    val recommendedSets: Int,
    val recommendedReps: Int,
    val recommendedDurationMin: Int,
    val exercisesPlan: List<String>,
    val routineAdjustmentTip: String,
    val suggestedRoutineTitle: String,
    val suggestedRoutineTime: String,
    val suggestedRoutineCategory: RoutineCategory
)

data class WorkoutCompletionResult(
    val xpEarned: Long,
    val newStreakDays: Long,
    val completedDayOneStreak: Boolean,
    val streakCompletedToday: Boolean = false
)
