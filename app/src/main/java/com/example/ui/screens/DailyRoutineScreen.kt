package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BodyZone
import com.example.data.DailyRoutine
import com.example.data.RoutineCategory
import com.example.data.WorkoutLog
import com.example.pose.PoseExerciseType
import com.example.ui.components.LivePoseCameraOverlay
import com.example.ui.components.RankBadgePill
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.SystemHudPanel
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.RankGold
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated
import kotlinx.coroutines.delay

@Composable
fun DailyRoutineScreen(
    routines: List<DailyRoutine>,
    todayWorkouts: List<WorkoutLog>,
    todayDateKey: String,
    onAddRoutine: (
        title: String,
        scheduledTime: String,
        category: RoutineCategory,
        targetBodyZone: BodyZone?,
        xpReward: Long
    ) -> Unit,
    onCompleteRoutineToday: (
        routine: DailyRoutine,
        verifiedByLiveDrill: Boolean,
        proofNote: String?
    ) -> Unit,
    onNavigateToQuests: () -> Unit,
    onDeleteRoutine: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var routinePendingVerification by remember { mutableStateOf<DailyRoutine?>(null) }

    val activeRoutines = remember(routines) { routines.filter { it.active } }
    val completedCount = remember(activeRoutines, todayDateKey) {
        activeRoutines.count { it.lastCompletedDate == todayDateKey }
    }
    val compliancePct = if (activeRoutines.isEmpty()) 0 else (completedCount * 100) / activeRoutines.size
    val hasWorkoutToday = todayWorkouts.isNotEmpty()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SystemHudPanel(accentColor = QuestEmerald, elevated = true) {
                    SystemHeaderTag(
                        tag = "DAILY QUEST // LIFE SCHEDULE",
                        title = "Routine Compliance: $compliancePct%",
                        accentColor = QuestEmerald,
                        trailing = {
                            Button(
                                onClick = { showAddDialog = true },
                                modifier = Modifier.testTag("add_routine_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SystemCyan,
                                    contentColor = SystemObsidian
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add Routine", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Block", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (compliancePct / 100f).coerceIn(0.03f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = QuestEmerald,
                        trackColor = SystemObsidian
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "$completedCount of ${activeRoutines.size} scheduled habits completed today ($todayDateKey).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // ANTI-CHEAT EXERCISE PROOF STATUS BAR
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = if (hasWorkoutToday) QuestEmerald.copy(alpha = 0.12f) else RankGold.copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            if (hasWorkoutToday) QuestEmerald.copy(alpha = 0.5f) else RankGold.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (hasWorkoutToday) Icons.Default.VerifiedUser else Icons.Default.Lock,
                                    contentDescription = "Exercise Verification Status",
                                    tint = if (hasWorkoutToday) QuestEmerald else RankGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (hasWorkoutToday) {
                                        "${todayWorkouts.size} workout(s) logged today — Fitness routines verified!"
                                    } else {
                                        "Anti-Cheat Active: Fitness routines require a logged workout or 30s live drill."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasWorkoutToday) QuestEmerald else RankGold
                                )
                            }
                            if (!hasWorkoutToday) {
                                TextButton(onClick = onNavigateToQuests) {
                                    Text("Workout ->", style = MaterialTheme.typography.labelMedium, color = SystemCyan)
                                }
                            }
                        }
                    }
                }
            }

            if (routines.isEmpty()) {
                item {
                    SystemHudPanel(accentColor = SystemCyan) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = SystemCyan,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No Daily Life Schedule Blocks Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Add morning hydration, mobility, study/focus, nutrition, or evening recovery blocks to track verified daily compliance.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(routines, key = { it.id }) { routine ->
                    val isDoneToday = routine.lastCompletedDate == todayDateKey
                    val cat = RoutineCategory.fromRaw(routine.category)
                    val requiresExerciseProof =
                        cat == RoutineCategory.FITNESS || !routine.targetBodyZone.isNullOrBlank()
                    val isLockedByWorkout = requiresExerciseProof && !hasWorkoutToday && !isDoneToday
                    val accent = when {
                        isDoneToday -> QuestEmerald
                        isLockedByWorkout -> RankGold
                        else -> SystemCyan
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("routine_card_${routine.id}"),
                        shape = MaterialTheme.shapes.medium,
                        color = SystemPanelElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isDoneToday) QuestEmerald.copy(alpha = 0.65f) else if (isLockedByWorkout) RankGold.copy(alpha = 0.45f) else HudBorder
                        ),
                        onClick = {
                            if (!isDoneToday) {
                                routinePendingVerification = routine
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (!isDoneToday) {
                                        routinePendingVerification = routine
                                    }
                                },
                                modifier = Modifier.testTag("complete_routine_${routine.id}")
                            ) {
                                Icon(
                                    imageVector = when {
                                        isDoneToday -> Icons.Default.CheckCircle
                                        isLockedByWorkout -> Icons.Default.Lock
                                        else -> Icons.Default.RadioButtonUnchecked
                                    },
                                    contentDescription = if (isDoneToday) "Completed today" else "Verify & complete routine",
                                    tint = accent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = routine.scheduledTime,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SystemCyan
                                    )
                                    RankBadgePill(rankText = cat.label.uppercase(), color = MonarchViolet)
                                    if (routine.streakCount > 0L) {
                                        Text(
                                            text = "${routine.streakCount}d streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RankGold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = routine.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isDoneToday) QuestEmerald else MaterialTheme.colorScheme.onSurface
                                )
                                val proofStatusLabel = when {
                                    isDoneToday -> "Verified today"
                                    requiresExerciseProof && hasWorkoutToday -> "Workout proof ready"
                                    requiresExerciseProof -> "Tap for 30s live drill or workout"
                                    else -> "Hold 1.5s + proof note to check"
                                }
                                Text(
                                    text = "+${routine.xpReward} XP • $proofStatusLabel" +
                                        (routine.targetBodyZone?.let { " • ${BodyZone.fromRaw(it).label}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLockedByWorkout) RankGold else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteRoutine(routine.id) },
                                modifier = Modifier.testTag("delete_routine_${routine.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete routine",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val pending = routinePendingVerification
    if (pending != null) {
        val cat = RoutineCategory.fromRaw(pending.category)
        val requiresExerciseProof = cat == RoutineCategory.FITNESS || !pending.targetBodyZone.isNullOrBlank()
        if (requiresExerciseProof && !hasWorkoutToday) {
            FitnessDrillVerificationDialog(
                routine = pending,
                onDismiss = { routinePendingVerification = null },
                onGoToQuests = {
                    routinePendingVerification = null
                    onNavigateToQuests()
                },
                onDrillCompleted = { note ->
                    onCompleteRoutineToday(pending, true, note)
                    routinePendingVerification = null
                }
            )
        } else {
            HabitHoldVerificationDialog(
                routine = pending,
                linkedWorkoutTitle = if (requiresExerciseProof) todayWorkouts.firstOrNull()?.title else null,
                onDismiss = { routinePendingVerification = null },
                onVerified = { note ->
                    onCompleteRoutineToday(pending, false, note)
                    routinePendingVerification = null
                }
            )
        }
    }

    if (showAddDialog) {
        AddRoutineDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { title, time, cat, zone, xp ->
                onAddRoutine(title, time, cat, zone, xp)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun FitnessDrillVerificationDialog(
    routine: DailyRoutine,
    onDismiss: () -> Unit,
    onGoToQuests: () -> Unit,
    onDrillCompleted: (String) -> Unit
) {
    var drillStarted by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(30) }
    var repsTapped by remember { mutableIntStateOf(0) }
    var showCameraScanner by remember { mutableStateOf(false) }
    val targetReps = 10

    LaunchedEffect(drillStarted) {
        while (drillStarted && secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    val isReadyToClaim = drillStarted && secondsLeft == 0 && repsTapped >= targetReps

    if (showCameraScanner) {
        val defaultExercise = routine.targetBodyZone
            ?.let { PoseExerciseType.forBodyZone(BodyZone.fromRaw(it)) }
            ?: PoseExerciseType.SQUATS
        LivePoseCameraOverlay(
            questTitle = routine.title,
            initialExercise = defaultExercise,
            targetRepsGoal = targetReps,
            onClose = { showCameraScanner = false },
            onFinishWorkout = { repsDetected, _, exerciseType, formPct ->
                showCameraScanner = false
                if (repsDetected >= targetReps) {
                    onDrillCompleted(
                        "Camera Pose Verified: $repsDetected ${exerciseType.label} reps (${formPct}% form)"
                    )
                } else if (repsDetected > 0) {
                    repsTapped = (repsTapped + repsDetected).coerceAtLeast(repsDetected)
                    drillStarted = true
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemPanelElevated,
        title = {
            Text(
                text = "[ EXERCISE PROOF REQUIRED ]",
                style = MaterialTheme.typography.titleLarge,
                color = RankGold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "\"${routine.title}\" is a Fitness routine. You cannot manually check it off without exercise.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Option 1: Complete $targetReps reps on live Camera AI Pose Detection.\nOption 2: Log a workout in Quests or finish the 30s Live Drill below.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = { showCameraScanner = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("launch_routine_camera_pose_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MonarchViolet,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify $targetReps Reps with Camera AI", fontWeight = FontWeight.Bold)
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = SystemObsidian.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, if (isReadyToClaim) QuestEmerald else SystemCyan.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = SystemCyan)
                            Text(
                                text = String.format("00:%02d", secondsLeft),
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (secondsLeft == 0) QuestEmerald else SystemCyan
                            )
                            Text(
                                text = "Reps: $repsTapped / $targetReps",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (repsTapped >= targetReps) QuestEmerald else RankGold
                            )
                        }

                        if (!drillStarted) {
                            Button(
                                onClick = { drillStarted = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("start_live_drill_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SystemCyan,
                                    contentColor = SystemObsidian
                                )
                            ) {
                                Text("Start 30s Live Drill", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { repsTapped += 1 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tap_drill_rep_button"),
                                border = BorderStroke(1.dp, RankGold)
                            ) {
                                Text("Tap After Each Rep ($repsTapped/$targetReps)", color = RankGold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isReadyToClaim) {
                Button(
                    onClick = { onDrillCompleted("Verified 30s live drill ($repsTapped reps)") },
                    colors = ButtonDefaults.buttonColors(containerColor = QuestEmerald, contentColor = SystemObsidian),
                    modifier = Modifier.testTag("claim_drill_verified_button")
                ) {
                    Text("Claim Verified Clear", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onGoToQuests,
                    colors = ButtonDefaults.buttonColors(containerColor = MonarchViolet),
                    modifier = Modifier.testTag("drill_go_to_quests_button")
                ) {
                    Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Do Workout Quest")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun HabitHoldVerificationDialog(
    routine: DailyRoutine,
    linkedWorkoutTitle: String?,
    onDismiss: () -> Unit,
    onVerified: (String?) -> Unit
) {
    var proofNote by remember { mutableStateOf("") }
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding) {
        if (isHolding) {
            while (holdProgress < 1f) {
                delay(50L)
                holdProgress = (holdProgress + 0.035f).coerceAtMost(1f)
            }
            if (holdProgress >= 1f) {
                val note = proofNote.ifBlank { linkedWorkoutTitle?.let { "Backed by $it" } }
                onVerified(note)
            }
        } else {
            holdProgress = 0f
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemPanelElevated,
        title = {
            Text(
                text = if (linkedWorkoutTitle != null) "[ WORKOUT-LINKED VERIFY ]" else "[ HABIT PROOF CHECK-IN ]",
                style = MaterialTheme.typography.titleLarge,
                color = if (linkedWorkoutTitle != null) QuestEmerald else SystemCyan
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = routine.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (linkedWorkoutTitle != null) {
                    Text(
                        text = "Verified by today's workout: $linkedWorkoutTitle",
                        style = MaterialTheme.typography.labelMedium,
                        color = QuestEmerald
                    )
                } else {
                    Text(
                        text = "Add a brief proof note and press & hold for 1.5s to confirm honest completion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = proofNote,
                    onValueChange = { proofNote = it.take(60) },
                    label = { Text("Proof Note (e.g. 1L water / 8h sleep)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_proof_note_input")
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isHolding = true
                                    tryAwaitRelease()
                                    isHolding = false
                                }
                            )
                        }
                        .testTag("hold_to_verify_button"),
                    shape = RoundedCornerShape(10.dp),
                    color = SystemCyan.copy(alpha = 0.18f),
                    border = BorderStroke(1.5.dp, if (isHolding) QuestEmerald else SystemCyan)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LinearProgressIndicator(
                            progress = { holdProgress },
                            modifier = Modifier.fillMaxSize(),
                            color = QuestEmerald.copy(alpha = 0.35f),
                            trackColor = SystemObsidian.copy(alpha = 0.2f)
                        )
                        Text(
                            text = if (isHolding) {
                                "VERIFYING... ${(holdProgress * 100).toInt()}%"
                            } else {
                                "PRESS & HOLD (1.5s) TO VERIFY"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isHolding) QuestEmerald else SystemCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (linkedWorkoutTitle != null) {
                Button(
                    onClick = { onVerified(proofNote.ifBlank { "Backed by $linkedWorkoutTitle" }) },
                    colors = ButtonDefaults.buttonColors(containerColor = QuestEmerald, contentColor = SystemObsidian),
                    modifier = Modifier.testTag("confirm_workout_linked_routine")
                ) {
                    Text("Verify Now", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddRoutineDialog(
    onDismiss: () -> Unit,
    onAdd: (
        title: String,
        scheduledTime: String,
        category: RoutineCategory,
        targetBodyZone: BodyZone?,
        xpReward: Long
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("07:00") }
    var category by remember { mutableStateOf(RoutineCategory.FITNESS) }
    var selectedZone by remember { mutableStateOf<BodyZone?>(null) }
    var xpText by remember { mutableStateOf("60") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemPanelElevated,
        title = {
            Text("[ NEW DAILY ROUTINE ]", style = MaterialTheme.typography.titleLarge, color = SystemCyan)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Routine Title (e.g. Morning Mobility)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it.take(10) },
                        label = { Text("Time (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = xpText,
                        onValueChange = { xpText = it },
                        label = { Text("XP (5-500)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelSmall, color = MonarchViolet)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RoutineCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = cat == category,
                            onClick = { category = cat },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Optional Body Focus", style = MaterialTheme.typography.labelSmall, color = SystemCyan)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedZone == null,
                        onClick = { selectedZone = null },
                        label = { Text("None", style = MaterialTheme.typography.labelSmall) }
                    )
                    listOf(BodyZone.FULL_BODY, BodyZone.CARDIO, BodyZone.CORE, BodyZone.CHEST, BodyZone.LEGS).forEach { z ->
                        FilterChip(
                            selected = selectedZone == z,
                            onClick = { selectedZone = z },
                            label = { Text(z.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val xp = xpText.toLongOrNull()?.coerceIn(5L, 500L) ?: 60L
                    onAdd(
                        title.ifBlank { "Morning Awakening Habit" },
                        time.ifBlank { "07:00" },
                        category,
                        selectedZone,
                        xp
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SystemCyan, contentColor = SystemObsidian),
                modifier = Modifier.testTag("confirm_add_routine_button")
            ) {
                Text("Add to Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
