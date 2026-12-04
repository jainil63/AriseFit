package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class SystemAiCoachRepository {
    private val calibrationSchema = Schema.obj(
        properties = mapOf(
            "readinessVerdict" to Schema.string(description = "Short uppercase RPG system readiness verdict, 2-3 words"),
            "motivationalMessage" to Schema.string(description = "Direct Jin-Woo System style motivational briefing referencing the user's actual biometrics and recent progress"),
            "adjustedWorkoutTitle" to Schema.string(description = "Title for the calibrated body workout quest"),
            "targetBodyZone" to Schema.enumeration(
                values = BodyZone.entries.map { it.name },
                description = "Primary muscle group or zone for today"
            ),
            "recommendedRank" to Schema.enumeration(
                values = RankDifficulty.entries.map { it.name },
                description = "Recommended quest rank difficulty based on biometrics"
            ),
            "recommendedSets" to Schema.integer(description = "Total sets recommended"),
            "recommendedReps" to Schema.integer(description = "Total reps recommended"),
            "recommendedDurationMin" to Schema.integer(description = "Recommended duration in minutes"),
            "exercisesPlan" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 specific exercises with sets and reps adjusted to readiness"
            ),
            "routineAdjustmentTip" to Schema.string(description = "Actionable daily schedule adjustment based on sleep, fatigue, and compliance"),
            "suggestedRoutineTitle" to Schema.string(description = "A concrete daily life routine habit title to add"),
            "suggestedRoutineTime" to Schema.string(description = "24-hour time such as 07:00 or 21:30"),
            "suggestedRoutineCategory" to Schema.enumeration(
                values = RoutineCategory.entries.map { it.name },
                description = "Category for the suggested daily routine"
            )
        )
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = calibrationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun coachChatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = coachChatConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = coachChatConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateBiometricCalibration(
        profile: UserProfile,
        hunter: HunterProfile?,
        recentWorkouts: List<WorkoutLog>,
        routines: List<DailyRoutine>,
        todayCompliance: Int
    ): Result<AiCoachCalibration> {
        return try {
            val readiness = profile.computeReadinessScore()
            val recentSummary = if (recentWorkouts.isEmpty()) {
                "No workouts logged yet."
            } else {
                recentWorkouts.take(5).joinToString("; ") {
                    "${it.title} (${it.bodyZone}, Rank ${it.rankDifficulty}, RPE ${it.rpe}, ${it.durationMinutes}m)"
                }
            }
            val routineSummary = if (routines.isEmpty()) {
                "No daily schedule items yet."
            } else {
                routines.take(8).joinToString("; ") {
                    "${it.scheduledTime} ${it.title} [${it.category}]"
                }
            }

            val bmiText = String.format(java.util.Locale.US, "%.1f", profile.computeBmi())
            val bodyTypeLabel = BodyType.fromRaw(profile.bodyType).label

            val prompt = """
                You are [THE SYSTEM ARCHITECT], an elite biometric fitness & habit coach inspired by Solo Leveling's Jin-Woo System.
                Analyze the player's real-time biometrics, body profile (body type, height, weight, age), body-zone targets, recent workout performance, and daily schedule compliance, then calibrate today's workout and daily routine.
                
                PLAYER BIOMETRICS & BODY PROFILE:
                - Hunter: ${profile.displayName} (Level ${hunter?.level ?: 1}, Rank ${hunter?.rankTier ?: "E"})
                - Body Type: $bodyTypeLabel
                - Height: ${profile.heightCm} cm | Weight: ${profile.bodyWeightKg} kg | BMI: $bmiText | Age: ${profile.age} years
                - Fitness Goal: ${profile.fitnessGoal}
                - Target Body Zones: ${profile.targetBodyZones.joinToString(", ")}
                - Computed Readiness Score: $readiness/100
                - Resting Heart Rate: ${profile.restingHeartRate} bpm
                - HRV: ${profile.hrvMs} ms
                - Sleep Last Night: ${profile.sleepHours} hours
                - Fatigue: ${profile.fatiguePercent}%
                - Muscle Soreness: ${profile.sorenessLevel}/10
                - Daily Steps: ${profile.dailySteps}
                - Today's Routine Compliance: $todayCompliance%
                
                RECENT WORKOUTS:
                $recentSummary
                
                DAILY SCHEDULE:
                $routineSummary
                
                Rules:
                - Tailor exercise selection, impact level, and rep ranges specifically to Body Type ($bodyTypeLabel), Height (${profile.heightCm} cm), Weight (${profile.bodyWeightKg} kg), and Age (${profile.age} yrs).
                - If Body Type is Too Much Fatty or BMI >= 29 or Age >= 45, prioritize joint-safe low-impact exercises and metabolic conditioning.
                - If Body Type is Skinny or Too Skinny, prioritize heavy compound strength/hypertrophy exercises with minimal calorie-burning cardio.
                - If readiness < 55 or fatigue > 65 or sleep < 6.0, shift toward active recovery / core / lower-RPE deload (Rank D or C) and suggest a recovery habit.
                - If readiness >= 75 and fatigue <= 35, prescribe an intense progression quest (Rank A or S) targeting one of their preferred body zones not trained most recently.
                - Keep motivationalMessage crisp, immersive ("[SYSTEM NOTICE] ..."), encouraging, and grounded in their real numbers.
            """.trimIndent()

            val jsonString = runWithFallback(
                primary = primaryStructuredModel,
                fallback = fallbackStructuredModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI System returned an empty calibration."))
            }

            val json = JSONObject(jsonString)
            val exercisesJson = json.getJSONArray("exercisesPlan")
            val exercises = (0 until exercisesJson.length()).map { exercisesJson.getString(it) }

            Result.success(
                AiCoachCalibration(
                    readinessVerdict = json.getString("readinessVerdict"),
                    motivationalMessage = json.getString("motivationalMessage"),
                    adjustedWorkoutTitle = json.getString("adjustedWorkoutTitle"),
                    targetBodyZone = BodyZone.fromRaw(json.getString("targetBodyZone")),
                    recommendedRank = RankDifficulty.fromRaw(json.getString("recommendedRank")),
                    recommendedSets = json.optInt("recommendedSets", 12).coerceIn(4, 40),
                    recommendedReps = json.optInt("recommendedReps", 100).coerceIn(20, 500),
                    recommendedDurationMin = json.optInt("recommendedDurationMin", 35).coerceIn(10, 120),
                    exercisesPlan = exercises,
                    routineAdjustmentTip = json.getString("routineAdjustmentTip"),
                    suggestedRoutineTitle = json.getString("suggestedRoutineTitle"),
                    suggestedRoutineTime = json.optString("suggestedRoutineTime", "07:30"),
                    suggestedRoutineCategory = RoutineCategory.fromRaw(json.getString("suggestedRoutineCategory"))
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI calibration timed out", e)
            Result.failure(Exception("System Architect calibration timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI calibration failed", e)
            Result.failure(e)
        }
    }

    fun streamSystemCoachResponse(
        userQuestion: String,
        profile: UserProfile,
        hunter: HunterProfile?,
        recentWorkouts: List<WorkoutLog>,
        todayCompliance: Int
    ): Flow<String> = flow {
        val readiness = profile.computeReadinessScore()
        val recent = recentWorkouts.take(3).joinToString("; ") {
            "${it.title} (${it.bodyZone}, Rank ${it.rankDifficulty}, RPE ${it.rpe})"
        }.ifBlank { "None yet" }
        val bodyTypeLabel = BodyType.fromRaw(profile.bodyType).label
        val bmiText = String.format(java.util.Locale.US, "%.1f", profile.computeBmi())

        val prompt = """
            You are [THE SYSTEM ARCHITECT], a tactical Jin-Woo System fitness & daily-routine coach.
            Player context:
            - Name: ${profile.displayName}, Rank ${hunter?.rankTier ?: "E"} Lv.${hunter?.level ?: 1}
            - Body Profile: $bodyTypeLabel, Height ${profile.heightCm} cm, Weight ${profile.bodyWeightKg} kg (BMI $bmiText), Age ${profile.age} yrs
            - Biometrics: Readiness $readiness/100, RHR ${profile.restingHeartRate} bpm, HRV ${profile.hrvMs} ms, Sleep ${profile.sleepHours}h, Fatigue ${profile.fatiguePercent}%, Soreness ${profile.sorenessLevel}/10
            - Goal: ${profile.fitnessGoal}, Target Zones: ${profile.targetBodyZones.joinToString(", ")}
            - Recent workouts: $recent
            - Daily routine compliance today: $todayCompliance%
            
            User message: "$userQuestion"
            
            Respond concisely in 3-5 punchy sentences with concrete, actionable workout or routine adjustments tailored to their body type, height, weight, and age, with motivational System energy. No markdown code fences.
        """.trimIndent()

        val accumulated = StringBuilder()
        var shouldFailover = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryCoachModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text.orEmpty()
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (accumulated.isBlank()) {
                Log.w(TAG, "Primary coach stream timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to flash-lite", e)
                shouldFailover = true
            } else {
                throw e
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (accumulated.isBlank() && isTransientAiFailure(e)) {
                Log.w(TAG, "Primary coach stream hit transient error; failing over to flash-lite", e)
                shouldFailover = true
            } else {
                throw e
            }
        }

        if (shouldFailover) {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackCoachModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text.orEmpty()
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException("System Architect returned an empty response.")
        }
    }

    private companion object {
        const val TAG = "SystemAiCoachRepo"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
