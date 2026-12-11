package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.pose.PoseExerciseType
import com.example.pose.PoseRepEngine
import com.example.pose.PoseSkeletonSpec
import com.example.pose.PoseTrackingUiState
import com.example.pose.RepPhase
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.RankGold
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.delay

private fun inferExerciseTypeForStep(
    exerciseName: String?,
    fallback: PoseExerciseType
): PoseExerciseType {
    val name = exerciseName?.lowercase().orEmpty()
    return when {
        listOf("squat", "lunge", "leg", "calf", "rdl", "deadlift", "thrust").any { it in name } ->
            PoseExerciseType.SQUATS
        listOf("overhead", "shoulder", "lateral", "raise", "pike", "pull", "row", "face pull").any { it in name } ->
            PoseExerciseType.SHOULDER_PRESS
        listOf("push", "press", "chest", "dip", "curl", "tricep", "arm", "fly").any { it in name } ->
            PoseExerciseType.PUSH_UPS
        listOf("jack", "jump", "burpee", "sprint", "cardio", "mountain", "plank", "crunch", "hollow").any { it in name } ->
            PoseExerciseType.JUMPING_JACKS
        else -> fallback
    }
}

@Composable
fun LivePoseCameraOverlay(
    questTitle: String,
    initialExercise: PoseExerciseType,
    exercises: List<String> = emptyList(),
    initialCompletedExercises: Int = 0,
    repsPerExercise: Int = 6,
    targetRepsGoal: Int? = null,
    onPartialExit: (
        completedExercises: Int,
        totalRepsDetected: Int,
        elapsedSeconds: Int
    ) -> Unit = { _, _, _ -> },
    onAutoClaimWorkout: (
        repsDetected: Int,
        elapsedSeconds: Int,
        exerciseType: PoseExerciseType,
        formAccuracyPct: Int
    ) -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = {
            onPartialExit(initialCompletedExercises, 0, 0)
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = SystemObsidian
        ) {
            if (!hasCameraPermission) {
                CameraPermissionScreen(
                    questTitle = questTitle,
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onDismiss = { onPartialExit(initialCompletedExercises, 0, 0) }
                )
            } else {
                CameraPoseScannerContent(
                    questTitle = questTitle,
                    initialExercise = initialExercise,
                    exercises = exercises,
                    initialCompletedExercises = initialCompletedExercises,
                    repsPerExercise = repsPerExercise,
                    targetRepsGoal = targetRepsGoal,
                    onPartialExit = onPartialExit,
                    onAutoClaimWorkout = onAutoClaimWorkout
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionScreen(
    questTitle: String,
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SystemObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        SystemHudPanel(
            accentColor = SystemCyan,
            elevated = true,
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = null,
                    tint = SystemCyan,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = SystemCyan,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Quest: $questTitle",
                    style = MaterialTheme.typography.labelLarge,
                    color = RankGold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.camera_permission_rationale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_camera_permission_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SystemCyan,
                        contentColor = SystemObsidian
                    )
                ) {
                    Text(
                        text = stringResource(R.string.grant_camera_access),
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cancel_camera_permission_button"),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Text("Return to Quest", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CameraPoseScannerContent(
    questTitle: String,
    initialExercise: PoseExerciseType,
    exercises: List<String>,
    initialCompletedExercises: Int,
    repsPerExercise: Int,
    targetRepsGoal: Int?,
    onPartialExit: (
        completedExercises: Int,
        totalRepsDetected: Int,
        elapsedSeconds: Int
    ) -> Unit,
    onAutoClaimWorkout: (
        repsDetected: Int,
        elapsedSeconds: Int,
        exerciseType: PoseExerciseType,
        formAccuracyPct: Int
    ) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val totalSteps = exercises.size.coerceAtLeast(1)
    var completedSteps by remember {
        mutableIntStateOf(initialCompletedExercises.coerceIn(0, totalSteps))
    }
    var cumulativeReps by remember { mutableIntStateOf(0) }
    var autoClaimTriggered by remember { mutableStateOf(false) }

    val activeStepName = exercises.getOrNull(completedSteps) ?: questTitle
    val stepRepTarget = if (exercises.isNotEmpty()) {
        repsPerExercise.coerceAtLeast(1)
    } else {
        (targetRepsGoal ?: 10).coerceAtLeast(1)
    }

    var selectedExercise by remember {
        mutableStateOf(
            if (exercises.isNotEmpty()) {
                inferExerciseTypeForStep(activeStepName, initialExercise)
            } else {
                initialExercise
            }
        )
    }
    var useFrontCamera by remember { mutableStateOf(true) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val repEngine = remember { PoseRepEngine(selectedExercise) }
    var trackingState by remember {
        mutableStateOf(
            PoseTrackingUiState(
                exerciseType = selectedExercise,
                formCue = selectedExercise.instruction
            )
        )
    }

    LaunchedEffect(selectedExercise) {
        repEngine.setExercise(selectedExercise)
        trackingState = trackingState.copy(
            exerciseType = selectedExercise,
            formCue = selectedExercise.instruction
        )
    }

    // Advance step automatically when reps for current exercise reach stepRepTarget
    LaunchedEffect(trackingState.repCount, completedSteps) {
        if (!autoClaimTriggered && trackingState.repCount >= stepRepTarget) {
            if (exercises.isNotEmpty()) {
                if (completedSteps < exercises.size) {
                    cumulativeReps += trackingState.repCount
                    val nextCompleted = completedSteps + 1
                    completedSteps = nextCompleted
                    repEngine.resetCounts()
                    val nextType = inferExerciseTypeForStep(
                        exercises.getOrNull(nextCompleted),
                        initialExercise
                    )
                    selectedExercise = nextType
                    trackingState = trackingState.copy(
                        repCount = 0,
                        exerciseType = nextType,
                        stageLabel = if (nextCompleted >= exercises.size) {
                            "ALL EXERCISES VERIFIED"
                        } else {
                            "STEP ${nextCompleted + 1}/${exercises.size} ACTIVE"
                        },
                        formCue = if (nextCompleted >= exercises.size) {
                            "Quest cleared! Auto-claiming XP..."
                        } else {
                            "Next: ${exercises.getOrNull(nextCompleted).orEmpty()}"
                        }
                    )
                }
            } else {
                cumulativeReps = trackingState.repCount
                completedSteps = 1
            }
        }
    }

    // Auto-claim XP automatically once all exercises are complete (never manual quick-complete)
    val allExercisesComplete = completedSteps >= totalSteps
    LaunchedEffect(allExercisesComplete) {
        if (allExercisesComplete && !autoClaimTriggered) {
            autoClaimTriggered = true
            delay(850L)
            onAutoClaimWorkout(
                cumulativeReps.coerceAtLeast(trackingState.repCount),
                elapsedSeconds,
                selectedExercise,
                trackingState.formAccuracyPercent.coerceAtLeast(85)
            )
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context)
    }

    DisposableEffect(lifecycleOwner, useFrontCamera) {
        val options = PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
        val poseDetector = PoseDetection.getClient(options)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        cameraController.cameraSelector = if (useFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        cameraController.setImageAnalysisAnalyzer(
            mainExecutor,
            MlKitAnalyzer(
                listOf(poseDetector),
                ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
                mainExecutor
            ) { result ->
                val error = result.getThrowable(poseDetector)
                if (error != null) {
                    cameraError = error.localizedMessage ?: "Pose analyzer error"
                    return@MlKitAnalyzer
                }
                val pose = result.getValue(poseDetector) ?: return@MlKitAnalyzer
                val vw = previewView.width
                val vh = previewView.height
                if (vw > 0 && vh > 0) {
                    cameraError = null
                    trackingState = repEngine.processPose(pose, vw, vh)
                }
            }
        )

        try {
            cameraController.bindToLifecycle(lifecycleOwner)
            previewView.controller = cameraController
            cameraError = null
        } catch (e: Exception) {
            cameraError = "Camera hardware unavailable: ${e.localizedMessage ?: "unknown error"}"
        }

        onDispose {
            runCatching {
                cameraController.clearImageAnalysisAnalyzer()
                cameraController.unbind()
            }
            runCatching {
                poseDetector.close()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. LIVE CAMERA PREVIEW
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // 2. SHARP SCANNING RETICLE & LASER SWEEP OVERLAY
        SharpScannerReticleCanvas(
            bodyDetected = trackingState.bodyDetected,
            allComplete = allExercisesComplete,
            modifier = Modifier.fillMaxSize()
        )

        // 3. REAL-TIME SYSTEM SKELETON WIREFRAME OVERLAY
        PoseSkeletonCanvas(
            state = trackingState,
            modifier = Modifier.fillMaxSize()
        )

        // 4. TOP & BOTTOM SCRIM FOR CRISP HUD CONTRAST
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to SystemObsidian.copy(alpha = 0.84f),
                        0.24f to Color.Transparent,
                        0.60f to Color.Transparent,
                        1.0f to SystemObsidian.copy(alpha = 0.94f)
                    )
                )
        )

        // 5. SHARP HUD CONTROLS OVERLAY
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP HEADER + EXERCISE STEP + MODE CHIPS
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "[ ${stringResource(R.string.pose_tracker_title)} // ACTIVE ]",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (allExercisesComplete) QuestEmerald else SystemCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = questTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { useFrontCamera = !useFrontCamera },
                            modifier = Modifier.testTag("flip_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cameraswitch,
                                contentDescription = "Switch front/back camera",
                                tint = SystemCyan
                            )
                        }
                        IconButton(
                            onClick = {
                                onPartialExit(
                                    completedSteps,
                                    cumulativeReps + trackingState.repCount,
                                    elapsedSeconds
                                )
                            },
                            modifier = Modifier.testTag("close_pose_scanner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Save progress & close camera",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // CURRENT EXERCISE STEP BANNER
                if (exercises.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(4.dp),
                        color = SystemPanelElevated.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, if (allExercisesComplete) QuestEmerald else SystemCyan)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (allExercisesComplete) {
                                        "ALL ${exercises.size}/${exercises.size} EXERCISES COMPLETE"
                                    } else {
                                        "EXERCISE ${completedSteps + 1}/${exercises.size}: $activeStepName"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (allExercisesComplete) QuestEmerald else RankGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${trackingState.repCount}/$stepRepTarget",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SystemCyan
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (allExercisesComplete) {
                                        1f
                                    } else {
                                        ((completedSteps.toFloat() + (trackingState.repCount.toFloat() / stepRepTarget.toFloat()).coerceIn(0f, 1f)) /
                                            exercises.size.toFloat()).coerceIn(0f, 1f)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                                color = if (allExercisesComplete) QuestEmerald else SystemCyan,
                                trackColor = SystemObsidian
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PoseExerciseType.entries.forEach { mode ->
                        val isSelected = mode == selectedExercise
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedExercise = mode },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.testTag("pose_mode_${mode.name.lowercase()}"),
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SystemCyan.copy(alpha = 0.28f),
                                selectedLabelColor = SystemCyan,
                                containerColor = SystemPanelElevated.copy(alpha = 0.8f)
                            )
                        )
                    }
                }
            }

            // CENTER ERROR NOTICE (IF DEVICE LACKS CAMERA)
            val err = cameraError
            if (err != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = PenaltyCrimson.copy(alpha = 0.22f),
                    border = BorderStroke(1.5.dp, PenaltyCrimson)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = PenaltyCrimson)
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // BOTTOM TELEMETRY & AUTO-CLAIM LOCKED STATUS
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(4.dp),
                color = SystemPanelElevated.copy(alpha = 0.92f),
                border = BorderStroke(
                    1.5.dp,
                    if (allExercisesComplete) QuestEmerald
                    else if (trackingState.bodyDetected) QuestEmerald.copy(alpha = 0.75f)
                    else SystemCyan.copy(alpha = 0.65f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "STEP REPS (${trackingState.repCount}/$stepRepTarget)",
                                style = MaterialTheme.typography.labelSmall,
                                color = SystemCyan
                            )
                            Text(
                                text = "${cumulativeReps + trackingState.repCount}",
                                style = MaterialTheme.typography.displaySmall,
                                color = if (allExercisesComplete) QuestEmerald else RankGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("JOINT ANGLE", style = MaterialTheme.typography.labelSmall, color = MonarchViolet)
                            Text(
                                text = trackingState.activeAngleDeg?.let { "$it°" } ?: "--",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val mins = elapsedSeconds / 60
                            val secs = elapsedSeconds % 60
                            Text("SCAN TIME", style = MaterialTheme.typography.labelSmall, color = QuestEmerald)
                            Text(
                                text = String.format("%02d:%02d", mins, secs),
                                style = MaterialTheme.typography.headlineSmall,
                                color = QuestEmerald
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RankBadgePill(
                            rankText = trackingState.stageLabel,
                            color = when (trackingState.phase) {
                                RepPhase.ACTIVE_PEAK -> QuestEmerald
                                RepPhase.READY -> SystemCyan
                                RepPhase.SEARCHING -> RankGold
                            }
                        )
                        if (trackingState.formAccuracyPercent > 0) {
                            Text(
                                text = "Form ${trackingState.formAccuracyPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = QuestEmerald
                            )
                        }
                    }

                    Text(
                        text = trackingState.formCue,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                repEngine.resetCounts()
                                trackingState = trackingState.copy(repCount = 0, formAccuracyPercent = 0)
                            },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .testTag("reset_pose_reps_button"),
                            border = BorderStroke(1.dp, HudBorder)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                        // NON-CLICKABLE AUTO-CLAIM STATUS INDICATOR
                        Surface(
                            modifier = Modifier
                                .weight(1.65f)
                                .height(48.dp)
                                .testTag("auto_claim_status_badge"),
                            shape = RoundedCornerShape(4.dp),
                            color = if (allExercisesComplete) {
                                QuestEmerald.copy(alpha = 0.24f)
                            } else {
                                SystemObsidian.copy(alpha = 0.8f)
                            },
                            border = BorderStroke(
                                1.5.dp,
                                if (allExercisesComplete) QuestEmerald else RankGold.copy(alpha = 0.65f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (allExercisesComplete) Icons.Default.AutoAwesome else Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (allExercisesComplete) QuestEmerald else RankGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (allExercisesComplete) {
                                        "AUTO-CLAIMING XP..."
                                    } else {
                                        "AUTO XP AFTER ALL ($completedSteps/$totalSteps)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (allExercisesComplete) QuestEmerald else RankGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SharpScannerReticleCanvas(
    bodyDetected: Boolean,
    allComplete: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "scanner_beam")
    val beamProgress by transition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.80f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_y"
    )

    Canvas(modifier = modifier) {
        val color = when {
            allComplete -> QuestEmerald
            bodyDetected -> QuestEmerald.copy(alpha = 0.9f)
            else -> SystemCyan
        }

        val left = size.width * 0.08f
        val right = size.width * 0.92f
        val top = size.height * 0.16f
        val bottom = size.height * 0.80f
        val bracketLen = size.width * 0.09f
        val strokePx = 6f

        // Sharp HUD Corner Brackets (Top-Left, Top-Right, Bottom-Left, Bottom-Right)
        // Top-Left
        drawLine(color, Offset(left, top), Offset(left + bracketLen, top), strokePx)
        drawLine(color, Offset(left, top), Offset(left, top + bracketLen), strokePx)
        // Top-Right
        drawLine(color, Offset(right, top), Offset(right - bracketLen, top), strokePx)
        drawLine(color, Offset(right, top), Offset(right, top + bracketLen), strokePx)
        // Bottom-Left
        drawLine(color, Offset(left, bottom), Offset(left + bracketLen, bottom), strokePx)
        drawLine(color, Offset(left, bottom), Offset(left, bottom - bracketLen), strokePx)
        // Bottom-Right
        drawLine(color, Offset(right, bottom), Offset(right - bracketLen, bottom), strokePx)
        drawLine(color, Offset(right, bottom), Offset(right, bottom - bracketLen), strokePx)

        // Subtle animated scanning laser beam
        val beamY = size.height * beamProgress
        drawLine(
            brush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.2f to color.copy(alpha = 0.55f),
                0.5f to color.copy(alpha = 0.95f),
                0.8f to color.copy(alpha = 0.55f),
                1.0f to Color.Transparent
            ),
            start = Offset(left, beamY),
            end = Offset(right, beamY),
            strokeWidth = 4f
        )
    }
}

@Composable
private fun PoseSkeletonCanvas(
    state: PoseTrackingUiState,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (state.landmarks.isEmpty()) return@Canvas

        val boneColor = when (state.phase) {
            RepPhase.ACTIVE_PEAK -> QuestEmerald
            RepPhase.READY -> SystemCyan
            RepPhase.SEARCHING -> RankGold
        }

        for ((startType, endType) in PoseSkeletonSpec.boneConnections) {
            val start = state.landmarks[startType] ?: continue
            val end = state.landmarks[endType] ?: continue
            if (start.likelihood < 0.45f || end.likelihood < 0.45f) continue

            val p1 = Offset(start.nx * size.width, start.ny * size.height)
            val p2 = Offset(end.nx * size.width, end.ny * size.height)

            drawLine(
                color = boneColor.copy(alpha = 0.28f),
                start = p1,
                end = p2,
                strokeWidth = 14f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = boneColor,
                start = p1,
                end = p2,
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
        }

        state.landmarks.values.forEach { point ->
            if (point.likelihood >= 0.45f) {
                val center = Offset(point.nx * size.width, point.ny * size.height)
                drawCircle(
                    color = boneColor.copy(alpha = 0.35f),
                    radius = 13f,
                    center = center
                )
                drawCircle(
                    color = Color.White,
                    radius = 6f,
                    center = center
                )
            }
        }
    }
}
