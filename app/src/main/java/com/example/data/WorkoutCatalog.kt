package com.example.data

import java.util.Calendar
import kotlin.math.roundToInt

enum class WeekDaySlot(
    val dayIndex: Int,
    val shortLabel: String,
    val fullName: String,
    val calendarDayOfWeek: Int
) {
    MON(0, "MON", "Monday", Calendar.MONDAY),
    TUE(1, "TUE", "Tuesday", Calendar.TUESDAY),
    WED(2, "WED", "Wednesday", Calendar.WEDNESDAY),
    THU(3, "THU", "Thursday", Calendar.THURSDAY),
    FRI(4, "FRI", "Friday", Calendar.FRIDAY),
    SAT(5, "SAT", "Saturday", Calendar.SATURDAY),
    SUN(6, "SUN", "Sunday", Calendar.SUNDAY);

    companion object {
        fun today(): WeekDaySlot {
            val calDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            return entries.firstOrNull { it.calendarDayOfWeek == calDow } ?: MON
        }
    }
}

data class WorkoutQuestTemplate(
    val id: String,
    val title: String,
    val bodyZone: BodyZone,
    val defaultRank: RankDifficulty,
    val defaultDurationMin: Int,
    val defaultSets: Int,
    val defaultReps: Int,
    val estimatedVolumeKg: Double,
    val exercises: List<String>
)

data class PersonalizedWorkoutRecommendation(
    val quest: WorkoutQuestTemplate,
    val headlineTag: String,
    val biometricRationale: String,
    val intensityNote: String,
    val targetRpe: Long
)

data class WeeklyDayPlan(
    val day: WeekDaySlot,
    val focusTitle: String,
    val coachingTip: String,
    val quest: WorkoutQuestTemplate
)

