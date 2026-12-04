package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BodyType
import com.example.data.BodyZone
import com.example.data.FitnessGoal
import com.example.data.UserProfile
import com.example.data.WorkoutCatalog
import com.example.ui.components.RankBadgePill
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.SystemHudPanel
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.RankGold
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BodyOnboardingScreen(
    initialProfile: UserProfile,
    isSaving: Boolean,
    onCompleteOnboarding: (
        displayName: String,
        bodyType: BodyType,
        heightCm: Double,
        weightKg: Double,
        age: Long,
        goal: FitnessGoal,
        targetZones: List<BodyZone>
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var displayName by remember(initialProfile.displayName) { mutableStateOf(initialProfile.displayName) }
    var selectedBodyType by remember { mutableStateOf(BodyType.fromRaw(initialProfile.bodyType)) }
    var selectedGoal by remember { mutableStateOf(BodyType.fromRaw(initialProfile.bodyType).defaultGoal) }
    var selectedZones by remember {
        mutableStateOf(
            initialProfile.targetBodyZones.map { BodyZone.fromRaw(it) }.toSet().ifEmpty {
                setOf(BodyZone.CHEST, BodyZone.BACK, BodyZone.LEGS)
            }
        )
    }
    var heightCm by remember { mutableFloatStateOf(initialProfile.heightCm.toFloat().coerceIn(130f, 220f)) }
    var weightKg by remember { mutableFloatStateOf(initialProfile.bodyWeightKg.toFloat().coerceIn(35f, 180f)) }
    var ageYears by remember { mutableFloatStateOf(initialProfile.age.toFloat().coerceIn(14f, 80f)) }

    val previewProfile = remember(
        displayName,
        selectedBodyType,
        selectedGoal,
        selectedZones,
        heightCm,
        weightKg,
        ageYears
    ) {
        initialProfile.copy(
            displayName = displayName.ifBlank { "Shadow Hunter" },
            bodyType = selectedBodyType.name,
            fitnessGoal = selectedGoal.name,
            targetBodyZones = selectedZones.map { it.name },
            heightCm = heightCm.roundToInt().toDouble(),
            bodyWeightKg = weightKg.roundToInt().toDouble(),
            age = ageYears.roundToInt().toLong()
        )
    }
    val previewPlan = remember(previewProfile) {
        WorkoutCatalog.recommendForProfile(previewProfile)
    }
    val bmiVal = previewProfile.computeBmi()
    val bmiText = String.format(Locale.US, "%.1f", bmiVal)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(SystemObsidian),
        containerColor = SystemObsidian,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                    SystemHudPanel(accentColor = SystemCyan, elevated = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccessibilityNew,
                                contentDescription = "Physical Vessel Scan",
                                tint = SystemCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "[ SYSTEM AWAKENING // STEP 1 ]",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SystemCyan,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Configure Your Body Profile",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Select your current body type, height, weight, and age so the System can prescribe safe, personalized exercises and start your Day 1 streak.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(30) },
                            label = { Text("Hunter Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input")
                        )
                    }
                }

                // 1. BODY TYPE SELECTOR (Too Much Fatty .. Too Skinny)
                item {
                    SystemHudPanel(accentColor = MonarchViolet) {
                        SystemHeaderTag(
                            tag = "BODY TYPE CLASSIFICATION",
                            title = "Select Current Body Type",
                            accentColor = MonarchViolet
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BodyType.entries.forEach { type ->
                                val isSelected = selectedBodyType == type
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("body_type_${type.name.lowercase()}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) SystemCyan.copy(alpha = 0.16f) else SystemPanelElevated,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) SystemCyan else HudBorder
                                    ),
                                    onClick = {
                                        selectedBodyType = type
                                        selectedGoal = type.defaultGoal
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = type.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (isSelected) SystemCyan else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = type.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "${type.label} selected",
                                                tint = SystemCyan,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. HEIGHT, WEIGHT & AGE INPUTS
                item {
                    SystemHudPanel(accentColor = QuestEmerald) {
                        SystemHeaderTag(
                            tag = "BIOMETRIC MEASUREMENTS",
                            title = "Height, Weight & Age",
                            accentColor = QuestEmerald,
                            trailing = {
                                RankBadgePill(
                                    rankText = "BMI $bmiText • ${previewProfile.bmiLabel()}",
                                    color = RankGold
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Height: ${heightCm.roundToInt()} cm",
                            style = MaterialTheme.typography.labelLarge,
                            color = SystemCyan
                        )
                        Slider(
                            value = heightCm,
                            onValueChange = { heightCm = it },
                            valueRange = 130f..220f,
                            modifier = Modifier.testTag("onboarding_height_slider"),
                            colors = SliderDefaults.colors(thumbColor = SystemCyan, activeTrackColor = SystemCyan)
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Weight: ${weightKg.roundToInt()} kg",
                            style = MaterialTheme.typography.labelLarge,
                            color = QuestEmerald
                        )
                        Slider(
                            value = weightKg,
                            onValueChange = { weightKg = it },
                            valueRange = 35f..180f,
                            modifier = Modifier.testTag("onboarding_weight_slider"),
                            colors = SliderDefaults.colors(thumbColor = QuestEmerald, activeTrackColor = QuestEmerald)
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Age: ${ageYears.roundToInt()} years",
                            style = MaterialTheme.typography.labelLarge,
                            color = MonarchViolet
                        )
                        Slider(
                            value = ageYears,
                            onValueChange = { ageYears = it },
                            valueRange = 14f..80f,
                            modifier = Modifier.testTag("onboarding_age_slider"),
                            colors = SliderDefaults.colors(thumbColor = MonarchViolet, activeTrackColor = MonarchViolet)
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Focus Body Zones", style = MaterialTheme.typography.labelMedium, color = SystemCyan)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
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
                                    label = { Text(zone.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SystemCyan.copy(alpha = 0.25f),
                                        selectedLabelColor = SystemCyan
                                    )
                                )
                            }
                        }
                    }
                }

                // 3. LIVE PERSONALIZED EXERCISE PREVIEW
                item {
                    SystemHudPanel(accentColor = RankGold, elevated = true) {
                        SystemHeaderTag(
                            tag = "PREVIEW PRESCRIPTION",
                            title = previewPlan.quest.title,
                            accentColor = RankGold,
                            trailing = {
                                Icon(
                                    imageVector = Icons.Default.FitnessCenter,
                                    contentDescription = null,
                                    tint = RankGold
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = previewPlan.biometricRationale,
                            style = MaterialTheme.typography.bodySmall,
                            color = QuestEmerald
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        previewPlan.quest.exercises.forEach { ex ->
                            Text(
                                text = "• $ex",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = previewPlan.intensityNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 4. CONFIRM CTA
                item {
                    Button(
                        onClick = {
                            onCompleteOnboarding(
                                displayName,
                                selectedBodyType,
                                heightCm.roundToInt().toDouble(),
                                weightKg.roundToInt().toDouble(),
                                ageYears.roundToInt().toLong(),
                                selectedGoal,
                                selectedZones.toList()
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("complete_body_onboarding_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SystemCyan,
                            contentColor = SystemObsidian
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = SystemObsidian,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("CALIBRATING SYSTEM...", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "AWAKEN & GET MY EXERCISES",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
