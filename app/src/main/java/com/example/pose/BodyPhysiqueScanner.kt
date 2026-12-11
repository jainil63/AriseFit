package com.example.pose

import android.content.Context
import android.os.SystemClock
import com.example.data.BodyType
import com.example.data.BodyZone
import com.example.data.RankDifficulty
import com.example.data.UserProfile
import com.example.data.WorkoutQuestTemplate
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

data class BodyScanResult(
    val scannedAtEpochMs: Long,
    val bodyRank: RankDifficulty,
    val rankTitle: String,
    val physiqueScore: Int,
    val physiqueArchetype: String,
    val detectedBodyType: BodyType,
    val shoulderToHipRatio: Float,
    val postureSymmetryPct: Int,
    val spineAlignmentPct: Int,
    val bmiValue: Float,
    val strongestZone: BodyZone,
    val priorityWeakZone: BodyZone,
    val summaryVerdict: String,
    val recommendedExercises: List<String>,
    val suggestedQuest: WorkoutQuestTemplate
)

data class BodyScanLiveState(
    val progressFraction: Float = 0f,
    val framesCollected: Int = 0,
    val targetFrames: Int = TARGET_SCAN_FRAMES,
    val bodyAligned: Boolean = false,
    val fullBodyVisible: Boolean = false,
    val statusPrompt: String = "Step back so shoulders and hips sit inside the System frame",
    val liveShoulderHipRatio: Float? = null,
    val liveSymmetryPct: Int? = null,
    val landmarks: Map<Int, NormalizedLandmarkPoint> = emptyMap()
) {
    companion object {
        const val TARGET_SCAN_FRAMES = 18
    }
}

private data class FrameMeasurement(
    val shoulderToHipRatio: Float,
    val postureSymmetryPct: Float,
    val spineAlignmentPct: Float,
    val hasLowerBody: Boolean
)