object WorkoutCatalog {
    val templates: List<WorkoutQuestTemplate> = listOf(
        WorkoutQuestTemplate(
            id = "chest_monarch",
            title = "Red Gate Chest Assault",
            bodyZone = BodyZone.CHEST,
            defaultRank = RankDifficulty.B,
            defaultDurationMin = 45,
            defaultSets = 16,
            defaultReps = 148,
            estimatedVolumeKg = 4600.0,
            exercises = listOf(
                "Barbell Bench Press — 4x8",
                "Incline Dumbbell Press — 4x10",
                "Weighted Dips — 4x10",
                "Cable Fly Finishers — 4x14"
            )
        ),
        WorkoutQuestTemplate(
            id = "back_igris",
            title = "Shadow Knight Back Pull",
            bodyZone = BodyZone.BACK,
            defaultRank = RankDifficulty.A,
            defaultDurationMin = 50,
            defaultSets = 16,
            defaultReps = 144,
            estimatedVolumeKg = 5100.0,
            exercises = listOf(
                "Weighted Pull-Ups — 4x8",
                "Barbell Pendlay Row — 4x8",
                "Lat Pulldown Wide — 4x10",
                "Face Pulls — 4x15"
            )
        ),
        WorkoutQuestTemplate(
            id = "shoulders_beru",
            title = "Jeju Apex Boulder Shoulders",
            bodyZone = BodyZone.SHOULDERS,
            defaultRank = RankDifficulty.C,
            defaultDurationMin = 38,
            defaultSets = 14,
            defaultReps = 160,
            estimatedVolumeKg = 2900.0,
            exercises = listOf(
                "Overhead Barbell Press — 4x8",
                "Dumbbell Lateral Raises — 4x15",
                "Rear Delt Cable Reverse Fly — 3x15",
                "Arnold Press — 3x10"
            )
        ),
        WorkoutQuestTemplate(
            id = "arms_dagger",
            title = "Kasaka Dagger Arm Blitz",
            bodyZone = BodyZone.ARMS,
            defaultRank = RankDifficulty.D,
            defaultDurationMin = 32,
            defaultSets = 14,
            defaultReps = 168,
            estimatedVolumeKg = 2400.0,
            exercises = listOf(
                "EZ-Bar Preacher Curls — 4x10",
                "Skullcrushers — 4x10",
                "Incline Hammer Curls — 3x12",
                "Rope Triceps Pushdown — 3x15"
            )
        ),
        WorkoutQuestTemplate(
            id = "core_vitality",
            title = "System Core Stabilization",
            bodyZone = BodyZone.CORE,
            defaultRank = RankDifficulty.C,
            defaultDurationMin = 25,
            defaultSets = 12,
            defaultReps = 180,
            estimatedVolumeKg = 800.0,
            exercises = listOf(
                "Hanging Leg Raises — 4x12",
                "Ab Wheel Rollouts — 3x12",
                "Cable Pallof Press — 3x15/side",
                "Hollow Body Hold — 2x60s"
            )
        ),
        WorkoutQuestTemplate(
            id = "legs_titan",
            title = "Double Dungeon Leg Crusher",
            bodyZone = BodyZone.LEGS,
            defaultRank = RankDifficulty.S,
            defaultDurationMin = 55,
            defaultSets = 18,
            defaultReps = 162,
            estimatedVolumeKg = 7800.0,
            exercises = listOf(
                "Back Squat — 5x6",
                "Romanian Deadlift — 4x8",
                "Bulgarian Split Squats — 3x10/leg",
                "Seated Calf Raises — 4x15"
            )
        ),
        WorkoutQuestTemplate(
            id = "cardio_shadow",
            title = "Shadow Step Conditioning",
            bodyZone = BodyZone.CARDIO,
            defaultRank = RankDifficulty.B,
            defaultDurationMin = 35,
            defaultSets = 10,
            defaultReps = 120,
            estimatedVolumeKg = 600.0,
            exercises = listOf(
                "Zone 2 Run / Assault Bike — 20 min",
                "30s All-Out Sprints x 6",
                "Box Jumps / Burpee Combos — 4x12"
            )
        ),
        WorkoutQuestTemplate(
            id = "full_body_jinwoo",
            title = "Jin-Woo Penalty Survival Quest",
            bodyZone = BodyZone.FULL_BODY,
            defaultRank = RankDifficulty.A,
            defaultDurationMin = 42,
            defaultSets = 15,
            defaultReps = 300,
            estimatedVolumeKg = 3400.0,
            exercises = listOf(
                "100 Push-Ups (Cluster Sets)",
                "100 Sit-Ups",
                "100 Air / Goblet Squats",
                "5km Tempo Run Finish"
            )
        )
    )

