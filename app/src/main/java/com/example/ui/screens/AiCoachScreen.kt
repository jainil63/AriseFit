package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiCoachCalibration
import com.example.data.BodyZone
import com.example.data.RankDifficulty
import com.example.data.UserProfile
import com.example.ui.AiCalibrationState
import com.example.ui.AiChatState
import com.example.ui.components.RankBadgePill
import com.example.ui.components.ReadinessBadgeRow
import com.example.ui.components.ResponsiveSplitLayout
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.SystemHudPanel
import com.example.ui.components.difficultyColor
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated

@Composable
fun AiCoachScreen(
    profile: UserProfile?,
    calibrationState: AiCalibrationState,
    chatState: AiChatState,
    onRunCalibration: () -> Unit,
    onApplySuggestedRoutine: (AiCoachCalibration) -> Unit,
    onLogCalibratedWorkout: (AiCoachCalibration) -> Unit,
    onAskCoach: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeProfile = profile ?: UserProfile()
    val readiness = activeProfile.computeReadinessScore()
    var questionInput by remember { mutableStateOf("") }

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
            // 1. ARCHITECT HEADER & BIOMETRIC CALIBRATION TRIGGER
            item {
                SystemHudPanel(accentColor = MonarchViolet, elevated = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_ai_architect_avatar),
                            contentDescription = "AI Coach Core",
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI FITNESS COACH",
                                style = MaterialTheme.typography.labelMedium,
                                color = MonarchViolet,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Smart Routine & Recovery Coach",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            ReadinessBadgeRow(readinessScore = readiness)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    val bmiText = String.format(java.util.Locale.US, "%.1f", activeProfile.computeBmi())
                    val bodyTypeLabel = com.example.data.BodyType.fromRaw(activeProfile.bodyType).label
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RankBadgePill(rankText = bodyTypeLabel, color = SystemCyan)
                        RankBadgePill(rankText = "BMI $bmiText", color = QuestEmerald)
                        RankBadgePill(rankText = "Sleep ${activeProfile.sleepHours}h", color = MonarchViolet)
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onRunCalibration,
                        enabled = calibrationState !is AiCalibrationState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_ai_calibration_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SystemCyan,
                            contentColor = SystemObsidian
                        )
                    ) {
                        if (calibrationState is AiCalibrationState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = SystemObsidian,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ANALYZING BIOMETRICS...", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CALIBRATE ROUTINE & WORKOUT",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. CALIBRATION RESULT PANEL
            when (calibrationState) {
                is AiCalibrationState.Error -> {
                    item {
                        SystemHudPanel(accentColor = PenaltyCrimson) {
                            Text(
                                text = "[SYSTEM ERROR] ${calibrationState.message}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PenaltyCrimson
                            )
                        }
                    }
                }

                is AiCalibrationState.Success -> {
                    val cal = calibrationState.calibration
                    val diffColor = difficultyColor(cal.recommendedRank)
                    item {
                        SystemHudPanel(accentColor = SystemCyan, elevated = true) {
                            SystemHeaderTag(
                                tag = "CALIBRATION DIRECTIVE",
                                title = cal.readinessVerdict,
                                accentColor = SystemCyan,
                                trailing = {
                                    RankBadgePill(rankText = cal.recommendedRank.label, color = diffColor)
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = cal.motivationalMessage,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            ResponsiveSplitLayout(
                                leftContent = {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = SystemPanelElevated,
                                        border = BorderStroke(1.dp, diffColor.copy(alpha = 0.5f))
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "ADJUSTED WORKOUT • ${cal.targetBodyZone.label.uppercase()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SystemCyan
                                            )
                                            Text(
                                                text = cal.adjustedWorkoutTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${cal.recommendedDurationMin} min • ${cal.recommendedSets} sets • ${cal.recommendedReps} reps",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            cal.exercisesPlan.forEach { ex ->
                                                Text(
                                                    text = "• $ex",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Button(
                                                onClick = { onLogCalibratedWorkout(cal) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("log_ai_workout_button"),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = QuestEmerald,
                                                    contentColor = SystemObsidian
                                                )
                                            ) {
                                                Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Log Workout & Claim XP", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                },
                                rightContent = {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = SystemPanelElevated,
                                        border = BorderStroke(1.dp, MonarchViolet.copy(alpha = 0.5f))
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "ROUTINE SUGGESTION",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MonarchViolet
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = cal.routineAdjustmentTip,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "Suggested: ${cal.suggestedRoutineTime} — ${cal.suggestedRoutineTitle} (${cal.suggestedRoutineCategory.label})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SystemCyan
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            OutlinedButton(
                                                onClick = { onApplySuggestedRoutine(cal) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("apply_ai_routine_button"),
                                                border = BorderStroke(1.dp, MonarchViolet)
                                            ) {
                                                Icon(Icons.Default.Schedule, contentDescription = null, tint = MonarchViolet, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Add to Daily Habits", color = MonarchViolet)
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                else -> Unit
            }

            // 3. INTERACTIVE STREAMING COACH CONSULTATION
            item {
                SystemHudPanel(accentColor = SystemCyan) {
                    SystemHeaderTag(
                        tag = "DIRECT COMM LINK",
                        title = "Ask the System Architect",
                        accentColor = SystemCyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            label = { Text("Ask about fatigue, split, or schedule...") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_coach_question_input"),
                            maxLines = 2
                        )
                        IconButton(
                            onClick = {
                                if (questionInput.isNotBlank()) {
                                    onAskCoach(questionInput)
                                    questionInput = ""
                                }
                            },
                            enabled = chatState !is AiChatState.Loading && chatState !is AiChatState.Streaming,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_ai_question_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send to AI Coach",
                                tint = SystemCyan
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when (chatState) {
                        is AiChatState.Idle -> {
                            Text(
                                text = "Try asking: \"My legs are sore and I slept 5.5 hours—how should I adjust today's workout and evening routine?\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        is AiChatState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SystemCyan, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Establishing System link...", style = MaterialTheme.typography.bodyMedium, color = SystemCyan)
                            }
                        }

                        is AiChatState.Streaming -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = SystemObsidian.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, SystemCyan.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = chatState.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        is AiChatState.Success -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = SystemObsidian.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, QuestEmerald.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = QuestEmerald, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("TRANSMISSION COMPLETE", style = MaterialTheme.typography.labelSmall, color = QuestEmerald)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = chatState.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        is AiChatState.Error -> {
                            Text(
                                text = "[ERROR] ${chatState.message}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PenaltyCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}