class BodyPhysiqueAnalyzer(
    private val profile: UserProfile,
    private val workoutsCompleted: Int
) {
    private val measurements = mutableListOf<FrameMeasurement>()
    private var lastSampledAtMs: Long = 0L

    fun reset() {
        measurements.clear()
        lastSampledAtMs = 0L
    }

    fun processFrame(
        pose: Pose,
        viewWidth: Int,
        viewHeight: Int
    ): Pair<BodyScanLiveState, BodyScanResult?> {
        val w = viewWidth.coerceAtLeast(1).toFloat()
        val h = viewHeight.coerceAtLeast(1).toFloat()

        val landmarkMap = mutableMapOf<Int, NormalizedLandmarkPoint>()
        for (lm in pose.allPoseLandmarks) {
            landmarkMap[lm.landmarkType] = NormalizedLandmarkPoint(
                type = lm.landmarkType,
                nx = (lm.position.x / w).coerceIn(-0.15f, 1.15f),
                ny = (lm.position.y / h).coerceIn(-0.15f, 1.15f),
                likelihood = lm.inFrameLikelihood
            )
        }

        val ls = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
        val rs = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
        val lh = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
        val rh = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
        val nose = pose.getPoseLandmark(PoseLandmark.NOSE)

        val coreLandmarks = listOfNotNull(ls, rs, lh, rh)
        val coreVisible = coreLandmarks.size == 4 && coreLandmarks.all { it.inFrameLikelihood >= 0.45f }

        if (!coreVisible) {
            val statusMsg = if (landmarkMap.isEmpty()) {
                "No hunter silhouette detected — step into good lighting"
            } else {
                "Keep both shoulders and hips visible inside the brackets"
            }
            val progress = (measurements.size.toFloat() / BodyScanLiveState.TARGET_SCAN_FRAMES.toFloat()).coerceIn(0f, 1f)
            return BodyScanLiveState(
                progressFraction = progress,
                framesCollected = measurements.size,
                bodyAligned = false,
                fullBodyVisible = false,
                statusPrompt = statusMsg,
                landmarks = landmarkMap
            ) to null
        }

        val leftS = ls!!
        val rightS = rs!!
        val leftH = lh!!
        val rightH = rh!!

        val shoulderWidth = hypot(
            (rightS.position.x - leftS.position.x).toDouble(),
            (rightS.position.y - leftS.position.y).toDouble()
        ).toFloat().coerceAtLeast(12f)

        val hipWidth = hypot(
            (rightH.position.x - leftH.position.x).toDouble(),
            (rightH.position.y - leftH.position.y).toDouble()
        ).toFloat().coerceAtLeast(10f)

        val torsoHeight = hypot(
            (((leftS.position.x + rightS.position.x) * 0.5f) - ((leftH.position.x + rightH.position.x) * 0.5f)).toDouble(),
            (((leftS.position.y + rightS.position.y) * 0.5f) - ((leftH.position.y + rightH.position.y) * 0.5f)).toDouble()
        ).toFloat().coerceAtLeast(20f)

        val ratio = (shoulderWidth / hipWidth).coerceIn(0.85f, 1.85f)

        val shoulderTiltRatio = abs(leftS.position.y - rightS.position.y) / shoulderWidth
        val hipTiltRatio = abs(leftH.position.y - rightH.position.y) / hipWidth
        val symmetryPct = (100f - ((shoulderTiltRatio + hipTiltRatio) * 145f)).coerceIn(48f, 99f)

        val midShoulderX = (leftS.position.x + rightS.position.x) * 0.5f
        val midHipX = (leftH.position.x + rightH.position.x) * 0.5f
        val spineLean = if (nose != null && nose.inFrameLikelihood >= 0.45f) {
            (abs(nose.position.x - midHipX) + abs(midShoulderX - midHipX)) / torsoHeight
        } else {
            abs(midShoulderX - midHipX) / torsoHeight
        }
        val spinePct = (100f - (spineLean * 120f)).coerceIn(50f, 99f)

        val lk = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
        val rk = pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE)
        val hasLowerBody = lk != null && rk != null &&
            lk.inFrameLikelihood >= 0.40f && rk.inFrameLikelihood >= 0.40f

        val torsoLargeEnough = torsoHeight >= (h * 0.14f)
        val now = SystemClock.elapsedRealtime()
        if (torsoLargeEnough && (now - lastSampledAtMs) >= 120L && measurements.size < BodyScanLiveState.TARGET_SCAN_FRAMES) {
            lastSampledAtMs = now
            measurements.add(
                FrameMeasurement(
                    shoulderToHipRatio = ratio,
                    postureSymmetryPct = symmetryPct,
                    spineAlignmentPct = spinePct,
                    hasLowerBody = hasLowerBody
                )
            )
        }

        val collected = measurements.size
        val progress = (collected.toFloat() / BodyScanLiveState.TARGET_SCAN_FRAMES.toFloat()).coerceIn(0f, 1f)
        val prompt = when {
            !torsoLargeEnough -> "Move closer to the camera so your torso fills the reticle"
            collected >= BodyScanLiveState.TARGET_SCAN_FRAMES -> "SCAN COMPLETE — COMPUTING SYSTEM BODY RANK..."
            else -> "HOLD STEADY — ANALYZING PROPORTIONS & POSTURE (${(progress * 100).roundToInt()}%)"
        }

        val liveState = BodyScanLiveState(
            progressFraction = progress,
            framesCollected = collected,
            bodyAligned = torsoLargeEnough,
            fullBodyVisible = hasLowerBody,
            statusPrompt = prompt,
            liveShoulderHipRatio = ratio,
            liveSymmetryPct = symmetryPct.roundToInt(),
            landmarks = landmarkMap
        )

        val completedResult = if (collected >= BodyScanLiveState.TARGET_SCAN_FRAMES) {
            buildFinalResult()
        } else {
            null
        }

        return liveState to completedResult
    }

    private fun buildFinalResult(): BodyScanResult {
        val avgRatio = measurements.map { it.shoulderToHipRatio }.average().toFloat().coerceIn(0.85f, 1.85f)
        val avgSymmetry = measurements.map { it.postureSymmetryPct }.average().roundToInt().coerceIn(50, 99)
        val avgSpine = measurements.map { it.spineAlignmentPct }.average().roundToInt().coerceIn(50, 99)
        val lowerBodySeen = measurements.count { it.hasLowerBody } >= (measurements.size / 2)

        return evaluateBodyRank(
            profile = profile,
            workoutsCompleted = workoutsCompleted,
            shoulderToHipRatio = avgRatio,
            postureSymmetryPct = avgSymmetry,
            spineAlignmentPct = avgSpine,
            lowerBodyScanned = lowerBodySeen
        )
    }

    companion object {
        fun evaluateBodyRank(
            profile: UserProfile,
            workoutsCompleted: Int,
            shoulderToHipRatio: Float,
            postureSymmetryPct: Int,
            spineAlignmentPct: Int,
            lowerBodyScanned: Boolean = true
        ): BodyScanResult {
            val declaredBodyType = BodyType.fromRaw(profile.bodyType)
            val bmi = profile.computeBmi().toFloat()
            val heightCm = profile.heightCm.coerceIn(100.0, 250.0)
            val weightKg = profile.bodyWeightKg.coerceIn(25.0, 350.0)
            val age = profile.age.coerceIn(13L, 100L)
            val readiness = profile.computeReadinessScore()

            // Ratio scoring (ideal athletic V-taper around 1.32 - 1.55)
            val ratioScore = when {
                shoulderToHipRatio >= 1.42f -> 30.0
                shoulderToHipRatio >= 1.30f -> 26.0
                shoulderToHipRatio >= 1.20f -> 21.0
                shoulderToHipRatio >= 1.10f -> 15.0
                else -> 10.0
            }

            // Posture & spinal symmetry scoring (up to 32 points)
            val postureScore = ((postureSymmetryPct * 0.18) + (spineAlignmentPct * 0.14)).coerceIn(12.0, 32.0)

            // BMI & composition calibration (up to 24 points)
            val bmiScore = when {
                bmi in 20.5f..24.8f -> 24.0
                bmi in 18.8f..26.9f -> 19.0
                bmi in 17.2f..29.5f -> 14.0
                else -> 9.0
            }

            // Conditioning / Readiness / Training log factor (up to 14 points)
            val trainingFactor = ((workoutsCompleted.coerceAtMost(20) * 0.45) + (readiness * 0.05)).coerceIn(2.0, 14.0)

            val totalScore = (ratioScore + postureScore + bmiScore + trainingFactor)
                .roundToInt()
                .coerceIn(18, 99)

            val rank = when {
                totalScore >= 88 -> RankDifficulty.S
                totalScore >= 76 -> RankDifficulty.A
                totalScore >= 64 -> RankDifficulty.B
                totalScore >= 52 -> RankDifficulty.C
                totalScore >= 38 -> RankDifficulty.D
                else -> RankDifficulty.E
            }

            val rankTitle = when (rank) {
                RankDifficulty.S -> "S-Rank // Monarch Physique"
                RankDifficulty.A -> "A-Rank // Apex Frame"
                RankDifficulty.B -> "B-Rank // Vanguard Build"
                RankDifficulty.C -> "C-Rank // Balanced Striker"
                RankDifficulty.D -> "D-Rank // Awakening Vessel"
                RankDifficulty.E -> "E-Rank // Novice Foundation"
            }

            // Refine body archetype from live ratios + BMI + declared body type
            val archetype = when {
                shoulderToHipRatio >= 1.38f && bmi in 19.5f..26.0f -> "V-Taper Vanguard"
                bmi >= 29.0f || declaredBodyType == BodyType.TOO_MUCH_FATTY -> "Metabolic Titan (Recomp)"
                bmi >= 25.5f || declaredBodyType == BodyType.FATTY -> "Power Bruiser (Cut Focus)"
                bmi < 18.5f || declaredBodyType == BodyType.TOO_SKINNY -> "Ectomorph Striker (Mass Focus)"
                declaredBodyType == BodyType.SKINNY -> "Lean Hunter (Hypertrophy)"
                shoulderToHipRatio < 1.16f -> "Core & Upper-Width Builder"
                else -> "Balanced Combat Athlete"
            }

            val strongestZone = when {
                shoulderToHipRatio >= 1.34f -> BodyZone.SHOULDERS
                postureSymmetryPct >= 86 && spineAlignmentPct >= 86 -> BodyZone.CORE
                bmi in 21.0f..25.5f && workoutsCompleted >= 5 -> BodyZone.FULL_BODY
                lowerBodyScanned -> BodyZone.LEGS
                else -> BodyZone.CHEST
            }

            val priorityWeakZone = when {
                bmi >= 28.0f || declaredBodyType == BodyType.TOO_MUCH_FATTY || declaredBodyType == BodyType.FATTY ->
                    BodyZone.CARDIO
                postureSymmetryPct < 78 || spineAlignmentPct < 78 ->
                    BodyZone.BACK
                shoulderToHipRatio < 1.22f ->
                    BodyZone.SHOULDERS
                bmi < 19.2f || declaredBodyType == BodyType.SKINNY || declaredBodyType == BodyType.TOO_SKINNY ->
                    BodyZone.CHEST
                !lowerBodyScanned ->
                    BodyZone.LEGS
                else ->
                    BodyZone.CORE
            }

            val lowImpact = declaredBodyType == BodyType.TOO_MUCH_FATTY || bmi >= 29.0f || age >= 45L
            val massFocused = declaredBodyType == BodyType.SKINNY || declaredBodyType == BodyType.TOO_SKINNY || bmi < 19.0f

            val recommendedExercises = buildTailoredExercises(
                weakZone = priorityWeakZone,
                bodyType = declaredBodyType,
                shoulderToHipRatio = shoulderToHipRatio,
                symmetryPct = postureSymmetryPct,
                lowImpact = lowImpact,
                massFocused = massFocused,
                weightKg = weightKg
            )

            val ratioFormatted = String.format(Locale.US, "%.2f", shoulderToHipRatio)
            val bmiFormatted = String.format(Locale.US, "%.1f", bmi)
            val verdict = buildString {
                append("Scanned Frame: $archetype (Score $totalScore/100). ")
                append("Shoulder/Hip ratio $ratioFormatted, posture symmetry $postureSymmetryPct%, spine alignment $spineAlignmentPct%, ")
                append("${heightCm.roundToInt()}cm / ${weightKg.roundToInt()}kg (BMI $bmiFormatted). ")
                append("Priority Focus: ${priorityWeakZone.label} to unlock your next Rank tier.")
            }

            val suggestedQuest = WorkoutQuestTemplate(
                id = "scan_rx_${priorityWeakZone.name.lowercase()}_${rank.name.lowercase()}",
                title = "${rank.label} Scan Prescription: ${priorityWeakZone.label}",
                bodyZone = priorityWeakZone,
                defaultRank = rank,
                defaultDurationMin = if (lowImpact) 26 else 34,
                defaultSets = recommendedExercises.size * 3,
                defaultReps = if (massFocused) 32 else 40,
                estimatedVolumeKg = (weightKg * if (massFocused) 28.0 else 20.0).coerceIn(800.0, 5600.0),
                exercises = recommendedExercises
            )

            return BodyScanResult(
                scannedAtEpochMs = System.currentTimeMillis(),
                bodyRank = rank,
                rankTitle = rankTitle,
                physiqueScore = totalScore,
                physiqueArchetype = archetype,
                detectedBodyType = declaredBodyType,
                shoulderToHipRatio = shoulderToHipRatio,
                postureSymmetryPct = postureSymmetryPct,
                spineAlignmentPct = spineAlignmentPct,
                bmiValue = bmi,
                strongestZone = strongestZone,
                priorityWeakZone = priorityWeakZone,
                summaryVerdict = verdict,
                recommendedExercises = recommendedExercises,
                suggestedQuest = suggestedQuest
            )
        }

        private fun buildTailoredExercises(
            weakZone: BodyZone,
            bodyType: BodyType,
            shoulderToHipRatio: Float,
            symmetryPct: Int,
            lowImpact: Boolean,
            massFocused: Boolean,
            weightKg: Double
        ): List<String> {
            val pressKg = (weightKg * 0.22).roundToInt().coerceIn(6, 32)
            return when (weakZone) {
                BodyZone.CARDIO -> listOf(
                    if (lowImpact) "Low-Impact Step Jumping Jacks — 3x22" else "High-Tempo Jumping Jacks — 4x25",
                    if (lowImpact) "Chair-Touch Bodyweight Squats — 3x12" else "Deep Calorie-Burn Squats — 4x15",
                    "Incline Push-Ups (Metabolic Pace) — 3x12",
                    "Standing Overhead Reach & Cardio Pulse — 3x18"
                )
                BodyZone.SHOULDERS -> listOf(
                    if (massFocused) "Standing Overhead Barbell/DB Press (${pressKg}kg) — 4x8" else "Military Overhead Press — 4x10",
                    "Dumbbell Lateral Raises (V-Taper Width) — 4x15",
                    if (symmetryPct < 82) "Single-Arm Overhead Press (Left/Right Fix) — 3x10/arm" else "Arnold Press — 3x12",
                    "Pike / Incline Shoulder Push-Ups — 3x10"
                )
                BodyZone.BACK -> listOf(
                    "Unilateral Single-Arm Row (Posture Balance) — 4x10/side",
                    "Y-T-W Thoracic Spine Extensions — 3x12",
                    "Overhead Scapular Wall Press — 3x12",
                    if (lowImpact) "Supported Reverse Lunge & Reach — 3x10" else "Wide Pull-Up / Lat Pulldown — 4x8"
                )
                BodyZone.CHEST -> listOf(
                    if (massFocused) "Incline Dumbbell Chest Press (${pressKg}kg) — 4x8" else "Tempo Push-Ups (3s Descent) — 4x12",
                    if (shoulderToHipRatio < 1.25f) "Overhead Press to Upper Chest Build — 3x10" else "Close-Grip Diamond Push-Ups — 3x10",
                    "Deep Chest Push-Up Lockouts — 3x12",
                    "Goblet Squat & Core Brace — 3x10"
                )
                BodyZone.LEGS -> listOf(
                    if (lowImpact) "Box / Chair-Touch Squats — 3x12" else "Deep Back / Goblet Squats — 4x10",
                    "Alternating Split Squats (Left/Right Symmetry) — 3x10/leg",
                    "Hip Hinge RDL / Glute Bridge — 3x12",
                    "Explosive Calf Squat Pulse — 3x15"
                )
                else -> listOf(
                    "Overhead Spine Extension Press — 3x12",
                    "Deep Tempo Bodyweight Squats — 3x12",
                    if (bodyType == BodyType.TOO_MUCH_FATTY) "Incline Core-Braced Push-Ups — 3x10" else "Strict Plank Push-Ups — 3x12",
                    "Controlled Jumping Jacks (Posture Lock) — 3x20"
                )
            }
        }
    }
}

class BodyScanHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadLatestScan(userId: String): BodyScanResult? {
        return loadHistory(userId).firstOrNull()
    }

    fun loadHistory(userId: String): List<BodyScanResult> {
        val raw = prefs.getString(keyFor(userId), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    parseResult(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveScan(userId: String, result: BodyScanResult): List<BodyScanResult> {
        val updated = (listOf(result) + loadHistory(userId)).take(MAX_HISTORY)
        val arr = JSONArray()
        updated.forEach { item -> arr.put(toJson(item)) }
        prefs.edit().putString(keyFor(userId), arr.toString()).apply()
        return updated
    }

    private fun keyFor(userId: String) = "scans_${userId.ifBlank { "default" }}"

    private fun toJson(item: BodyScanResult): JSONObject {
        val exArray = JSONArray()
        item.recommendedExercises.forEach { exArray.put(it) }

        val q = item.suggestedQuest
        val qExArray = JSONArray()
        q.exercises.forEach { qExArray.put(it) }

        val questJson = JSONObject().apply {
            put("id", q.id)
            put("title", q.title)
            put("bodyZone", q.bodyZone.name)
            put("defaultRank", q.defaultRank.name)
            put("defaultDurationMin", q.defaultDurationMin)
            put("defaultSets", q.defaultSets)
            put("defaultReps", q.defaultReps)
            put("estimatedVolumeKg", q.estimatedVolumeKg)
            put("exercises", qExArray)
        }

        return JSONObject().apply {
            put("scannedAtEpochMs", item.scannedAtEpochMs)
            put("bodyRank", item.bodyRank.name)
            put("rankTitle", item.rankTitle)
            put("physiqueScore", item.physiqueScore)
            put("physiqueArchetype", item.physiqueArchetype)
            put("detectedBodyType", item.detectedBodyType.name)
            put("shoulderToHipRatio", item.shoulderToHipRatio.toDouble())
            put("postureSymmetryPct", item.postureSymmetryPct)
            put("spineAlignmentPct", item.spineAlignmentPct)
            put("bmiValue", item.bmiValue.toDouble())
            put("strongestZone", item.strongestZone.name)
            put("priorityWeakZone", item.priorityWeakZone.name)
            put("summaryVerdict", item.summaryVerdict)
            put("recommendedExercises", exArray)
            put("suggestedQuest", questJson)
        }
    }

    private fun parseResult(obj: JSONObject): BodyScanResult? {
        return runCatching {
            val exArr = obj.getJSONArray("recommendedExercises")
            val exercises = buildList {
                for (i in 0 until exArr.length()) add(exArr.getString(i))
            }
            val qObj = obj.getJSONObject("suggestedQuest")
            val qExArr = qObj.getJSONArray("exercises")
            val qExercises = buildList {
                for (i in 0 until qExArr.length()) add(qExArr.getString(i))
            }
            val quest = WorkoutQuestTemplate(
                id = qObj.getString("id"),
                title = qObj.getString("title"),
                bodyZone = BodyZone.fromRaw(qObj.getString("bodyZone")),
                defaultRank = RankDifficulty.fromRaw(qObj.getString("defaultRank")),
                defaultDurationMin = qObj.getInt("defaultDurationMin"),
                defaultSets = qObj.getInt("defaultSets"),
                defaultReps = qObj.getInt("defaultReps"),
                estimatedVolumeKg = qObj.getDouble("estimatedVolumeKg"),
                exercises = qExercises
            )

            BodyScanResult(
                scannedAtEpochMs = obj.getLong("scannedAtEpochMs"),
                bodyRank = RankDifficulty.fromRaw(obj.getString("bodyRank")),
                rankTitle = obj.getString("rankTitle"),
                physiqueScore = obj.getInt("physiqueScore"),
                physiqueArchetype = obj.getString("physiqueArchetype"),
                detectedBodyType = BodyType.fromRaw(obj.getString("detectedBodyType")),
                shoulderToHipRatio = obj.getDouble("shoulderToHipRatio").toFloat(),
                postureSymmetryPct = obj.getInt("postureSymmetryPct"),
                spineAlignmentPct = obj.getInt("spineAlignmentPct"),
                bmiValue = obj.getDouble("bmiValue").toFloat(),
                strongestZone = BodyZone.fromRaw(obj.getString("strongestZone")),
                priorityWeakZone = BodyZone.fromRaw(obj.getString("priorityWeakZone")),
                summaryVerdict = obj.getString("summaryVerdict"),
                recommendedExercises = exercises,
                suggestedQuest = quest
            )
        }.getOrNull()
    }

    private companion object {
        const val PREFS_NAME = "arisefit_body_scans"
        const val MAX_HISTORY = 5
    }
}