    fun weeklyPlanForProfile(profile: UserProfile): List<WeeklyDayPlan> {
        val bodyType = BodyType.fromRaw(profile.bodyType)
        val bmi = profile.computeBmi()
        val heightCm = profile.heightCm.coerceIn(100.0, 250.0)
        val weightKg = profile.bodyWeightKg.coerceIn(25.0, 350.0)
        val age = profile.age.coerceIn(13L, 100L)

        val lowImpact = bodyType == BodyType.TOO_MUCH_FATTY || bmi >= 29.0 || age >= 45L
        val tallFrame = heightCm >= 182.0
        val seniorPacing = age >= 50L
        val massFocused = bodyType == BodyType.SKINNY || bodyType == BodyType.TOO_SKINNY

        val gobletKg = (weightKg * 0.25).roundToInt().coerceIn(8, 36)
        val pressKg = (weightKg * 0.22).roundToInt().coerceIn(6, 34)

        val mondayExercises = when {
            bodyType == BodyType.TOO_MUCH_FATTY || seniorPacing -> listOf(
                "Incline Wall / Bench Push-Ups — 3x10",
                "Standing Dumbbell Chest Press (${pressKg}kg) — 3x12",
                "Overhead Triceps Pushouts — 3x12"
            )
            massFocused -> listOf(
                "Incline Barbell / Dumbbell Press — 4x8",
                "Close-Grip Push-Ups — 4x10",
                "Chest Dip / Floor Press Lockout — 3x10"
            )
            else -> listOf(
                "Barbell / Dumbbell Bench Press — 4x10",
                "Tempo Push-Ups — 3x14",
                "Overhead Tricep Press — 3x12"
            )
        }

        val tuesdayExercises = when {
            lowImpact -> listOf(
                if (tallFrame) "High Box Goblet Squat (${gobletKg}kg) — 3x10" else "Chair-Touch Squat — 3x12",
                "Supported Reverse Lunges — 3x8/leg",
                "Standing Calf Raise Squat Pulse — 3x15"
            )
            massFocused -> listOf(
                if (tallFrame) "Box Back Squat (3s Eccentric) — 4x8" else "Barbell Back Squat — 4x6",
                "Bulgarian Split Squats — 3x10/leg",
                "Romanian Deadlift Hinge — 4x8"
            )
            else -> listOf(
                "Deep Goblet / Back Squat — 4x10",
                "Walking Lunges — 3x12/leg",
                "Sumo Squat Pulse — 3x14"
            )
        }

        val wednesdayExercises = when {
            massFocused -> listOf(
                "Overhead Core March — 3x16",
                "Plank Shoulder Press Taps — 3x14",
                "Slow Squat Core Brace — 3x12"
            )
            lowImpact -> listOf(
                "Low-Impact Step Jumping Jacks — 3x20",
                "Standing Knee-to-Elbow Cardio — 3x16",
                "Brisk Overhead Arm Sweeps — 3x20"
            )
            else -> listOf(
                "High-Tempo Jumping Jacks — 4x25",
                "Mountain Climber / Jack Combo — 3x20",
                "Explosive Squat Jumps — 3x12"
            )
        }

        val thursdayExercises = when {
            lowImpact -> listOf(
                "Bent-Over Band / Dumbbell Row — 3x12",
                "Standing Y-T-W Shoulder Pulls — 3x12",
                "Hammer Arm Curls — 3x12"
            )
            massFocused -> listOf(
                "Weighted Pull-Ups / Chin-Ups — 4x6",
                "Heavy Chest-Supported Row — 4x8",
                "Overhead Rear Delt Pulls — 3x12"
            )
            else -> listOf(
                "Strict Pull-Ups / Lat Pull — 4x8",
                "Single-Arm Row — 4x10",
                "Face Pull & Overhead Hold — 3x14"
            )
        }

        val fridayExercises = when {
            lowImpact -> listOf(
                "Seated Overhead Press — 3x12",
                "Lateral Shoulder Raises — 3x14",
                "Incline Push-Up Lockouts — 3x10"
            )
            massFocused -> listOf(
                "Standing Overhead Barbell Press — 4x6",
                "Arnold Dumbbell Press — 4x8",
                "Diamond Push-Ups — 3x10"
            )
            else -> listOf(
                "Military Overhead Press — 4x10",
                "Lateral Raise + Overhead Hold — 3x15",
                "Decline Push-Up Finisher — 3x12"
            )
        }

        val saturdayExercises = when {
            lowImpact -> listOf(
                "Bodyweight Squat to Overhead Reach — 3x12",
                "Elevated Incline Push-Ups — 3x12",
                "Steady Step Jacks — 3x22"
            )
            massFocused -> listOf(
                "Dumbbell Squat-to-Press Thrusters — 4x8",
                "Deficit Power Push-Ups — 4x10",
                "Loaded Overhead Squat Hold — 3x10"
            )
            else -> listOf(
                "Full-Body Squat Thrusters — 4x12",
                "Plyo / Tempo Push-Ups — 4x12",
                "Star Jumping Jacks — 4x24"
            )
        }

        val sundayExercises = listOf(
            "Deep Mobility Squat Hold & Rise — 3x8",
            "Overhead Posture Extension Press — 3x12",
            "Controlled Recovery Jacks & Breath — 3x15"
        )

        val plans = listOf(
            WeeklyDayPlan(
                day = WeekDaySlot.MON,
                focusTitle = "Upper Push Forge",
                coachingTip = "Start week strong with chest & triceps strength.",
                quest = WorkoutQuestTemplate(
                    id = "weekly_mon_${bodyType.name.lowercase()}",
                    title = "Monday: Chest & Push Gate",
                    bodyZone = BodyZone.CHEST,
                    defaultRank = if (lowImpact) RankDifficulty.D else RankDifficulty.B,
                    defaultDurationMin = if (seniorPacing) 28 else 36,
                    defaultSets = 9,
                    defaultReps = 30,
                    estimatedVolumeKg = (weightKg * 26.0).coerceIn(1100.0, 5200.0),
                    exercises = mondayExercises
                )
            ),
            WeeklyDayPlan(
                day = WeekDaySlot.TUE,
                focusTitle = "Lower Body Titan",
                coachingTip = "Build lower-body foundation & metabolic power.",
                quest = WorkoutQuestTemplate(
                    id = "weekly_tue_${bodyType.name.lowercase()}",
                    title = "Tuesday: Squat & Leg Crusher",
                    bodyZone = BodyZone.LEGS,
                    defaultRank = if (lowImpact) RankDifficulty.C else RankDifficulty.A,
                    defaultDurationMin = if (seniorPacing) 30 else 40,
                    defaultSets = 10,
                    defaultReps = 30,
                    estimatedVolumeKg = (weightKg * 34.0).coerceIn(1400.0, 6800.0),
                    exercises = tuesdayExercises
                )
            ),
            WeeklyDayPlan(
                day = WeekDaySlot.WED,
                focusTitle = if (massFocused) "Core Stability Armor" else "Metabolic Cardio Burn",
                coachingTip = if (massFocused) "Preserve surplus calories while hardening core." else "Mid-week conditioning to spike fat oxidation.",
                quest = WorkoutQuestTemplate(
                    id = "weekly_wed_${bodyType.name.lowercase()}",
                    title = if (massFocused) "Wednesday: Core Armor Protocol" else "Wednesday: Shadow Conditioning",
                    bodyZone = if (massFocused) BodyZone.CORE else BodyZone.CARDIO,
                    defaultRank = RankDifficulty.C,
                    defaultDurationMin = 26,
                    defaultSets = 9,
                    defaultReps = 42,
                    estimatedVolumeKg = (weightKg * 14.0).coerceIn(600.0, 2600.0),
                    exercises = wednesdayExercises
                )
            ),
            WeeklyDayPlan(
                day = WeekDaySlot.THU,
                focusTitle = "Back & Pull Mastery",
                coachingTip = "Balance posture and upper-back pulling power.",
                quest = WorkoutQuestTemplate(
                    id = "weekly_thu_${bodyType.name.lowercase()}",
                    title = "Thursday: Shadow Knight Pull",
                    bodyZone = BodyZone.BACK,
                    defaultRank = if (lowImpact) RankDifficulty.C else RankDifficulty.B,
                    defaultDurationMin = 36,
                    defaultSets = 10,
                    defaultReps = 30,
                    estimatedVolumeKg = (weightKg * 28.0).coerceIn(1200.0, 5400.0),
                    exercises = thursdayExercises
                )
            ),
            WeeklyDayPlan(
                day = WeekDaySlot.FRI,
                focusTitle = "Shoulders & Arms Peak",
                coachingTip = "High-precision overhead mechanics & arm endurance.",
                quest = WorkoutQuestTemplate(
                    id = "weekly_fri_${bodyType.name.lowercase()}",
                    title = "Friday: Apex Shoulder & Arm Sculpt",
                    bodyZone = BodyZone.SHOULDERS,
                    defaultRank = RankDifficulty.C,
                    defaultDurationMin = 32,
                    defaultSets = 9,
                    defaultReps = 32,
                    estimatedVolumeKg = (weightKg * 22.0).coerceIn(950.0, 4400.0),
                    exercises = fridayExercises
                )
            ),
            WeeklyDayPlan(
                day = WeekDaySlot.SAT,
                focusTitle = "Full-Body Raid Boss",
                coachingTip = "Weekly peak test combining legs, push, and cardio.",
                quest = WorkoutQuestTemplate(
                    id = "weekly_sat_${bodyType.name.lowercase()}",
                    title = "Saturday: Monarch Full-Body Raid",
                    bodyZone = BodyZone.FULL_BODY,
                    defaultRank = if (lowImpact) RankDifficulty.B else RankDifficulty.S,
                    defaultDurationMin = 42,
                    defaultSets = 11,
                    defaultReps = 36,
                    estimatedVolumeKg = (weightKg * 32.0).coerceIn(1400.0, 6200.0),
                    exercises = saturdayExercises
                )
            ),
            WeeklyDayPlan(
                day = WeekDaySlot.SUN,
                focusTitle = "Active Recovery & Reset",
                coachingTip = "Restore mobility, posture, and streak momentum cleanly.",
                quest = WorkoutQuestTemplate(
                    id = "weekly_sun_${bodyType.name.lowercase()}",
                    title = "Sunday: System Recovery & Mobility",
                    bodyZone = BodyZone.CORE,
                    defaultRank = RankDifficulty.D,
                    defaultDurationMin = 22,
                    defaultSets = 9,
                    defaultReps = 27,
                    estimatedVolumeKg = (weightKg * 10.0).coerceIn(500.0, 2000.0),
                    exercises = sundayExercises
                )
            )
        )
        return plans
    }

