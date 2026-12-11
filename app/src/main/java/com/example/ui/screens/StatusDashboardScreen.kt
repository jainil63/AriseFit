package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BodyType
import com.example.data.BodyZone
import com.example.data.FitnessGoal
import com.example.data.HunterProfile
import com.example.data.HunterRankTier
import com.example.data.UserProfile
import com.example.data.WeekDaySlot
import com.example.data.WorkoutCatalog
import com.example.pose.BodyScanResult
import com.example.ui.DashboardBundle
import com.example.ui.components.BodyZoneAnalyticsPanel
import com.example.ui.components.HudStatBar
import com.example.ui.components.InteractiveActivityHeatmap
import com.example.ui.components.QuickMetricTile
import com.example.ui.components.RankBadgePill
import com.example.ui.components.ReadinessBadgeRow
import com.example.ui.components.ResponsiveSplitLayout
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.SystemHudPanel
import com.example.ui.components.difficultyColor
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
    latestBodyScan: BodyScanResult? = null,
    selectedHeatmapDate: String,
    todayDateKey: String,
    onSelectHeatmapDate: (String) -> Unit,
    onNavigateToQuests: () -> Unit,
    onOpenBodyScan: () -> Unit = {},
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
    val todaySlot = remember { WeekDaySlot.today() }
    val weeklyPlans = remember(profile) { WorkoutCatalog.weeklyPlanForProfile(profile) }
    val todayPlan = remember(weeklyPlans, todaySlot) {
        weeklyPlans.firstOrNull { it.day == todaySlot } ?: weeklyPlans.first()
    }
    val recommendedPlan = remember(profile) { WorkoutCatalog.recommendForProfile(profile) }
    val isTodayStreakCompleted = hunter.lastActiveDate == todayDateKey ||
        bundle.workouts.any { it.dateKey == todayDateKey && it.exercisesSummary?.contains("[FULL DAY CLEAR]") == true }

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
                .widthIn(max = 980.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. OVERVIEW HERO HEADER
            item {
                SystemHudPanel(accentColor = rankClr, elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PLAYER OVERVIEW",
                                style = MaterialTheme.typography.labelMedium,
                                color = SystemCyan
                            )
                            Text(
                                text = hunter.hunterName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RankBadgePill(rankText = rankTier.displayTitle, color = rankClr)
                                Text(
                                    text = "Level ${hunter.level}",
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "XP Progress • ${hunter.totalXp} XP",
                            style = MaterialTheme.typography.labelMedium,
                            color = SystemCyan
                        )
                        Text(
                            text = "${xpIntoLevel.toInt()} / 350 to Lv.${hunter.level + 1}",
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickMetricTile(
                            label = "Streak",
                            value = "${hunter.streakDays}d",
                            icon = Icons.Default.LocalFireDepartment,
                            color = if (hunter.streakDays >= 1L) RankGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        QuickMetricTile(
                            label = "Habits",
                            value = "$todayCompliance%",
                            icon = Icons.Default.Timeline,
                            color = QuestEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        QuickMetricTile(
                            label = "Workouts",
                            value = "${bundle.workouts.size}",
                            icon = Icons.Default.Favorite,
                            color = SystemCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (!isTodayStreakCompleted) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = RankGold.copy(alpha = 0.13f),
                            border = BorderStroke(1.dp, RankGold.copy(alpha = 0.45f)),
                            onClick = onNavigateToQuests
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Today's Streak Goal (${todaySlot.fullName})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = RankGold
                                    )
                                    Text(
                                        text = "Complete all ${todayPlan.quest.exercises.size} exercises to earn Day ${hunter.streakDays + 1}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Start Today's Workout",
                                    tint = RankGold
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = QuestEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, QuestEmerald.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = QuestEmerald, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${todaySlot.fullName} complete! Day ${hunter.streakDays} streak secured.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = QuestEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 2. BODY SCAN RANK & TODAY'S WEEKLY PLAN (SIDE-BY-SIDE ON TABLETS)
            item {
                ResponsiveSplitLayout(
                    leftContent = {
                        val scanClr = latestBodyScan?.let { difficultyColor(it.bodyRank) } ?: MonarchViolet
                        SystemHudPanel(accentColor = scanClr, elevated = true) {
                            SystemHeaderTag(
                                tag = "BODY SCAN & RANK",
                                title = latestBodyScan?.rankTitle ?: "Scan Body to Get Ranked",
                                accentColor = scanClr,
                                trailing = {
                                    if (latestBodyScan != null) {
                                        RankBadgePill(
                                            rankText = "${latestBodyScan.bodyRank.name} • ${latestBodyScan.physiqueScore}/100",
                                            color = scanClr
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.AccessibilityNew,
                                            contentDescription = "Body Rank Scanner",
                                            tint = scanClr
                                        )
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (latestBodyScan == null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(124.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_body_rank_hero_1796975083020),
                                        contentDescription = "3D Holographic Body Scanner Preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, SystemObsidian.copy(alpha = 0.85f))
                                                )
                                            )
                                    )
                                    Text(
                                        text = "3-Second Camera Assessment • E to S Rank",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SystemCyan,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(10.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Scan your proportions & posture with your camera to get your Body Rank and tailored exercise fixes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BodyMiniTile("Frame", latestBodyScan.physiqueArchetype.substringBefore(" "), SystemCyan, Modifier.weight(1f))
                                    BodyMiniTile("Balance", "${latestBodyScan.postureSymmetryPct}%", QuestEmerald, Modifier.weight(1f))
                                    BodyMiniTile("Focus", latestBodyScan.priorityWeakZone.label, RankGold, Modifier.weight(1f))
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "${latestBodyScan.recommendedExercises.size} exercises suggested for your ${latestBodyScan.priorityWeakZone.label}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onOpenBodyScan,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_body_scan_screen_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = scanClr,
                                    contentColor = SystemObsidian
                                )
                            ) {
                                Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (latestBodyScan == null) "Scan Body & Get Rank" else "View Rank & Exercises",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    },
                    rightContent = {
                        SystemHudPanel(accentColor = RankGold) {
                            SystemHeaderTag(
                                tag = "TODAY • ${todaySlot.fullName.uppercase()}",
                                title = todayPlan.quest.title,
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
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                weeklyPlans.forEach { dayPlan ->
                                    val isToday = dayPlan.day == todaySlot
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(6.dp),
                                        color = when {
                                            isToday && isTodayStreakCompleted -> QuestEmerald.copy(alpha = 0.24f)
                                            isToday -> RankGold.copy(alpha = 0.22f)
                                            else -> SystemObsidian.copy(alpha = 0.65f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            when {
                                                isToday && isTodayStreakCompleted -> QuestEmerald
                                                isToday -> RankGold
                                                else -> HudBorder
                                            }
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = dayPlan.day.shortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isToday) RankGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(
                                                text = dayPlan.quest.bodyZone.statTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isToday) SystemCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            todayPlan.quest.exercises.forEachIndexed { idx, ex ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    color = SystemObsidian.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        text = "${idx + 1}. $ex",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onNavigateToQuests,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dashboard_start_recommended_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = QuestEmerald,
                                    contentColor = SystemObsidian
                                )
                            ) {
                                Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Start Today's Workout", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                )
            }

            // 3. RECOVERY VITALS & HEATMAP (SIDE-BY-SIDE ON TABLETS)
            item {
                ResponsiveSplitLayout(
                    leftContent = {
                        SystemHudPanel(accentColor = QuestEmerald) {
                            SystemHeaderTag(
                                tag = "RECOVERY & VITALS",
                                title = "Body Readiness",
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
                                            contentDescription = "Edit Vitals",
                                            tint = SystemCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Edit", style = MaterialTheme.typography.labelMedium, color = SystemCyan)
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
                                BodyMiniTile("Resting HR", "${profile.restingHeartRate} bpm", SystemCyan, Modifier.weight(1f))
                                BodyMiniTile("HRV", "${profile.hrvMs} ms", QuestEmerald, Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BodyMiniTile("Sleep", "${profile.sleepHours}h", MonarchViolet, Modifier.weight(1f))
                                BodyMiniTile("Fatigue", "${profile.fatiguePercent}%", PenaltyCrimson, Modifier.weight(1f))
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Goal: ${FitnessGoal.fromRaw(profile.fitnessGoal).label} • ${profile.dailySteps} steps • Soreness ${profile.sorenessLevel}/10",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    rightContent = {
                        InteractiveActivityHeatmap(
                            dailyLogs = bundle.dailyLogs,
                            selectedDateKey = selectedHeatmapDate,
                            onSelectDate = onSelectHeatmapDate
                        )
                    }
                )
            }

            // 4. ATTRIBUTES & ZONE BREAKDOWN (SIDE-BY-SIDE ON TABLETS)
            item {
                ResponsiveSplitLayout(
                    leftContent = {
                        SystemHudPanel(accentColor = SystemCyan) {
                            SystemHeaderTag(
                                tag = "PLAYER STATS",
                                title = "Skill Matrix",
                                accentColor = SystemCyan
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HudStatBar("Strength (Upper Body)", hunter.strStat, 100L, PenaltyCrimson)
                                HudStatBar("Agility (Conditioning)", hunter.agiStat, 100L, SystemCyan)
                                HudStatBar("Vitality (Core & Recovery)", hunter.vitStat, 100L, QuestEmerald)
                                HudStatBar("Endurance (Lower Body)", hunter.endStat, 100L, RankGold)
                                HudStatBar("Discipline (Habits)", hunter.disStat, 100L, MonarchViolet)
                            }
                        }
                    },
                    rightContent = {
                        BodyZoneAnalyticsPanel(workouts = bundle.workouts)
                    }
                )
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
private fun BodyMiniTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = SystemObsidian.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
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
                text = "Edit Profile & Vitals",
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
                        label = { Text("Display Name") },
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
                    Text("Focus Body Zones", style = MaterialTheme.typography.labelMedium, color = MonarchViolet)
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
                    SliderField("Resting Heart Rate: ${rhr.roundToInt()} bpm", rhr, 40f..110f) { rhr = it }
                    SliderField("HRV: ${hrv.roundToInt()} ms", hrv, 15f..160f) { hrv = it }
                    SliderField("Sleep: ${((sleep * 2).roundToInt() / 2.0)} hrs", sleep, 3f..12f) { sleep = it }
                    SliderField("Fatigue: ${fatigue.roundToInt()}%", fatigue, 0f..100f) { fatigue = it }
                    SliderField("Muscle Soreness: ${soreness.roundToInt()}/10", soreness, 1f..10f) { soreness = it }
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
                Text("Save Changes", fontWeight = FontWeight.Bold)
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
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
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
