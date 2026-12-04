package com.example.pose

import android.os.SystemClock
import com.example.data.BodyZone
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.abs
import kotlin.math.atan2

enum class PoseExerciseType(
    val label: String,
    val targetZone: BodyZone,
    val instruction: String
) {
    SQUATS(
        label = "Squats",
        targetZone = BodyZone.LEGS,
        instruction = "Keep legs & hips visible; bend knees below 105° then stand tall"
    ),
    PUSH_UPS(
        label = "Push-Ups",
        targetZone = BodyZone.CHEST,
        instruction = "Side/angled view of upper body; bend elbows below 98° and push up"
    ),
    SHOULDER_PRESS(
        label = "Overhead Press",
        targetZone = BodyZone.SHOULDERS,
        instruction = "Waist-up view; bend elbows at rack (<105°) then press wrists overhead (>152°)"
    ),
    JUMPING_JACKS(
        label = "Jumping Jacks",
        targetZone = BodyZone.CARDIO,
        instruction = "Full body in frame; sweep arms overhead (>130°) and return to sides"
    );

    companion object {
        fun forBodyZone(zone: BodyZone): PoseExerciseType = when (zone) {
            BodyZone.LEGS -> SQUATS
            BodyZone.CHEST, BodyZone.ARMS -> PUSH_UPS
            BodyZone.SHOULDERS, BodyZone.BACK -> SHOULDER_PRESS
            BodyZone.CARDIO, BodyZone.CORE, BodyZone.FULL_BODY -> JUMPING_JACKS
        }
    }
}

data class NormalizedLandmarkPoint(
    val type: Int,
    val nx: Float,
    val ny: Float,
    val likelihood: Float
)

enum class RepPhase {
    SEARCHING,
    READY,
    ACTIVE_PEAK
}

data class PoseTrackingUiState(
    val exerciseType: PoseExerciseType = PoseExerciseType.SQUATS,
    val repCount: Int = 0,
    val formAccuracyPercent: Int = 0,
    val activeAngleDeg: Int? = null,
    val phase: RepPhase = RepPhase.SEARCHING,
    val stageLabel: String = "SCANNING HUNTER SILHOUETTE",
    val formCue: String = "Step back so your body fits cleanly inside the System scanner",
    val bodyDetected: Boolean = false,
    val landmarks: Map<Int, NormalizedLandmarkPoint> = emptyMap()
)

object PoseSkeletonSpec {
    val boneConnections: List<Pair<Int, Int>> = listOf(
        // Torso
        PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
        PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP,
        PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP,
        PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
        // Left Arm
        PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW,
        PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
        // Right Arm
        PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW,
        PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
        // Left Leg
        PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE,
        PoseLandmark.LEFT_KNEE to PoseLandmark.LEFT_ANKLE,
        // Right Leg
        PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE,
        PoseLandmark.RIGHT_KNEE to PoseLandmark.RIGHT_ANKLE,
        // Head anchor
        PoseLandmark.NOSE to PoseLandmark.LEFT_SHOULDER,
        PoseLandmark.NOSE to PoseLandmark.RIGHT_SHOULDER
    )
}