    fun todayPlanForProfile(
        profile: UserProfile,
        day: WeekDaySlot = WeekDaySlot.today()
    ): WeeklyDayPlan {
        val week = weeklyPlanForProfile(profile)
        return week.firstOrNull { it.day == day } ?: week.first()
    }

    fun recommendForProfile(
        profile: UserProfile,
        preferredZone: BodyZone? = null
    ): PersonalizedWorkoutRecommendation {
        val bodyType = BodyType.fromRaw(profile.bodyType)
        val bmi = profile.computeBmi()
        val heightCm = profile.heightCm.coerceIn(100.0, 250.0)
        val weightKg = profile.bodyWeightKg.coerceIn(25.0, 350.0)
        val age = profile.age.coerceIn(13L, 100L)

        val lowImpactNeeded = bodyType == BodyType.TOO_MUCH_FATTY || bmi >= 29.0 || age >= 45L
        val tallFrame = heightCm >= 182.0
        val seniorPacing = age >= 50L
        val youthPacing = age < 19L

        val todayPlan = todayPlanForProfile(profile)
        val week = weeklyPlanForProfile(profile)
        val matchedPlan = if (preferredZone != null) {
            week.firstOrNull { it.quest.bodyZone == preferredZone } ?: todayPlan
        } else {
            todayPlan
        }

        val bmiFormatted = String.format(java.util.Locale.US, "%.1f", bmi)
        val rationale = buildString {
            append("${matchedPlan.day.fullName} Split • Calibrated for ${bodyType.label} (${heightCm.roundToInt()}cm, ${weightKg.roundToInt()}kg, BMI $bmiFormatted, Age $age). ")
            when {
                lowImpactNeeded -> append("Prioritizes low-impact joint protection while maximizing calorie burn.")
                bodyType == BodyType.SKINNY || bodyType == BodyType.TOO_SKINNY ->
                    append("Limits fatiguing cardio and prioritizes heavy compound lifts for mass.")
                tallFrame -> append("Adjusted leverage cues for taller limb mechanics.")
                else -> append("Rotates muscle groups daily across your 7-day plan.")
            }
        }

        val intensityNote = when {
            seniorPacing || lowImpactNeeded -> "Joint-safe tempo • 60s rest • Complete all ${matchedPlan.quest.exercises.size} exercises for day streak"
            youthPacing -> "Technique-first • 75s rest • Complete all ${matchedPlan.quest.exercises.size} exercises for day streak"
            else -> "Progressive intensity • 75s rest • Complete all ${matchedPlan.quest.exercises.size} exercises for day streak"
        }

        return PersonalizedWorkoutRecommendation(
            quest = matchedPlan.quest,
            headlineTag = "${matchedPlan.day.shortLabel} SPLIT // ${bodyType.label.uppercase()} // BMI $bmiFormatted",
            biometricRationale = rationale,
            intensityNote = intensityNote,
            targetRpe = if (seniorPacing) 6L else 8L
        )
    }
}
