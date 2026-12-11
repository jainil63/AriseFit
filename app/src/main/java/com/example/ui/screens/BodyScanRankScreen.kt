package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BodyType
import com.example.data.BodyZone
import com.example.data.RankDifficulty
import com.example.data.UserProfile
import com.example.data.WorkoutQuestTemplate
import com.example.pose.BodyScanResult
import com.example.pose.PoseExerciseType
import com.example.ui.components.BodyScanCameraOverlay
import com.example.ui.components.LivePoseCameraOverlay
import com.example.ui.components.RankBadgePill
import com.example.ui.components.ResponsiveSplitLayout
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class RankLadderRow(
    val rank: RankDifficulty,
    val title: String,
    val minScore: Int,
    val perksSummary: String
)

private val BODY_RANK_LADDER = listOf(
    RankLadderRow(RankDifficulty.S, "S-Rank Monarch Physique", 88, "Strong V-taper (1.40+), 90%+ balance & high conditioning"),
    RankLadderRow(RankDifficulty.A, "A-Rank Apex Frame", 76, "Well-balanced muscle mass, strong posture & readiness"),
    RankLadderRow(RankDifficulty.B, "B-Rank Vanguard Build", 64, "Solid athletic base ready for progressive strength"),
    RankLadderRow(RankDifficulty.C, "C-Rank Balanced Striker", 52, "Active foundation — train weak zones to reach B-Rank"),
    RankLadderRow(RankDifficulty.D, "D-Rank Awakening Vessel", 38, "Early stage — posture & weekly habits drive quick rank-ups"),
    RankLadderRow(RankDifficulty.E, "E-Rank Novice Foundation", 0, "Starting level — scan your body & start targeted workouts")
)

