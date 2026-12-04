package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.BodyZone
import com.example.data.DailyActivityLog
import com.example.data.WorkoutLog
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun intensityCellColor(level: Int): Color = when (level) {
    0 -> Color(0xFF0E172A)
    1 -> SystemCyan.copy(alpha = 0.25f)
    2 -> SystemCyan.copy(alpha = 0.55f)
    3 -> SystemCyan
    else -> MonarchViolet
}

@Composable
fun InteractiveActivityHeatmap(
    dailyLogs: List<DailyActivityLog>,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val logMap = remember(dailyLogs) { dailyLogs.associateBy { it.dateKey } }

    // Build 14 weeks (98 days) ending today, grouped by week columns (Sun..Sat or Mon..Sun)
    val dateGrid = remember {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val totalDays = 98
        val keys = ArrayList<String>(totalDays)
        cal.add(Calendar.DAY_OF_YEAR, -(totalDays - 1))
        repeat(totalDays) {
            keys.add(sdf.format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        keys.chunked(7)
    }

    val selectedLog = logMap[selectedDateKey]
    val activeDaysCount = remember(dailyLogs) { dailyLogs.count { it.intensityLevel > 0L || it.xpEarned > 0L } }

    SystemHudPanel(
        modifier = modifier.testTag("activity_heatmap_panel"),
        accentColor = SystemCyan
    ) {
        SystemHeaderTag(
            tag = "SYSTEM TELEMETRY",
            title = "Activity Heat Map (14 Weeks)",
            accentColor = SystemCyan,
            trailing = {
                RankBadgePill(
                    rankText = "$activeDaysCount ACTIVE DAYS",
                    color = QuestEmerald
                )
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            dateGrid.forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { dateKey ->
                        val log = logMap[dateKey]
                        val level = (log?.intensityLevel ?: 0L).toInt().coerceIn(0, 4)
                        val isSelected = dateKey == selectedDateKey
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(intensityCellColor(level))
                                .border(
                                    width = if (isSelected) 2.dp else 0.75.dp,
                                    color = if (isSelected) Color.White else HudBorder.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .clickable { onSelectDate(dateKey) }
                                .semantics {
                                    contentDescription = "Activity cell for $dateKey intensity $level"
                                }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Legend Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap any cell to inspect daily work",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Idle", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                (0..4).forEach { lvl ->
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(intensityCellColor(lvl))
                            .border(0.5.dp, HudBorder, RoundedCornerShape(2.dp))
                    )
                }
                Text("Monarch", style = MaterialTheme.typography.labelSmall, color = MonarchViolet)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Selected Day Inspection Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = SystemPanelElevated,
            border = BorderStroke(1.dp, HudBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LOG DATE // $selectedDateKey",
                        style = MaterialTheme.typography.labelLarge,
                        color = SystemCyan
                    )
                    if (selectedLog != null && selectedLog.readinessScore != null) {
                        Text(
                            text = "Readiness ${selectedLog.readinessScore}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = QuestEmerald
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (selectedLog == null) {
                    Text(
                        text = "No quests or routine check-ins logged on this date.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DayStatMini(
                            icon = Icons.Default.FitnessCenter,
                            label = "Workouts",
                            value = "${selectedLog.workoutsCount}",
                            color = SystemCyan,
                            modifier = Modifier.weight(1f)
                        )
                        DayStatMini(
                            icon = Icons.Default.CheckCircle,
                            label = "Compliance",
                            value = "${selectedLog.compliancePercent}%",
                            color = QuestEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        DayStatMini(
                            icon = Icons.Default.Bolt,
                            label = "XP Earned",
                            value = "+${selectedLog.xpEarned}",
                            color = MonarchViolet,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (selectedLog.bodyZonesTrained.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Zones Trained: " + selectedLog.bodyZonesTrained.joinToString(" • ") {
                                BodyZone.fromRaw(it).label
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayStatMini(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SystemObsidian.copy(alpha = 0.7f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(text = value, style = MaterialTheme.typography.labelLarge, color = color)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun BodyZoneAnalyticsPanel(
    workouts: List<WorkoutLog>,
    modifier: Modifier = Modifier
) {
    val zoneCounts = remember(workouts) {
        BodyZone.entries.map { zone ->
            val matching = workouts.filter { it.bodyZone == zone.name }
            Triple(zone, matching.size, matching.sumOf { it.totalVolumeKg.toLong() })
        }.filter { it.second > 0 }.sortedByDescending { it.second }
    }
    val maxCount = (zoneCounts.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    SystemHudPanel(
        modifier = modifier,
        accentColor = MonarchViolet
    ) {
        SystemHeaderTag(
            tag = "REAL-TIME ANALYTICS",
            title = "Body-Zone Training Distribution",
            accentColor = MonarchViolet
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (zoneCounts.isEmpty()) {
            Text(
                text = "Complete body-targeted workouts in the Quests tab to unlock muscle-group analytics.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                zoneCounts.forEach { (zone, count, volKg) ->
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${zone.label} (${zone.statTag})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$count quests • ${volKg}kg vol",
                                style = MaterialTheme.typography.labelSmall,
                                color = SystemCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        HudStatBar(
                            label = "Focus Load",
                            value = count.toLong(),
                            maxReference = maxCount.toLong(),
                            accentColor = MonarchViolet
                        )
                    }
                }
            }
        }
    }
}
