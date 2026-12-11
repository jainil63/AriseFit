package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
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
import com.example.data.WeekDaySlot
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
import com.example.ui.theme.RankGold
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
    todayDateKey: String = "",
    lastActiveDate: String? = null,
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
        aiAdjusted: Boolean,
        isFullDayExerciseComplete: Boolean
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

    val todaySlot = remember { WeekDaySlot.today() }
    val weeklyPlans = remember(profile) { WorkoutCatalog.weeklyPlanForProfile(profile) }
    val todayPlan = remember(weeklyPlans, todaySlot) {
        weeklyPlans.firstOrNull { it.day == todaySlot } ?: weeklyPlans.first()
    }
    var inspectedDay by remember { mutableStateOf(todaySlot) }
    val inspectedPlan = remember(weeklyPlans, inspectedDay) {
        weeklyPlans.firstOrNull { it.day == inspectedDay } ?: todayPlan
    }
    val isTodayFullStreakCleared = remember(workouts, todayDateKey, lastActiveDate, todayPlan.quest.title) {
        (todayDateKey.isNotBlank() && lastActiveDate == todayDateKey) ||
            workouts.any {
                it.dateKey == todayDateKey &&
                    (it.exercisesSummary?.contains("[FULL DAY CLEAR]") == true || it.title == todayPlan.quest.title)
            }
    }

    val currentActive = activeQuest
    LaunchedEffect(currentActive?.id, completedExerciseCount) {
        if (currentActive != null &&
            currentActive.exercises.isNotEmpty() &&
            completedExerciseCount >= currentActive.exercises.size &&
            cameraQuestTarget == null
        ) {
            val isTodayQuest = currentActive.id == todayPlan.quest.id
            val mins = (elapsedSeconds / 60).coerceAtLeast(1)
            onLogWorkout(
                currentActive.title,
                currentActive.bodyZone,
                currentActive.defaultRank,
                mins.toLong(),
                currentActive.estimatedVolumeKg,
                currentActive.defaultSets.toLong(),
                currentActive.defaultReps.toLong(),
                8L,
                (if (isTodayQuest) "[FULL DAY CLEAR] " else "") +
                    "Auto-Claimed after all ${currentActive.exercises.size} exercises verified",
                false,
                isTodayQuest
            )
            isTimerRunning = false
            activeQuest = null
            elapsedSeconds = 0
            completedExerciseCount = 0
        }
    }

    val filteredTemplates = remember(selectedZone) {
        WorkoutCatalog.templates.filter { it.bodyZone == selectedZone } +
            WorkoutCatalog.templates.filter { it.bodyZone == BodyZone.FULL_BODY && selectedZone != BodyZone.FULL_BODY }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val useTwoColumns = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 980.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. 7-DAY WEEKLY TRAINING PLAN
            item {
                val pQuest = inspectedPlan.quest
                val isViewingToday = inspectedDay == todaySlot
                val pColor = if (isViewingToday && isTodayFullStreakCleared) QuestEmerald else RankGold
                SystemHudPanel(accentColor = pColor, elevated = true) {
                    SystemHeaderTag(
                        tag = "WEEKLY PLAN • ${inspectedPlan.day.fullName.uppercase()}",
                        title = pQuest.title,
                        accentColor = pColor,
                        trailing = {
                            RankBadgePill(
                                rankText = if (isViewingToday && isTodayFullStreakCleared) "Streak ✓" else pQuest.defaultRank.label,
                                color = pColor
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        weeklyPlans.forEach { dayPlan ->
                            val isSelectedDay = dayPlan.day == inspectedDay
                            val isToday = dayPlan.day == todaySlot
                            val chipLabel = when {
                                isToday && isTodayFullStreakCleared -> "${dayPlan.day.shortLabel} ✓"
                                isToday -> "${dayPlan.day.shortLabel} (Today)"
                                else -> dayPlan.day.shortLabel
                            }
                            FilterChip(
                                selected = isSelectedDay,
                                onClick = { inspectedDay = dayPlan.day },
                                modifier = Modifier.testTag("week_day_${dayPlan.day.name.lowercase()}"),
                                label = {
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (isToday) RankGold.copy(alpha = 0.25f) else SystemCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = if (isToday) RankGold else SystemCyan
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${inspectedPlan.focusTitle} • ${pQuest.defaultDurationMin} min • ${pQuest.exercises.size} exercises",
                        style = MaterialTheme.typography.labelMedium,
                        color = SystemCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isViewingToday) {
                            if (isTodayFullStreakCleared) {
                                "Today's plan is complete! Your Day Streak has been updated."
                            } else {
                                "Finish all ${pQuest.exercises.size} exercises via Camera Scan to automatically earn XP and unlock today's Day Streak."
                            }
                        } else {
                            "${inspectedPlan.coachingTip} (Scheduled for ${inspectedPlan.day.fullName}.)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isViewingToday && isTodayFullStreakCleared) QuestEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    pQuest.exercises.forEachIndexed { idx, ex ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            shape = RoundedCornerShape(6.dp),
                            color = SystemObsidian.copy(alpha = 0.62f)
                        ) {
                            Text(
                                text = "0${idx + 1}  $ex",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            activeQuest = pQuest
                            elapsedSeconds = 0
                            completedExerciseCount = 0
                            isTimerRunning = true
                            cameraQuestTarget = pQuest
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_camera_scan_personalized_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SystemCyan,
                            contentColor = SystemObsidian
                        )
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isViewingToday) "Start Today's Workout (Camera Scan)" else "Preview ${inspectedPlan.day.shortLabel} with Camera",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val pIsActive = activeQuest?.id == pQuest.id
                    val pAllDone = pIsActive && completedExerciseCount >= pQuest.exercises.size
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("locked_quick_complete_personalized"),
                        shape = RoundedCornerShape(6.dp),
                        color = if (pAllDone || (isViewingToday && isTodayFullStreakCleared)) {
                            QuestEmerald.copy(alpha = 0.14f)
                        } else {
                            SystemObsidian.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (pAllDone || (isViewingToday && isTodayFullStreakCleared)) QuestEmerald.copy(alpha = 0.55f) else HudBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (pAllDone || (isViewingToday && isTodayFullStreakCleared)) Icons.Default.AutoAwesome else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (pAllDone || (isViewingToday && isTodayFullStreakCleared)) QuestEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isViewingToday && isTodayFullStreakCleared -> "Today's XP & Day Streak Claimed ✓"
                                    pAllDone -> "Auto-claiming XP..."
                                    else -> "Auto-XP unlocks automatically after all ${pQuest.exercises.size} exercises"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pAllDone || (isViewingToday && isTodayFullStreakCleared)) QuestEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2. ACTIVE QUEST PROGRESS (SHOWN WHEN STARTED)
            val quest = activeQuest
            if (quest != null) {
                item {
                    val diffColor = difficultyColor(quest.defaultRank)
                    SystemHudPanel(accentColor = QuestEmerald, elevated = true) {
                        SystemHeaderTag(
                            tag = "IN PROGRESS",
                            title = quest.title,
                            accentColor = QuestEmerald,
                            trailing = {
                                RankBadgePill(rankText = "$completedExerciseCount/${quest.exercises.size} Done", color = diffColor)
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
                                text = "Tap an exercise to resume Camera Scan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        quest.exercises.forEachIndexed { idx, ex ->
                            val done = idx < completedExerciseCount
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                shape = RoundedCornerShape(6.dp),
                                color = if (done) QuestEmerald.copy(alpha = 0.16f) else SystemObsidian.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, if (done) QuestEmerald else HudBorder),
                                onClick = {
                                    if (!done) {
                                        cameraQuestTarget = quest
                                    }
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
                                        color = if (done) QuestEmerald else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (done) {
                                        Icon(Icons.Default.Check, contentDescription = "Verified", tint = QuestEmerald, modifier = Modifier.size(18.dp))
                                    } else {
                                        Icon(Icons.Default.Videocam, contentDescription = "Scan exercise", tint = SystemCyan, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { isTimerRunning = !isTimerRunning },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(0.75f)
                                    .height(48.dp)
                            ) {
                                Text(if (isTimerRunning) "Pause" else "Resume")
                            }
                            Button(
                                onClick = { cameraQuestTarget = quest },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1.45f)
                                    .height(48.dp)
                                    .testTag("active_quest_camera_pose_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SystemCyan,
                                    contentColor = SystemObsidian
                                )
                            ) {
                                Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Resume Camera", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 3. FILTER EXTRA BODY-ZONE WORKOUTS
            item {
                SystemHudPanel(accentColor = SystemCyan, elevated = false) {
                    SystemHeaderTag(
                        tag = "BONUS WORKOUTS",
                        title = "Browse by Body Focus",
                        accentColor = SystemCyan,
                        trailing = {
                            OutlinedButton(
                                onClick = { showCustomDialog = true },
                                modifier = Modifier.testTag("custom_workout_button"),
                                border = BorderStroke(1.dp, MonarchViolet)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Custom Workout", tint = MonarchViolet, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Log Custom", style = MaterialTheme.typography.labelMedium, color = MonarchViolet)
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

            // 4. RESPONSIVE QUEST CARDS (2-COL ON TABLETS, 1-COL ON PHONES)
            if (useTwoColumns) {
                val rows = filteredTemplates.chunked(2)
                items(rows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        pair.forEach { template ->
                            Box(modifier = Modifier.weight(1f)) {
                                QuestTemplateCard(
                                    template = template,
                                    onStartCameraQuest = {
                                        activeQuest = template
                                        elapsedSeconds = 0
                                        completedExerciseCount = 0
                                        isTimerRunning = true
                                        cameraQuestTarget = template
                                    }
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filteredTemplates, key = { it.id }) { template ->
                    QuestTemplateCard(
                        template = template,
                        onStartCameraQuest = {
                            activeQuest = template
                            elapsedSeconds = 0
                            completedExerciseCount = 0
                            isTimerRunning = true
                            cameraQuestTarget = template
                        }
                    )
                }
            }

            // 5. RECENT WORKOUT LOGS
            item {
                SystemHudPanel(accentColor = MonarchViolet) {
                    SystemHeaderTag(
                        tag = "HISTORY",
                        title = "Recent Workouts (${workouts.size})",
                        accentColor = MonarchViolet
                    )
                    Spacer(modifier = Modifier.height(10.dp))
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
                                text = "No workouts logged yet. Tap Start Workout above to begin!",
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
                                                text = "${BodyZone.fromRaw(log.bodyZone).label} • ${log.durationMinutes} min • ${log.dateKey}",
                                                style = MaterialTheme.typography.bodySmall,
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
                onLogWorkout(title, zone, diff, mins, vol, sets, reps, rpe, notes, false, false)
                showCustomDialog = false
            }
        )
    }

    val camTarget = cameraQuestTarget
    if (camTarget != null) {
        val currentCompleted = if (activeQuest?.id == camTarget.id) completedExerciseCount else 0
        val repsEach = (camTarget.defaultReps / camTarget.exercises.size.coerceAtLeast(1)).coerceIn(5, 8)
        val isTodayFullQuest = camTarget.id == todayPlan.quest.id
        LivePoseCameraOverlay(
            questTitle = camTarget.title,
            initialExercise = PoseExerciseType.forBodyZone(camTarget.bodyZone),
            exercises = camTarget.exercises,
            initialCompletedExercises = currentCompleted,
            repsPerExercise = repsEach,
            onPartialExit = { completedExercises, _, trackedSeconds ->
                activeQuest = camTarget
                completedExerciseCount = completedExercises
                elapsedSeconds += trackedSeconds
                isTimerRunning = true
                cameraQuestTarget = null
            },
            onAutoClaimWorkout = { repsDetected, trackedSeconds, exerciseType, formAccuracyPct ->
                val totalSeconds = trackedSeconds + elapsedSeconds
                val mins = ((totalSeconds + 59) / 60).coerceAtLeast(1).toLong()
                val loggedReps = if (repsDetected > 0) repsDetected.toLong() else camTarget.defaultReps.toLong()
                val loggedSets = camTarget.exercises.size.coerceAtLeast(1).toLong()
                val loggedVol = if (repsDetected > 0) (repsDetected * 14.0) else camTarget.estimatedVolumeKg
                val fullDayTag = if (isTodayFullQuest) "[FULL DAY CLEAR] " else ""
                onLogWorkout(
                    camTarget.title,
                    camTarget.bodyZone,
                    camTarget.defaultRank,
                    mins,
                    loggedVol,
                    loggedSets,
                    loggedReps,
                    8L,
                    "${fullDayTag}Camera Pose Auto-Claim (${exerciseType.label}): $repsDetected reps across ${camTarget.exercises.size} exercises • Form ${formAccuracyPct}%",
                    false,
                    isTodayFullQuest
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

@Composable
private fun QuestTemplateCard(
    template: WorkoutQuestTemplate,
    onStartCameraQuest: () -> Unit
) {
    val diffColor = difficultyColor(template.defaultRank)
    SystemHudPanel(accentColor = diffColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = template.bodyZone.label.uppercase(),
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
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${template.defaultDurationMin} min • ${template.defaultSets} sets • ${template.exercises.size} exercises • Auto-XP",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        template.exercises.forEach { ex ->
            Text(
                text = "• $ex",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 1.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onStartCameraQuest,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("start_camera_scan_${template.id}"),
            colors = ButtonDefaults.buttonColors(
                containerColor = SystemCyan,
                contentColor = SystemObsidian
            )
        ) {
            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Start Workout • Camera Scan", fontWeight = FontWeight.Bold)
        }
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
            Text("Log Custom Workout", style = MaterialTheme.typography.titleLarge, color = SystemCyan)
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
                    Text("Difficulty Rank", style = MaterialTheme.typography.labelSmall, color = MonarchViolet)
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
                            label = { Text("Volume (kg)") },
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
                    Text("Effort (RPE): ${rpe.roundToInt()}/10", style = MaterialTheme.typography.labelSmall)
                    Slider(value = rpe, onValueChange = { rpe = it }, valueRange = 1f..10f)
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(300) },
                        label = { Text("Notes (optional)") },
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
                Text("Save Workout")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