@Composable
fun BodyScanRankScreen(
    profile: UserProfile,
    workoutsCompleted: Int,
    latestScan: BodyScanResult?,
    scanHistory: List<BodyScanResult>,
    onBack: () -> Unit,
    onSaveBodyScan: (BodyScanResult) -> Unit,
    onApplyPriorityZone: (BodyZone) -> Unit,
    onLogScannedQuest: (
        quest: WorkoutQuestTemplate,
        repsDetected: Int,
        elapsedSeconds: Int,
        exerciseType: PoseExerciseType,
        formAccuracyPct: Int
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showBodyScannerCamera by remember { mutableStateOf(false) }
    var activeTrainingQuest by remember { mutableStateOf<WorkoutQuestTemplate?>(null) }

    val bodyType = BodyType.fromRaw(profile.bodyType)
    val activeRank = latestScan?.bodyRank ?: RankDifficulty.E
    val rankColorValue = difficultyColor(activeRank)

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
            // HEADER WITH BACK
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("body_scan_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = SystemCyan
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BODY ASSESSMENT & RANK",
                            style = MaterialTheme.typography.labelMedium,
                            color = SystemCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Body Scan & Ranking System",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (latestScan != null) {
                        RankBadgePill(rankText = latestScan.bodyRank.label, color = rankColorValue)
                    }
                }
            }

            // 1. BODY RANK RESULT + TAILORED EXERCISES (SIDE-BY-SIDE ON TABLETS)
            item {
                val scanCard: @Composable () -> Unit = {
                    SystemHudPanel(accentColor = rankColorValue, elevated = true) {
                        if (latestScan == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(172.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_body_rank_hero_1796975083020),
                                    contentDescription = "Full-Body AI Pose Scanner",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, SystemObsidian.copy(alpha = 0.90f))
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "READY TO SCAN",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SystemCyan
                                    )
                                    Text(
                                        text = "Discover Your Body Rank (E–S)",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Stand in front of your camera for 3 seconds. We measure your shoulder-to-hip ratio, posture balance, and combine it with your ${bodyType.label} (${profile.heightCm.roundToInt()}cm / ${profile.bodyWeightKg.roundToInt()}kg) profile to suggest the best exercises.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "YOUR BODY RANK",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = rankColorValue,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = latestScan.rankTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${latestScan.physiqueArchetype} • ${latestScan.detectedBodyType.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SystemCyan
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = rankColorValue.copy(alpha = 0.20f),
                                    border = BorderStroke(1.5.dp, rankColorValue)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = latestScan.bodyRank.name,
                                            style = MaterialTheme.typography.headlineLarge,
                                            color = rankColorValue,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "${latestScan.physiqueScore}/100",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { (latestScan.physiqueScore / 100f).coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = rankColorValue,
                                trackColor = SystemObsidian
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ScanMetricBox(
                                    label = "Shoulder/Hip",
                                    value = String.format(Locale.US, "%.2f", latestScan.shoulderToHipRatio),
                                    color = RankGold,
                                    modifier = Modifier.weight(1f)
                                )
                                ScanMetricBox(
                                    label = "Balance",
                                    value = "${latestScan.postureSymmetryPct}%",
                                    color = QuestEmerald,
                                    modifier = Modifier.weight(1f)
                                )
                                ScanMetricBox(
                                    label = "Posture",
                                    value = "${latestScan.spineAlignmentPct}%",
                                    color = SystemCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                ScanMetricBox(
                                    label = "BMI",
                                    value = String.format(Locale.US, "%.1f", latestScan.bmiValue),
                                    color = MonarchViolet,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = latestScan.summaryVerdict,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RankBadgePill(
                                    rankText = "Strongest: ${latestScan.strongestZone.label}",
                                    color = QuestEmerald
                                )
                                RankBadgePill(
                                    rankText = "Improve: ${latestScan.priorityWeakZone.label}",
                                    color = RankGold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showBodyScannerCamera = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("launch_body_scan_camera_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SystemCyan,
                                contentColor = SystemObsidian
                            )
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (latestScan == null) "Scan My Body Now" else "Re-Scan Body & Update Rank",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (latestScan != null) {
                    val quest = latestScan.suggestedQuest
                    ResponsiveSplitLayout(
                        leftContent = scanCard,
                        rightContent = {
                            SystemHudPanel(accentColor = QuestEmerald, elevated = true) {
                                SystemHeaderTag(
                                    tag = "PERSONALIZED FOR YOUR BODY",
                                    title = "Suggested ${latestScan.priorityWeakZone.label} Exercises",
                                    accentColor = QuestEmerald,
                                    trailing = {
                                        RankBadgePill(rankText = quest.defaultRank.label, color = QuestEmerald)
                                    }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tailored for ${latestScan.physiqueArchetype} (${latestScan.bodyRank.label})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SystemCyan
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                latestScan.recommendedExercises.forEachIndexed { idx, exercise ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        color = SystemObsidian.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, HudBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "0${idx + 1}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = RankGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = exercise,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = { activeTrainingQuest = quest },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("train_scanned_body_quest_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = QuestEmerald,
                                        contentColor = SystemObsidian
                                    )
                                ) {
                                    Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Start These Exercises (Camera)", fontWeight = FontWeight.Bold)
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onApplyPriorityZone(latestScan.priorityWeakZone) },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("apply_scanned_zone_button"),
                                    border = BorderStroke(1.dp, MonarchViolet)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MonarchViolet, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Prioritize ${latestScan.priorityWeakZone.label} in Profile",
                                        color = MonarchViolet
                                    )
                                }
                            }
                        }
                    )
                } else {
                    scanCard()
                }
            }

            // 2. BODY RANKING LADDER & SCAN HISTORY (SIDE-BY-SIDE ON TABLETS)
            item {
                val ladderPanel: @Composable () -> Unit = {
                    SystemHudPanel(accentColor = RankGold) {
                        SystemHeaderTag(
                            tag = "RANK GUIDE",
                            title = "Body Rank Tiers (E to S)",
                            accentColor = RankGold,
                            trailing = {
                                Icon(Icons.Default.MilitaryTech, contentDescription = null, tint = RankGold)
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BODY_RANK_LADDER.forEach { tier ->
                                val isCurrent = latestScan?.bodyRank == tier.rank
                                val tColor = difficultyColor(tier.rank)
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCurrent) tColor.copy(alpha = 0.16f) else SystemObsidian.copy(alpha = 0.65f),
                                    border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) tColor else HudBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        RankBadgePill(rankText = tier.rank.label, color = tColor)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = tier.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (isCurrent) tColor else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (isCurrent) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Your Current Rank",
                                                        tint = tColor,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Score ${tier.minScore}+ • ${tier.perksSummary}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (scanHistory.isNotEmpty()) {
                    val sdf = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }
                    ResponsiveSplitLayout(
                        leftContent = ladderPanel,
                        rightContent = {
                            SystemHudPanel(accentColor = MonarchViolet) {
                                SystemHeaderTag(
                                    tag = "HISTORY",
                                    title = "Past Body Scans (${scanHistory.size})",
                                    accentColor = MonarchViolet
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    scanHistory.forEach { scan ->
                                        val sColor = difficultyColor(scan.bodyRank)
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
                                                        text = "${scan.bodyRank.label} • ${scan.physiqueArchetype}",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "${sdf.format(Date(scan.scannedAtEpochMs))} • Focus: ${scan.priorityWeakZone.label} • Balance ${scan.postureSymmetryPct}%",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                RankBadgePill(
                                                    rankText = "${scan.physiqueScore}/100",
                                                    color = sColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    )
                } else {
                    ladderPanel()
                }
            }
        }
    }

    if (showBodyScannerCamera) {
        BodyScanCameraOverlay(
            profile = profile,
            workoutsCompleted = workoutsCompleted,
            onDismiss = { showBodyScannerCamera = false },
            onScanComplete = { result ->
                onSaveBodyScan(result)
                showBodyScannerCamera = false
            }
        )
    }

    val trainQuest = activeTrainingQuest
    if (trainQuest != null) {
        val repsEach = (trainQuest.defaultReps / trainQuest.exercises.size.coerceAtLeast(1)).coerceIn(5, 8)
        LivePoseCameraOverlay(
            questTitle = trainQuest.title,
            initialExercise = PoseExerciseType.forBodyZone(trainQuest.bodyZone),
            exercises = trainQuest.exercises,
            initialCompletedExercises = 0,
            repsPerExercise = repsEach,
            onPartialExit = { _, _, _ -> activeTrainingQuest = null },
            onAutoClaimWorkout = { repsDetected, elapsedSeconds, exerciseType, formAccuracyPct ->
                onLogScannedQuest(trainQuest, repsDetected, elapsedSeconds, exerciseType, formAccuracyPct)
                activeTrainingQuest = null
            }
        )
    }
}

@Composable
private fun ScanMetricBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = SystemObsidian.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
