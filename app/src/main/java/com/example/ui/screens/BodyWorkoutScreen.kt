package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BodyZone
import com.example.data.RankDifficulty
import com.example.data.WorkoutCatalog
import com.example.data.WorkoutLog
import com.example.data.WorkoutQuestTemplate
import com.example.pose.PoseExerciseType
import com.example.ui.components.LivePoseCameraOverlay
import com.example.ui.components.RankBadgePill
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.SystemHudPanel
import com.example.ui.components.difficultyColor
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BodyWorkoutScreen(
    profile: com.example.data.UserProfile,
    workouts: List<WorkoutLog>,
    preferredZones: List<String>,
    onLogWorkout: (
        title: String,
        bodyZone: BodyZone,
        rankDifficulty: RankDifficulty,
        durationMinutes: Long,
        totalVolumeKg: Double,
        setsCompleted: Long,
        repsCompleted: Long,
        rpe: Long,
        exercisesSummary: String?,
        aiAdjusted: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedZone by remember {
        mutableStateOf(
            preferredZones.firstOrNull()?.let { BodyZone.fromRaw(it) } ?: BodyZone.CHEST
        )
    }
    var activeQuest by remember { mutableStateOf<WorkoutQuestTemplate?>(null) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var isTimerRunning by remember { mutableStateOf(false) }
    var completedExerciseCount by remember { mutableIntStateOf(0) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var cameraQuestTarget by remember { mutableStateOf<WorkoutQuestTemplate?>(null) }

    LaunchedEffect(isTimerRunning) {
        while (isTimerRunning) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    val personalizedRec = remember(profile, selectedZone) {
        WorkoutCatalog.recommendForProfile(profile, selectedZone)
    }

    val filteredTemplates = remember(selectedZone) {
        WorkoutCatalog.templates.filter { it.bodyZone == selectedZone } +
            WorkoutCatalog.templates.filter { it.bodyZone == BodyZone.FULL_BODY && selectedZone != BodyZone.FULL_BODY }
    }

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
            // 1. BODY ZONE SELECTOR
            item {
                SystemHudPanel(accentColor = SystemCyan, elevated = true) {
                    SystemHeaderTag(
                        tag = "DUNGEON GATE SELECTION",
                        title = "Select Target Body Zone",
                        accentColor = SystemCyan,
                        trailing = {
                            OutlinedButton(
                                onClick = { showCustomDialog = true },
                                modifier = Modifier.testTag("custom_workout_button"),
                                border = BorderStroke(1.dp, MonarchViolet)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Custom Quest", tint = MonarchViolet, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Custom", style = MaterialTheme.typography.labelMedium, color = MonarchViolet)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BodyZone.entries.forEach { zone ->
                            val isSelected = zone == selectedZone
                            val isPreferred = preferredZones.contains(zone.name)
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedZone = zone },
                                modifier = Modifier.testTag("body_zone_${zone.name.lowercase()}"),
                                label = {
                                    Text(
                                        text = if (isPreferred) "${zone.label} ★" else zone.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SystemCyan.copy(alpha = 0.25f),
                                    selectedLabelColor = SystemCyan
                                )
                            )
                        }
                    }
                }
            }

            // 1B. SYSTEM PERSONALIZED WORKOUT (BODY TYPE + HEIGHT + WEIGHT + AGE)
            item {
                val pQuest = personalizedRec.quest
                val pColor = difficultyColor(pQuest.defaultRank)
                SystemHudPanel(accentColor = com.example.ui.theme.RankGold, elevated = true) {
                    SystemHeaderTag(
                        tag = "PRESCRIBED FOR YOUR BUILD",
                        title = pQuest.title,
                        accentColor = com.example.ui.theme.RankGold,
                        trailing = {
                            RankBadgePill(rankText = pQuest.defaultRank.label, color = pColor)
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = personalizedRec.headlineTag,
                        style = MaterialTheme.typography.labelMedium,
                        color = SystemCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = personalizedRec.biometricRationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = QuestEmerald
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${pQuest.defaultDurationMin} min • ${pQuest.defaultSets} sets • ${pQuest.defaultReps} reps • ${personalizedRec.intensityNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    pQuest.exercises.forEach { ex ->
                        Text(
                            text = "• $ex",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                activeQuest = pQuest
                                elapsedSeconds = 0
                                completedExerciseCount = 0
                                isTimerRunning = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_personalized_quest_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = com.example.ui.theme.RankGold,
                                contentColor = SystemObsidian
                            )
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Start Build", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { cameraQuestTarget = pQuest },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("camera_personalized_quest_button"),
                            border = BorderStroke(1.dp, SystemCyan)
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, tint = SystemCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Camera AI", color = SystemCyan)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onLogWorkout(
                                pQuest.title,
                                pQuest.bodyZone,
                                pQuest.defaultRank,
                                pQuest.defaultDurationMin.toLong(),
                                pQuest.estimatedVolumeKg,
                                pQuest.defaultSets.toLong(),
                                pQuest.defaultReps.toLong(),
                                personalizedRec.targetRpe,
                                pQuest.exercises.joinToString("; "),
                                false
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_log_personalized_button"),
                        border = BorderStroke(1.dp, QuestEmerald)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = QuestEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Quick Complete", color = QuestEmerald)
                    }
                }
            }

            // 2. ACTIVE QUEST LIVE TIMER & EXECUTION
            val quest = activeQuest
            if (quest != null) {
                item {
                    val diffColor = difficultyColor(quest.defaultRank)
                    SystemHudPanel(accentColor = QuestEmerald, elevated = true) {
                        SystemHeaderTag(
                            tag = "ACTIVE QUEST IN PROGRESS",
                            title = quest.title,
                            accentColor = QuestEmerald,
                            trailing = {
                                RankBadgePill(rankText = quest.defaultRank.label, color = diffColor)
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = "Workout Timer", tint = SystemCyan)
                            val mins = elapsedSeconds / 60
                            val secs = elapsedSeconds % 60
                            Text(
                                text = String.format("%02d:%02d", mins, secs),
                                style = MaterialTheme.typography.headlineMedium,
                                color = SystemCyan
                            )
                            Text(
                                text = "Sets Progress: $completedExerciseCount / ${quest.exercises.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = QuestEmerald
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        quest.exercises.forEachIndexed { idx, ex ->
                            val done = idx < completedExerciseCount
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = if (done) QuestEmerald.copy(alpha = 0.16f) else SystemObsidian.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, if (done) QuestEmerald else HudBorder),
                                onClick = {
                                    completedExerciseCount = if (done) idx else idx + 1
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = ex,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (done) QuestEmerald else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (done) {
                                        Icon(Icons.Default.Check, contentDescription = "Completed", tint = QuestEmerald, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { cameraQuestTarget = quest },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("active_quest_camera_pose_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SystemCyan,
                                contentColor = SystemObsidian
                            )
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Track Live Reps with Camera AI", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { isTimerRunning = !isTimerRunning },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isTimerRunning) "Pause" else "Resume")
                            }
                            Button(
                                onClick = {
                                    val mins = (elapsedSeconds / 60).coerceAtLeast(quest.defaultDurationMin / 2).coerceAtLeast(1)
                                    onLogWorkout(
                                        quest.title,
                                        quest.bodyZone,
                                        quest.defaultRank,
                                        mins.toLong(),
                                        quest.estimatedVolumeKg,
                                        quest.defaultSets.toLong(),
                                        quest.defaultReps.toLong(),
                                        8L,
                                        quest.exercises.joinToString("; "),
                                        false
                                    )
                                    isTimerRunning = false
                                    activeQuest = null
                                    elapsedSeconds = 0
                                    completedExerciseCount = 0
                                },
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("complete_active_quest_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = QuestEmerald,
                                    contentColor = SystemObsidian
                                )
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clear Quest & Claim XP", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 3. RECOMMENDED QUESTS FOR BODY ZONE
            items(filteredTemplates, key = { it.id }) { template ->
                val diffColor = difficultyColor(template.defaultRank)
                SystemHudPanel(accentColor = diffColor) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${template.bodyZone.label.uppercase()} // ${template.bodyZone.statTag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SystemCyan
                            )
                            Text(
                                text = template.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        RankBadgePill(rankText = template.defaultRank.label, color = diffColor)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${template.defaultDurationMin} min • ${template.defaultSets} sets • ${template.defaultReps} reps • ${template.estimatedVolumeKg.toInt()} kg est.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    template.exercises.forEach { ex ->
                        Text(
                            text = "• $ex",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                activeQuest = template
                                elapsedSeconds = 0
                                completedExerciseCount = 0
                                isTimerRunning = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_quest_${template.id}"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SystemCyan,
                                contentColor = SystemObsidian
                            )
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Start")
                        }
                        OutlinedButton(
                            onClick = { cameraQuestTarget = template },
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("camera_quest_${template.id}"),
                            border = BorderStroke(1.dp, MonarchViolet)
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, tint = MonarchViolet, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Camera AI", color = MonarchViolet)
                        }
                        OutlinedButton(
                            onClick = {
                                onLogWorkout(
                                    template.title,
                                    template.bodyZone,
                                    template.defaultRank,
                                    template.defaultDurationMin.toLong(),
                                    template.estimatedVolumeKg,
                                    template.defaultSets.toLong(),
                                    template.defaultReps.toLong(),
                                    7L,
                                    template.exercises.joinToString("; "),
                                    false
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_log_${template.id}"),
                            border = BorderStroke(1.dp, QuestEmerald)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = QuestEmerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Log", color = QuestEmerald)
                        }
                    }
                }
            }

            // 4. RECENT WORKOUT LOGS
            item {
                SystemHudPanel(accentColor = MonarchViolet) {
                    SystemHeaderTag(
                        tag = "CHRONICLE",
                        title = "Recent Workout Logs (${workouts.size})",
                        accentColor = MonarchViolet
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (workouts.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.FitnessCenter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "No body quests logged yet. Start or Quick Log a quest above!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            workouts.take(8).forEach { log ->
                                val diff = RankDifficulty.fromRaw(log.rankDifficulty)
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    color = SystemPanelElevated,
                                    border = BorderStroke(1.dp, HudBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = log.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${BodyZone.fromRaw(log.bodyZone).label} • ${log.durationMinutes}m • RPE ${log.rpe} • ${log.dateKey}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            RankBadgePill(rankText = diff.label, color = difficultyColor(diff))
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "+${log.xpEarned} XP",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = QuestEmerald
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        CustomWorkoutDialog(
            initialZone = selectedZone,
            onDismiss = { showCustomDialog = false },
            onConfirm = { title, zone, diff, mins, sets, reps, vol, rpe, notes ->
                onLogWorkout(title, zone, diff, mins, vol, sets, reps, rpe, notes, false)
                showCustomDialog = false
            }
        )
    }

    val camTarget = cameraQuestTarget
    if (camTarget != null) {
        LivePoseCameraOverlay(
            questTitle = camTarget.title,
            initialExercise = PoseExerciseType.forBodyZone(camTarget.bodyZone),
            targetRepsGoal = camTarget.defaultReps.coerceAtMost(20),
            onClose = { cameraQuestTarget = null },
            onFinishWorkout = { repsDetected, trackedSeconds, exerciseType, formAccuracyPct ->
                val totalSeconds = trackedSeconds + elapsedSeconds
                val mins = ((totalSeconds + 59) / 60).coerceAtLeast(1).toLong()
                val loggedReps = if (repsDetected > 0) repsDetected.toLong() else camTarget.defaultReps.toLong()
                val loggedSets = ((repsDetected / 10).coerceAtLeast(1)).toLong()
                val loggedVol = if (repsDetected > 0) (repsDetected * 14.0) else camTarget.estimatedVolumeKg
                onLogWorkout(
                    camTarget.title,
                    camTarget.bodyZone,
                    camTarget.defaultRank,
                    mins,
                    loggedVol,
                    loggedSets,
                    loggedReps,
                    8L,
                    "Camera Pose Verified (${exerciseType.label}): $repsDetected reps • Form ${formAccuracyPct}%",
                    false
                )
                isTimerRunning = false
                activeQuest = null
                elapsedSeconds = 0
                completedExerciseCount = 0
                cameraQuestTarget = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomWorkoutDialog(
    initialZone: BodyZone,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        zone: BodyZone,
        diff: RankDifficulty,
        mins: Long,
        sets: Long,
        reps: Long,
        vol: Double,
        rpe: Long,
        notes: String?
    ) -> Unit
) {
    var title by remember { mutableStateOf("${initialZone.label} Custom Session") }
    var zone by remember { mutableStateOf(initialZone) }
    var diff by remember { mutableStateOf(RankDifficulty.B) }
    var duration by remember { mutableStateOf("40") }
    var sets by remember { mutableStateOf("14") }
    var reps by remember { mutableStateOf("120") }
    var volume by remember { mutableStateOf("3200") }
    var rpe by remember { mutableFloatStateOf(7f) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemPanelElevated,
        title = {
            Text("[ LOG CUSTOM QUEST ]", style = MaterialTheme.typography.titleLarge, color = SystemCyan)
        },
        text = {
            LazyColumn(
                modifier = Modifier.height(400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Workout Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Body Zone", style = MaterialTheme.typography.labelSmall, color = SystemCyan)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BodyZone.entries.forEach { z ->
                            FilterChip(
                                selected = z == zone,
                                onClick = { zone = z },
                                label = { Text(z.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                item {
                    Text("Quest Rank", style = MaterialTheme.typography.labelSmall, color = MonarchViolet)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RankDifficulty.entries.forEach { r ->
                            FilterChip(
                                selected = r == diff,
                                onClick = { diff = r },
                                label = { Text(r.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = duration,
                            onValueChange = { duration = it },
                            label = { Text("Minutes") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = volume,
                            onValueChange = { volume = it },
                            label = { Text("Vol (kg)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sets,
                            onValueChange = { sets = it },
                            label = { Text("Sets") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = reps,
                            onValueChange = { reps = it },
                            label = { Text("Reps") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Text("Effort RPE: ${rpe.roundToInt()}/10", style = MaterialTheme.typography.labelSmall)
                    Slider(value = rpe, onValueChange = { rpe = it }, valueRange = 1f..10f)
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(300) },
                        label = { Text("Exercises / Notes (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        title,
                        zone,
                        diff,
                        duration.toLongOrNull()?.coerceIn(1L, 600L) ?: 30L,
                        sets.toLongOrNull()?.coerceIn(1L, 100L) ?: 10L,
                        reps.toLongOrNull()?.coerceIn(1L, 2000L) ?: 100L,
                        volume.toDoubleOrNull()?.coerceIn(0.0, 200000.0) ?: 1000.0,
                        rpe.roundToInt().toLong(),
                        notes.ifBlank { null }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SystemCyan, contentColor = SystemObsidian)
            ) {
                Text("Log Quest")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
