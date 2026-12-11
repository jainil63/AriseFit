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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.UserProfile
import com.example.pose.BodyPhysiqueAnalyzer
import com.example.pose.BodyScanLiveState
import com.example.pose.BodyScanResult
import com.example.pose.PoseSkeletonSpec
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.RankGold
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BodyScanCameraOverlay(
    profile: UserProfile,
    workoutsCompleted: Int,
    onDismiss: () -> Unit,
    onScanComplete: (BodyScanResult) -> Unit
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
        onDismissRequest = onDismiss,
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
                BodyScanPermissionCard(
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onDismiss = onDismiss
                )
            } else {
                BodyScanCameraContent(
                    profile = profile,
                    workoutsCompleted = workoutsCompleted,
                    onDismiss = onDismiss,
                    onScanComplete = onScanComplete
                )
            }
        }
    }
}

@Composable
private fun BodyScanPermissionCard(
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
            accentColor = RankGold,
            elevated = true,
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AccessibilityNew,
                    contentDescription = null,
                    tint = RankGold,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "[ SYSTEM BODY SCANNER ]",
                    style = MaterialTheme.typography.titleMedium,
                    color = RankGold,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.body_scan_camera_rationale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_body_scan_camera_button"),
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
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Text("Return", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun BodyScanCameraContent(
    profile: UserProfile,
    workoutsCompleted: Int,
    onDismiss: () -> Unit,
    onScanComplete: (BodyScanResult) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var useFrontCamera by remember { mutableStateOf(true) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var liveState by remember { mutableStateOf(BodyScanLiveState()) }
    var finishedResult by remember { mutableStateOf<BodyScanResult?>(null) }
    var completedDispatched by remember { mutableStateOf(false) }

    val analyzer = remember(profile, workoutsCompleted) {
        BodyPhysiqueAnalyzer(profile = profile, workoutsCompleted = workoutsCompleted)
    }

    LaunchedEffect(finishedResult) {
        val result = finishedResult
        if (result != null && !completedDispatched) {
            completedDispatched = true
            delay(500L)
            onScanComplete(result)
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
                    cameraError = error.localizedMessage ?: "Body pose analyzer error"
                    return@MlKitAnalyzer
                }
                val pose = result.getValue(poseDetector) ?: return@MlKitAnalyzer
                val vw = previewView.width
                val vh = previewView.height
                if (vw > 0 && vh > 0 && finishedResult == null) {
                    cameraError = null
                    val (updatedLive, computedResult) = analyzer.processFrame(pose, vw, vh)
                    liveState = updatedLive
                    if (computedResult != null) {
                        finishedResult = computedResult
                    }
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
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        BodyReticleCanvas(
            liveState = liveState,
            scanCompleted = finishedResult != null,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to SystemObsidian.copy(alpha = 0.85f),
                        0.22f to Color.Transparent,
                        0.66f to Color.Transparent,
                        1.0f to SystemObsidian.copy(alpha = 0.94f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "[ ${stringResource(R.string.body_scan_title)} // ACTIVE ]",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (finishedResult != null) QuestEmerald else RankGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "On-Device Proportion & Posture Evaluation",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        modifier = Modifier.testTag("body_scan_flip_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Flip camera",
                            tint = SystemCyan
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("body_scan_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close body scanner",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            val err = cameraError
            if (err != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = PenaltyCrimson.copy(alpha = 0.24f),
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

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(4.dp),
                color = SystemPanelElevated.copy(alpha = 0.92f),
                border = BorderStroke(
                    1.5.dp,
                    if (finishedResult != null) QuestEmerald
                    else if (liveState.bodyAligned) SystemCyan
                    else RankGold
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
                            Text("SCAN PROGRESS", style = MaterialTheme.typography.labelSmall, color = SystemCyan)
                            Text(
                                text = "${(liveState.progressFraction * 100).roundToInt()}%",
                                style = MaterialTheme.typography.displaySmall,
                                color = if (finishedResult != null) QuestEmerald else RankGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("SHOULDER / HIP", style = MaterialTheme.typography.labelSmall, color = MonarchViolet)
                            Text(
                                text = liveState.liveShoulderHipRatio?.let {
                                    String.format(Locale.US, "%.2f", it)
                                } ?: "--",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("SYMMETRY", style = MaterialTheme.typography.labelSmall, color = QuestEmerald)
                            Text(
                                text = liveState.liveSymmetryPct?.let { "$it%" } ?: "--",
                                style = MaterialTheme.typography.headlineSmall,
                                color = QuestEmerald
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { liveState.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = if (finishedResult != null) QuestEmerald else SystemCyan,
                        trackColor = SystemObsidian
                    )

                    Text(
                        text = liveState.statusPrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (liveState.bodyAligned) QuestEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            analyzer.reset()
                            finishedResult = null
                            completedDispatched = false
                            liveState = BodyScanLiveState()
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_body_scan_button"),
                        border = BorderStroke(1.dp, HudBorder)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restart 3s Calibration")
                    }
                }
            }
        }
    }
}

@Composable
private fun BodyReticleCanvas(
    liveState: BodyScanLiveState,
    scanCompleted: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "body_scan_beam")
    val beamProgress by transition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "body_beam_y"
    )

    Canvas(modifier = modifier) {
        val frameColor = when {
            scanCompleted -> QuestEmerald
            liveState.bodyAligned -> SystemCyan
            else -> RankGold
        }

        val left = size.width * 0.10f
        val right = size.width * 0.90f
        val top = size.height * 0.14f
        val bottom = size.height * 0.78f
        val bracketLen = size.width * 0.085f
        val strokePx = 6f

        // Sharp HUD corner brackets
        drawLine(frameColor, Offset(left, top), Offset(left + bracketLen, top), strokePx)
        drawLine(frameColor, Offset(left, top), Offset(left, top + bracketLen), strokePx)
        drawLine(frameColor, Offset(right, top), Offset(right - bracketLen, top), strokePx)
        drawLine(frameColor, Offset(right, top), Offset(right, top + bracketLen), strokePx)
        drawLine(frameColor, Offset(left, bottom), Offset(left + bracketLen, bottom), strokePx)
        drawLine(frameColor, Offset(left, bottom), Offset(left, bottom - bracketLen), strokePx)
        drawLine(frameColor, Offset(right, bottom), Offset(right - bracketLen, bottom), strokePx)
        drawLine(frameColor, Offset(right, bottom), Offset(right, bottom - bracketLen), strokePx)

        // Vertical spine reference line
        drawLine(
            color = frameColor.copy(alpha = 0.25f),
            start = Offset(size.width * 0.5f, top + 16f),
            end = Offset(size.width * 0.5f, bottom - 16f),
            strokeWidth = 2f
        )

        // Laser sweep
        val beamY = size.height * beamProgress
        drawLine(
            brush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.2f to frameColor.copy(alpha = 0.55f),
                0.5f to frameColor.copy(alpha = 0.95f),
                0.8f to frameColor.copy(alpha = 0.55f),
                1.0f to Color.Transparent
            ),
            start = Offset(left, beamY),
            end = Offset(right, beamY),
            strokeWidth = 4f
        )

        // Live skeleton wireframe
        val lms = liveState.landmarks
        if (lms.isNotEmpty()) {
            for ((startType, endType) in PoseSkeletonSpec.boneConnections) {
                val s = lms[startType] ?: continue
                val e = lms[endType] ?: continue
                if (s.likelihood < 0.42f || e.likelihood < 0.42f) continue
                val p1 = Offset(s.nx * size.width, s.ny * size.height)
                val p2 = Offset(e.nx * size.width, e.ny * size.height)
                drawLine(
                    color = frameColor.copy(alpha = 0.30f),
                    start = p1,
                    end = p2,
                    strokeWidth = 12f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = frameColor,
                    start = p1,
                    end = p2,
                    strokeWidth = 4.5f,
                    cap = StrokeCap.Round
                )
            }

            // Emphasize Shoulder & Hip measurement lines in Gold / Violet
            val ls = lms[PoseLandmark.LEFT_SHOULDER]
            val rs = lms[PoseLandmark.RIGHT_SHOULDER]
            if (ls != null && rs != null && ls.likelihood >= 0.45f && rs.likelihood >= 0.45f) {
                drawLine(
                    color = RankGold,
                    start = Offset(ls.nx * size.width, ls.ny * size.height),
                    end = Offset(rs.nx * size.width, rs.ny * size.height),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }
            val lh = lms[PoseLandmark.LEFT_HIP]
            val rh = lms[PoseLandmark.RIGHT_HIP]
            if (lh != null && rh != null && lh.likelihood >= 0.45f && rh.likelihood >= 0.45f) {
                drawLine(
                    color = MonarchViolet,
                    start = Offset(lh.nx * size.width, lh.ny * size.height),
                    end = Offset(rh.nx * size.width, rh.ny * size.height),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
