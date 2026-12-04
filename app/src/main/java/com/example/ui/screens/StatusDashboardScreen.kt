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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BodyType
import com.example.data.BodyZone
import com.example.data.FitnessGoal
import com.example.data.HunterProfile
import com.example.data.HunterRankTier
import com.example.data.UserProfile
import com.example.data.WorkoutCatalog
import com.example.ui.DashboardBundle
import com.example.ui.components.BodyZoneAnalyticsPanel
import com.example.ui.components.HudStatBar
import com.example.ui.components.InteractiveActivityHeatmap
import com.example.ui.components.RankBadgePill
import com.example.ui.components.ReadinessBadgeRow
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.SystemHudPanel
import com.example.ui.components.rankColor
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.RankGold
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatusDashboardScreen(
    bundle: DashboardBundle,
    selectedHeatmapDate: String,
    todayDateKey: String,
    onSelectHeatmapDate: (String) -> Unit,
    onNavigateToQuests: () -> Unit,
    onSaveBiometrics: (
        displayName: String,
        goal: FitnessGoal,
        targetZones: List<BodyZone>,
        bodyType: BodyType,
        heightCm: Double,
        age: Long,
        rhr: Long,
        hrv: Long,
        sleepHours: Double,
        fatigue: Long,
        weightKg: Double,
        steps: Long,
        soreness: Long
    ) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = bundle.profile ?: UserProfile()
    val hunter = bundle.hunter ?: HunterProfile(hunterName = profile.displayName)
    val rankTier = HunterRankTier.fromRaw(hunter.rankTier)
    val rankClr = rankColor(rankTier)
    val readiness = profile.computeReadinessScore()
    val bodyType = BodyType.fromRaw(profile.bodyType)
    val bmiText = String.format(Locale.US, "%.1f", profile.computeBmi())
    val recommendedPlan = remember(profile) { WorkoutCatalog.recommendForProfile(profile) }

    val xpIntoLevel = (hunter.totalXp % 350L).toFloat()
    val levelProgress = (xpIntoLevel / 350f).coerceIn(0.05f, 1f)

    val activeRoutines = bundle.routines.filter { it.active }
    val completedToday = activeRoutines.count { it.lastCompletedDate == todayDateKey }
    val todayCompliance = if (activeRoutines.isEmpty()) 0 else (completedToday * 100) / activeRoutines.size

    var showBiometricEditor by remember { mutableStateOf(false) }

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
            // 1. STATUS WINDOW HEADER
            item {
                SystemHudPanel(accentColor = rankClr, elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "[ STATUS WINDOW ]",
                                style = MaterialTheme.typography.labelMedium,
                                color = SystemCyan
                            )
                            Text(
                                text = hunter.hunterName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RankBadgePill(rankText = rankTier.displayTitle, color = rankClr)
                                Text(
                                    text = "LV. ${hunter.level}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RankGold
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(id = R.string.sign_out),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "TOTAL XP: ${hunter.totalXp}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SystemCyan
                        )
                        Text(
                            text = "${xpIntoLevel.toInt()} / 350 TO LV.${hunter.level + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { levelProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = rankClr,
                        trackColor = SystemObsidian
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Core KPI Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusKpiChip(
                            label = if (hunter.streakDays >= 1L) "Streak Active" else "Day 1 Goal",
                            value = if (hunter.streakDays >= 1L) "${hunter.streakDays}d" else "0d",
                            icon = Icons.Default.LocalFireDepartment,
                            color = if (hunter.streakDays >= 1L) RankGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        StatusKpiChip(
                            label = "Compliance",
                            value = "$todayCompliance%",
                            icon = Icons.Default.Timeline,
                            color = QuestEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        StatusKpiChip(
                            label = "Workouts",
                            value = "${bundle.workouts.size}",
                            icon = Icons.Default.Favorite,
                            color = SystemCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (hunter.streakDays == 0L) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = RankGold.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, RankGold.copy(alpha = 0.45f)),
                            onClick = onNavigateToQuests
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Complete 1 workout to unlock Day 1 Streak!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RankGold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "START ->",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SystemCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = QuestEmerald.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, QuestEmerald.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "[ SYSTEM STREAK ] Day ${hunter.streakDays} Streak Complete — Keep momentum alive!",
                                style = MaterialTheme.typography.labelMedium,
                                color = QuestEmerald,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // 2. BODY PROFILE & PERSONALIZED EXERCISE PRESCRIPTION
            item {
                SystemHudPanel(accentColor = RankGold) {
                    SystemHeaderTag(
                        tag = "BODY PROFILE // ${bodyType.label.uppercase()}",
                        title = "Suggested Exercises for Your Build",
                        accentColor = RankGold,
                        trailing = {
                            RankBadgePill(rankText = "BMI $bmiText", color = SystemCyan)
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${profile.heightCm.roundToInt()} cm • ${profile.bodyWeightKg.roundToInt()} kg • Age ${profile.age} • ${bodyType.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SystemCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = recommendedPlan.biometricRationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    recommendedPlan.quest.exercises.take(4).forEach { ex ->
                        Text(
                            text = "• $ex",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onNavigateToQuests,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_start_recommended_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = QuestEmerald,
                            contentColor = SystemObsidian
                        )
                    ) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Train Personalized Quests", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 3. BIOMETRIC TELEMETRY & READINESS
            item {
                SystemHudPanel(accentColor = QuestEmerald) {
                    SystemHeaderTag(
                        tag = "BIOMETRIC TELEMETRY",
                        title = "Body Readiness & Goal",
                        accentColor = QuestEmerald,
                        trailing = {
                            OutlinedButton(
                                onClick = { showBiometricEditor = true },
                                modifier = Modifier.testTag("edit_biometrics_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, SystemCyan)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Calibrate Biometrics",
                                    tint = SystemCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Calibrate", style = MaterialTheme.typography.labelMedium, color = SystemCyan)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ReadinessBadgeRow(readinessScore = readiness)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BiometricTile("RHR", "${profile.restingHeartRate} bpm", SystemCyan, Modifier.weight(1f))
                        BiometricTile("HRV", "${profile.hrvMs} ms", QuestEmerald, Modifier.weight(1f))
                        BiometricTile("Sleep", "${profile.sleepHours}h", MonarchViolet, Modifier.weight(1f))
                        BiometricTile("Fatigue", "${profile.fatiguePercent}%", PenaltyCrimson, Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Goal: ${FitnessGoal.fromRaw(profile.fitnessGoal).label} • Steps: ${profile.dailySteps} • Soreness: ${profile.sorenessLevel}/10",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. INTERACTIVE ACTIVITY HEAT MAP
            item {
                InteractiveActivityHeatmap(
                    dailyLogs = bundle.dailyLogs,
                    selectedDateKey = selectedHeatmapDate,
                    onSelectDate = onSelectHeatmapDate
                )
            }

            // 5. HUNTER ATTRIBUTE BARS (STR / AGI / VIT / END / DIS)
            item {
                SystemHudPanel(accentColor = SystemCyan) {
                    SystemHeaderTag(
                        tag = "PLAYER ATTRIBUTES",
                        title = "System Parameter Matrix",
                        accentColor = SystemCyan
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HudStatBar("STR // Upper Body Power", hunter.strStat, 100L, PenaltyCrimson)
                        HudStatBar("AGI // Speed & Conditioning", hunter.agiStat, 100L, SystemCyan)
                        HudStatBar("VIT // Core & Recovery", hunter.vitStat, 100L, QuestEmerald)
                        HudStatBar("END // Lower Body Stamina", hunter.endStat, 100L, RankGold)
                        HudStatBar("DIS // Routine Compliance", hunter.disStat, 100L, MonarchViolet)
                    }
                }
            }

            // 6. BODY-ZONE ANALYTICS
            item {
                BodyZoneAnalyticsPanel(workouts = bundle.workouts)
            }
        }
    }

    if (showBiometricEditor) {
        BiometricsCalibrationDialog(
            profile = profile,
            onDismiss = { showBiometricEditor = false },
            onSave = { name, goal, zones, bodyTypeSel, heightCmSel, ageSel, rhr, hrv, sleep, fatigue, weight, steps, soreness ->
                onSaveBiometrics(
                    name,
                    goal,
                    zones,
                    bodyTypeSel,
                    heightCmSel,
                    ageSel,
                    rhr,
                    hrv,
                    sleep,
                    fatigue,
                    weight,
                    steps,
                    soreness
                )
                showBiometricEditor = false
            }
        )
    }
}

@Composable
private fun StatusKpiChip(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = SystemPanelElevated,
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(text = value, style = MaterialTheme.typography.labelLarge, color = color)
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BiometricTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = SystemObsidian.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.labelLarge, color = color)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BiometricsCalibrationDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        goal: FitnessGoal,
        targetZones: List<BodyZone>,
        bodyType: BodyType,
        heightCm: Double,
        age: Long,
        rhr: Long,
        hrv: Long,
        sleepHours: Double,
        fatigue: Long,
        weightKg: Double,
        steps: Long,
        soreness: Long
    ) -> Unit
) {
    var name by remember { mutableStateOf(profile.displayName) }
    var selectedGoal by remember { mutableStateOf(FitnessGoal.fromRaw(profile.fitnessGoal)) }
    var selectedBodyType by remember { mutableStateOf(BodyType.fromRaw(profile.bodyType)) }
    var selectedZones by remember {
        mutableStateOf(
            profile.targetBodyZones.map { BodyZone.fromRaw(it) }.toSet()
        )
    }
    var heightText by remember { mutableStateOf(profile.heightCm.roundToInt().toString()) }
    var ageText by remember { mutableStateOf(profile.age.toString()) }
    var rhr by remember { mutableFloatStateOf(profile.restingHeartRate.toFloat()) }
    var hrv by remember { mutableFloatStateOf(profile.hrvMs.toFloat()) }
    var sleep by remember { mutableFloatStateOf(profile.sleepHours.toFloat()) }
    var fatigue by remember { mutableFloatStateOf(profile.fatiguePercent.toFloat()) }
    var soreness by remember { mutableFloatStateOf(profile.sorenessLevel.toFloat()) }
    var weightText by remember { mutableStateOf(profile.bodyWeightKg.toString()) }
    var stepsText by remember { mutableStateOf(profile.dailySteps.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemPanelElevated,
        title = {
            Text(
                text = "[ CALIBRATE BIOMETRICS ]",
                style = MaterialTheme.typography.titleLarge,
                color = SystemCyan
            )
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(430.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(30) },
                        label = { Text("Hunter Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Body Type", style = MaterialTheme.typography.labelMedium, color = RankGold)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BodyType.entries.forEach { bt ->
                            FilterChip(
                                selected = selectedBodyType == bt,
                                onClick = { selectedBodyType = bt },
                                label = { Text(bt.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RankGold.copy(alpha = 0.25f),
                                    selectedLabelColor = RankGold
                                )
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("Height (cm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Weight (kg)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it },
                            label = { Text("Age") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
                item {
                    Text("Fitness Goal", style = MaterialTheme.typography.labelMedium, color = SystemCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FitnessGoal.entries.forEach { goal ->
                            FilterChip(
                                selected = selectedGoal == goal,
                                onClick = { selectedGoal = goal },
                                label = { Text(goal.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SystemCyan.copy(alpha = 0.25f),
                                    selectedLabelColor = SystemCyan
                                )
                            )
                        }
                    }
                }
                item {
                    Text("Target Body Zones", style = MaterialTheme.typography.labelMedium, color = MonarchViolet)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BodyZone.entries.forEach { zone ->
                            val isSel = selectedZones.contains(zone)
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedZones = if (isSel && selectedZones.size > 1) {
                                        selectedZones - zone
                                    } else {
                                        selectedZones + zone
                                    }
                                },
                                label = { Text(zone.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                item {
                    SliderField("Resting HR: ${rhr.roundToInt()} bpm", rhr, 40f..110f) { rhr = it }
                    SliderField("HRV: ${hrv.roundToInt()} ms", hrv, 15f..160f) { hrv = it }
                    SliderField("Sleep: ${((sleep * 2).roundToInt() / 2.0)} hrs", sleep, 3f..12f) { sleep = it }
                    SliderField("Fatigue: ${fatigue.roundToInt()}%", fatigue, 0f..100f) { fatigue = it }
                    SliderField("Soreness: ${soreness.roundToInt()}/10", soreness, 1f..10f) { soreness = it }
                }
                item {
                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it },
                        label = { Text("Daily Steps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val heightCm = heightText.toDoubleOrNull()?.coerceIn(100.0, 250.0) ?: profile.heightCm
                    val weight = weightText.toDoubleOrNull()?.coerceIn(25.0, 350.0) ?: profile.bodyWeightKg
                    val ageVal = ageText.toLongOrNull()?.coerceIn(13L, 100L) ?: profile.age
                    val steps = stepsText.toLongOrNull()?.coerceIn(0L, 150000L) ?: profile.dailySteps
                    val roundedSleep = ((sleep * 2).roundToInt() / 2.0).coerceIn(0.0, 24.0)
                    onSave(
                        name,
                        selectedGoal,
                        selectedZones.toList(),
                        selectedBodyType,
                        heightCm,
                        ageVal,
                        rhr.roundToInt().toLong(),
                        hrv.roundToInt().toLong(),
                        roundedSleep,
                        fatigue.roundToInt().toLong(),
                        weight,
                        steps,
                        soreness.roundToInt().toLong()
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SystemCyan, contentColor = SystemObsidian),
                modifier = Modifier.testTag("save_biometrics_button")
            ) {
                Text("Save Telemetry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SliderField(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = SystemCyan,
                activeTrackColor = SystemCyan
            )
        )
    }
}