class PoseRepEngine(
    initialExercise: PoseExerciseType = PoseExerciseType.SQUATS
) {
    private var exerciseType: PoseExerciseType = initialExercise
    private var repCount: Int = 0
    private var inActivePeak: Boolean = false
    private var peakEnteredAtMs: Long = 0L
    private var lastRepTimestampMs: Long = 0L
    private var goodFormFrames: Int = 0
    private var totalTrackedFrames: Int = 0

    fun setExercise(type: PoseExerciseType) {
        if (exerciseType != type) {
            exerciseType = type
            inActivePeak = false
            peakEnteredAtMs = 0L
        }
    }

    fun resetCounts() {
        repCount = 0
        inActivePeak = false
        peakEnteredAtMs = 0L
        lastRepTimestampMs = 0L
        goodFormFrames = 0
        totalTrackedFrames = 0
    }

    fun processPose(
        pose: Pose,
        viewWidth: Int,
        viewHeight: Int
    ): PoseTrackingUiState {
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

        if (landmarkMap.isEmpty()) {
            return PoseTrackingUiState(
                exerciseType = exerciseType,
                repCount = repCount,
                formAccuracyPercent = currentAccuracy(),
                activeAngleDeg = null,
                phase = RepPhase.SEARCHING,
                stageLabel = "AWAITING SUBJECT",
                formCue = exerciseType.instruction,
                bodyDetected = false,
                landmarks = emptyMap()
            )
        }

        val now = SystemClock.elapsedRealtime()
        return when (exerciseType) {
            PoseExerciseType.SQUATS -> evaluateSquats(pose, landmarkMap, now)
            PoseExerciseType.PUSH_UPS -> evaluatePushUps(pose, landmarkMap, now)
            PoseExerciseType.SHOULDER_PRESS -> evaluateShoulderPress(pose, landmarkMap, now)
            PoseExerciseType.JUMPING_JACKS -> evaluateJumpingJacks(pose, landmarkMap, now)
        }
    }

    private fun evaluateSquats(
        pose: Pose,
        landmarks: Map<Int, NormalizedLandmarkPoint>,
        now: Long
    ): PoseTrackingUiState {
        val angle = bestSideAngle(
            pose = pose,
            leftTriplet = Triple(PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_ANKLE),
            rightTriplet = Triple(PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE, PoseLandmark.RIGHT_ANKLE)
        ) ?: return missingLandmarksState("SHOW HIPS, KNEES & ANKLES", landmarks)

        totalTrackedFrames++
        if (angle < 110.0 || angle > 152.0) goodFormFrames++

        var phase = if (inActivePeak) RepPhase.ACTIVE_PEAK else RepPhase.READY
        var stage = if (inActivePeak) "DEEP SQUAT HOLD" else "STANDING READY"
        var cue = "Bend knees smoothly below 105°"

        if (!inActivePeak && angle < 105.0) {
            inActivePeak = true
            peakEnteredAtMs = now
            phase = RepPhase.ACTIVE_PEAK
            stage = "BOTTOM DEPTH REACHED"
            cue = "Great depth! Drive through heels to stand!"
        } else if (inActivePeak && angle < 120.0) {
            stage = "DEEP SQUAT"
            cue = "Hold posture — push back up to lock out"
        } else if (inActivePeak && angle > 152.0) {
            val heldLongEnough = (now - peakEnteredAtMs) >= 180L
            val debounced = (now - lastRepTimestampMs) >= 450L
            inActivePeak = false
            phase = RepPhase.READY
            if (heldLongEnough && debounced) {
                repCount++
                lastRepTimestampMs = now
                stage = "REP #$repCount VERIFIED"
                cue = "Clean squat lockout! Ready for next rep"
            } else {
                stage = "STANDING READY"
                cue = "Control tempo on the descent"
            }
        } else if (!inActivePeak && angle in 105.0..145.0) {
            cue = "Drop lower (<105° knee angle) to register rep"
        }

        return PoseTrackingUiState(
            exerciseType = exerciseType,
            repCount = repCount,
            formAccuracyPercent = currentAccuracy(),
            activeAngleDeg = angle.toInt(),
            phase = phase,
            stageLabel = stage,
            formCue = cue,
            bodyDetected = true,
            landmarks = landmarks
        )
    }

    private fun evaluatePushUps(
        pose: Pose,
        landmarks: Map<Int, NormalizedLandmarkPoint>,
        now: Long
    ): PoseTrackingUiState {
        val angle = bestSideAngle(
            pose = pose,
            leftTriplet = Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST),
            rightTriplet = Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST)
        ) ?: return missingLandmarksState("SHOW SHOULDERS, ELBOWS & WRISTS", landmarks)

        totalTrackedFrames++
        if (angle < 100.0 || angle > 152.0) goodFormFrames++

        var phase = if (inActivePeak) RepPhase.ACTIVE_PEAK else RepPhase.READY
        var stage = if (inActivePeak) "CHEST LOWERED" else "ARM EXTENSION READY"
        var cue = "Lower until elbow angle drops below 98°"

        if (!inActivePeak && angle < 98.0) {
            inActivePeak = true
            peakEnteredAtMs = now
            phase = RepPhase.ACTIVE_PEAK
            stage = "BOTTOM PRESS POSITION"
            cue = "Chest down! Push straight up to lockout!"
        } else if (inActivePeak && angle > 152.0) {
            val heldLongEnough = (now - peakEnteredAtMs) >= 180L
            val debounced = (now - lastRepTimestampMs) >= 450L
            inActivePeak = false
            phase = RepPhase.READY
            if (heldLongEnough && debounced) {
                repCount++
                lastRepTimestampMs = now
                stage = "REP #$repCount VERIFIED"
                cue = "Full extension locked! Keep core tight"
            }
        } else if (!inActivePeak && angle in 98.0..145.0) {
            cue = "Lower elbows a bit further (<98°)"
        }

        return PoseTrackingUiState(
            exerciseType = exerciseType,
            repCount = repCount,
            formAccuracyPercent = currentAccuracy(),
            activeAngleDeg = angle.toInt(),
            phase = phase,
            stageLabel = stage,
            formCue = cue,
            bodyDetected = true,
            landmarks = landmarks
        )
    }

    private fun evaluateShoulderPress(
        pose: Pose,
        landmarks: Map<Int, NormalizedLandmarkPoint>,
        now: Long
    ): PoseTrackingUiState {
        val angle = bestSideAngle(
            pose = pose,
            leftTriplet = Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST),
            rightTriplet = Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST)
        ) ?: return missingLandmarksState("SHOW SHOULDERS, ELBOWS & WRISTS", landmarks)

        val lWrist = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
        val lShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
        val rWrist = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)
        val rShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
        val handsOverhead = listOfNotNull(
            if (lWrist != null && lShoulder != null && lWrist.inFrameLikelihood > 0.45f) lWrist.position.y < lShoulder.position.y else null,
            if (rWrist != null && rShoulder != null && rWrist.inFrameLikelihood > 0.45f) rWrist.position.y < rShoulder.position.y else null
        ).any { it }

        totalTrackedFrames++
        if (angle < 108.0 || (angle > 150.0 && handsOverhead)) goodFormFrames++

        var phase = if (inActivePeak) RepPhase.ACTIVE_PEAK else RepPhase.READY
        var stage = if (inActivePeak) "RACKED — READY TO PRESS" else "STAND & RACK"
        var cue = "Bring hands to shoulder rack (<105°), then press up"

        if (!inActivePeak && angle < 105.0) {
            inActivePeak = true
            peakEnteredAtMs = now
            phase = RepPhase.ACTIVE_PEAK
            stage = "SHOULDER RACK LOADED"
            cue = "Drive wrists overhead (>152°)!"
        } else if (inActivePeak && angle > 152.0 && handsOverhead) {
            val heldLongEnough = (now - peakEnteredAtMs) >= 180L
            val debounced = (now - lastRepTimestampMs) >= 450L
            inActivePeak = false
            phase = RepPhase.READY
            if (heldLongEnough && debounced) {
                repCount++
                lastRepTimestampMs = now
                stage = "REP #$repCount VERIFIED"
                cue = "Clean overhead lockout! Lower back to rack"
            }
        }

        return PoseTrackingUiState(
            exerciseType = exerciseType,
            repCount = repCount,
            formAccuracyPercent = currentAccuracy(),
            activeAngleDeg = angle.toInt(),
            phase = phase,
            stageLabel = stage,
            formCue = cue,
            bodyDetected = true,
            landmarks = landmarks
        )
    }

    private fun evaluateJumpingJacks(
        pose: Pose,
        landmarks: Map<Int, NormalizedLandmarkPoint>,
        now: Long
    ): PoseTrackingUiState {
        val angle = bestSideAngle(
            pose = pose,
            leftTriplet = Triple(PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW),
            rightTriplet = Triple(PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW)
        ) ?: return missingLandmarksState("SHOW TORSO & ARMS IN FRAME", landmarks)

        totalTrackedFrames++
        if (angle > 125.0 || angle < 48.0) goodFormFrames++

        var phase = if (inActivePeak) RepPhase.ACTIVE_PEAK else RepPhase.READY
        var stage = if (inActivePeak) "ARMS OVERHEAD PEAK" else "ARMS AT SIDES"
        var cue = "Sweep arms wide overhead (>130°)"

        if (!inActivePeak && angle > 130.0) {
            inActivePeak = true
            peakEnteredAtMs = now
            phase = RepPhase.ACTIVE_PEAK
            stage = "APEX REACHED"
            cue = "Bring arms cleanly down to hips!"
        } else if (inActivePeak && angle < 45.0) {
            val heldLongEnough = (now - peakEnteredAtMs) >= 140L
            val debounced = (now - lastRepTimestampMs) >= 350L
            inActivePeak = false
            phase = RepPhase.READY
            if (heldLongEnough && debounced) {
                repCount++
                lastRepTimestampMs = now
                stage = "REP #$repCount VERIFIED"
                cue = "Rhythm locked — keep moving!"
            }
        }

        return PoseTrackingUiState(
            exerciseType = exerciseType,
            repCount = repCount,
            formAccuracyPercent = currentAccuracy(),
            activeAngleDeg = angle.toInt(),
            phase = phase,
            stageLabel = stage,
            formCue = cue,
            bodyDetected = true,
            landmarks = landmarks
        )
    }

    private fun missingLandmarksState(
        hint: String,
        landmarks: Map<Int, NormalizedLandmarkPoint>
    ): PoseTrackingUiState = PoseTrackingUiState(
        exerciseType = exerciseType,
        repCount = repCount,
        formAccuracyPercent = currentAccuracy(),
        activeAngleDeg = null,
        phase = RepPhase.SEARCHING,
        stageLabel = hint,
        formCue = "Adjust distance/lighting so all target joints stay visible",
        bodyDetected = false,
        landmarks = landmarks
    )

    private fun currentAccuracy(): Int {
        if (totalTrackedFrames == 0) return 0
        return ((goodFormFrames * 100) / totalTrackedFrames).coerceIn(50, 100)
    }

    private fun bestSideAngle(
        pose: Pose,
        leftTriplet: Triple<Int, Int, Int>,
        rightTriplet: Triple<Int, Int, Int>
    ): Double? {
        val left = computeTripletAngle(pose, leftTriplet)
        val right = computeTripletAngle(pose, rightTriplet)
        return when {
            left != null && right != null -> if (left.second >= right.second) left.first else right.first
            left != null -> left.first
            right != null -> right.first
            else -> null
        }
    }

    private fun computeTripletAngle(
        pose: Pose,
        triplet: Triple<Int, Int, Int>,
        minLikelihood: Float = 0.50f
    ): Pair<Double, Float>? {
        val a = pose.getPoseLandmark(triplet.first) ?: return null
        val b = pose.getPoseLandmark(triplet.second) ?: return null
        val c = pose.getPoseLandmark(triplet.third) ?: return null
        val minConfidence = minOf(a.inFrameLikelihood, b.inFrameLikelihood, c.inFrameLikelihood)
        if (minConfidence < minLikelihood) return null

        val radians = atan2(
            (c.position.y - b.position.y).toDouble(),
            (c.position.x - b.position.x).toDouble()
        ) - atan2(
            (a.position.y - b.position.y).toDouble(),
            (a.position.x - b.position.x).toDouble()
        )
        var degrees = abs(Math.toDegrees(radians))
        if (degrees > 180.0) degrees = 360.0 - degrees
        return degrees to minConfidence
    }
}
