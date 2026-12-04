package com.example.data

import kotlin.math.roundToInt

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

        val targetZone = preferredZone ?: when (bodyType) {
            BodyType.TOO_MUCH_FATTY -> BodyZone.CARDIO
            BodyType.FATTY -> BodyZone.FULL_BODY
            BodyType.MEDIUM -> BodyZone.CHEST
            BodyType.SKINNY -> BodyZone.BACK
            BodyType.TOO_SKINNY -> BodyZone.LEGS
        }

        val gobletKg = (weightKg * 0.25).roundToInt().coerceIn(8, 36)
        val carryKg = (weightKg * 0.30).roundToInt().coerceIn(10, 44)
        val bmiFormatted = String.format(java.util.Locale.US, "%.1f", bmi)

        val (title, rank, durationMin, sets, reps, estVol, exercises, intensityNote, rpe) = when (bodyType) {
            BodyType.TOO_MUCH_FATTY -> {
                val cardioMove = if (age >= 45L || bmi >= 32.0) {
                    "Incline Treadmill Walk (6–8% grade) — 18 min"
                } else {
                    "Stationary Bike / Elliptical Intervals — 16 min (45s brisk / 45s easy)"
                }
                val squatMove = if (tallFrame) {
                    "Box Goblet Squat (${gobletKg}kg, controlled depth) — 3x12"
                } else {
                    "Chair-Touch Goblet Squat (${gobletKg}kg) — 3x12"
                }
                PersonalizedSpec(
                    title = "Joint-Safe Metabolic Burn (${targetZone.label})",
                    rank = RankDifficulty.D,
                    durationMin = if (seniorPacing) 30 else 36,
                    sets = 12,
                    reps = 156,
                    estVol = (weightKg * 24.0).coerceIn(1200.0, 4800.0),
                    exercises = listOf(
                        cardioMove,
                        "Incline Push-Ups (Hands Elevated) — 3x12",
                        squatMove,
                        "Seated Cable Row — 3x12",
                        "Standing Pallof Core Hold — 3x30s/side"
                    ),
                    intensityNote = "Zero-impact joint protection • 60s rest • Focus on steady fat oxidation",
                    rpe = if (seniorPacing) 6L else 7L
                )
            }

            BodyType.FATTY -> {
                val squatCue = if (tallFrame) "Trap-Bar / Box Squat — 3x10" else "Goblet Squat (${gobletKg}kg) — 3x12"
                val finisher = if (lowImpactNeeded) {
                    "Rowing Ergometer Intervals — 12 min"
                } else {
                    "Kettlebell Swings + Brisk Incline Walk — 12 min"
                }
                PersonalizedSpec(
                    title = "Shadow Recomp Circuit (${targetZone.label})",
                    rank = RankDifficulty.C,
                    durationMin = 40,
                    sets = 14,
                    reps = 168,
                    estVol = (weightKg * 32.0).coerceIn(1600.0, 5600.0),
                    exercises = listOf(
                        "Dumbbell Floor / Bench Press — 4x10",
                        "Lat Pulldown or Assisted Pull-Ups — 4x10",
                        squatCue,
                        "Farmer's Carry (${carryKg}kg total) — 3x35m",
                        finisher
                    ),
                    intensityNote = "Superset metabolic density • 45–60s rest • Preserve muscle while cutting fat",
                    rpe = if (seniorPacing) 7L else 8L
                )
            }

            BodyType.MEDIUM -> {
                val lowerCue = if (tallFrame) {
                    "Romanian Deadlift + Elevated Split Squat — 4x8"
                } else {
                    "Barbell Back Squat — 4x8"
                }
                val conditioning = if (age >= 45L) {
                    "Zone 2 Bike / Incline Walk — 10 min"
                } else {
                    "Sprint / Ergometer Finisher — 8 min"
                }
                PersonalizedSpec(
                    title = "Monarch Balanced Progression (${targetZone.label})",
                    rank = RankDifficulty.B,
                    durationMin = 45,
                    sets = 16,
                    reps = 144,
                    estVol = (weightKg * 48.0).coerceIn(2400.0, 7200.0),
                    exercises = listOf(
                        "Barbell or Dumbbell Bench Press — 4x8",
                        "Chest-Supported Row / Pull-Ups — 4x10",
                        lowerCue,
                        "Overhead Dumbbell Press + Lateral Raise — 3x12",
                        conditioning
                    ),
                    intensityNote = "Balanced strength + conditioning • 75s rest • Progressive overload",
                    rpe = if (youthPacing || seniorPacing) 7L else 8L
                )
            }

            BodyType.SKINNY -> {
                val hingeCue = if (tallFrame) {
                    "Romanian Deadlift (Long-Lever Control) — 4x8"
                } else {
                    "Conventional / Trap-Bar Deadlift — 3x6"
                }
                PersonalizedSpec(
                    title = "Lean Hypertrophy Forge (${targetZone.label})",
                    rank = RankDifficulty.B,
                    durationMin = 46,
                    sets = 15,
                    reps = 128,
                    estVol = (weightKg * 52.0).coerceIn(2200.0, 6800.0),
                    exercises = listOf(
                        "Incline Dumbbell Press — 4x8",
                        "Weighted / Assisted Pull-Ups — 4x8",
                        hingeCue,
                        "Bulgarian Split Squats — 3x10/leg",
                        "Dumbbell Lateral Raise + Curl Superset — 3x12"
                    ),
                    intensityNote = "Minimal cardio waste • 90s rest • Focus on muscle tension & surplus",
                    rpe = if (youthPacing || seniorPacing) 7L else 8L
                )
            }

            BodyType.TOO_SKINNY -> {
                val pressCue = if (youthPacing || seniorPacing) {
                    "Machine / Dumbbell Chest Press (Controlled) — 4x8"
                } else {
                    "Flat Barbell Bench Press — 4x6"
                }
                val squatCue = if (tallFrame) {
                    "High-Bar Box Squat (3s Eccentric) — 4x8"
                } else {
                    "Barbell Back Squat — 4x6"
                }
                PersonalizedSpec(
                    title = "Ectomorph Mass Awakening (${targetZone.label})",
                    rank = RankDifficulty.A,
                    durationMin = 48,
                    sets = 16,
                    reps = 112,
                    estVol = (weightKg * 56.0).coerceIn(2200.0, 7400.0),
                    exercises = listOf(
                        pressCue,
                        "Barbell or Dumbbell Bent-Over Row — 4x8",
                        squatCue,
                        "Seated Dumbbell Shoulder Press — 4x8",
                        "Weighted Plank / Cable Crunch — 3x12 (Zero excess cardio)"
                    ),
                    intensityNote = "Heavy compound mass focus • 120s rest • Conserve calories for growth",
                    rpe = if (youthPacing || seniorPacing) 7L else 8L
                )
            }
        }

        val rationale = buildString {
            append("Calibrated for ${bodyType.label} (${heightCm.roundToInt()}cm, ${weightKg.roundToInt()}kg, BMI $bmiFormatted, Age $age). ")
            when {
                lowImpactNeeded -> append("Prioritizes low-impact joint safety while maximizing calorie burn.")
                bodyType == BodyType.SKINNY || bodyType == BodyType.TOO_SKINNY ->
                    append("Limits fatiguing cardio and prioritizes heavy compound lifts for mass.")
                tallFrame -> append("Adjusted leverage cues for taller limb mechanics.")
                else -> append("Balances lean strength progression with athletic recovery.")
            }
        }

        return PersonalizedWorkoutRecommendation(
            quest = WorkoutQuestTemplate(
                id = "personalized_${bodyType.name.lowercase()}_${targetZone.name.lowercase()}",
                title = title,
                bodyZone = targetZone,
                defaultRank = rank,
                defaultDurationMin = durationMin,
                defaultSets = sets,
                defaultReps = reps,
                estimatedVolumeKg = estVol,
                exercises = exercises
            ),
            headlineTag = "${bodyType.label.uppercase()} // BMI $bmiFormatted // AGE $age",
            biometricRationale = rationale,
            intensityNote = intensityNote,
            targetRpe = rpe
        )
    }

    private data class PersonalizedSpec(
        val title: String,
        val rank: RankDifficulty,
        val durationMin: Int,
        val sets: Int,
        val reps: Int,
        val estVol: Double,
        val exercises: List<String>,
        val intensityNote: String,
        val rpe: Long
    )
}
