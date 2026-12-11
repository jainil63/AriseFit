package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Guild
import com.example.data.HunterProfile
import com.example.data.HunterRankTier
import com.example.pose.BodyScanResult
import com.example.ui.SocialBundle
import com.example.ui.components.RankBadgePill
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.SystemHudPanel
import com.example.ui.components.difficultyColor
import com.example.ui.components.rankColor
import com.example.ui.theme.HudBorder
import com.example.ui.theme.MonarchViolet
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.RankGold
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated

@Composable
fun GuildArenaScreen(
    currentUserId: String,
    activeGuildId: String?,
    social: SocialBundle,
    latestBodyScan: BodyScanResult? = null,
    onOpenBodyScan: () -> Unit = {},
    onCreateGuild: (name: String, focusGoal: String, isPrivate: Boolean) -> Unit,
    onJoinGuild: (Guild) -> Unit,
    onJoinGuildByCode: (String) -> Unit,
    onSendRallyBoost: (HunterProfile) -> Unit,
    onPostGuildCheckin: (Guild, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Accountability Squad, 1 = Competitive Rankings
    var showCreateDialog by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf("") }
    var checkinInput by remember { mutableStateOf("") }

    val activeGuild = remember(social.myGuilds, activeGuildId) {
        social.myGuilds.firstOrNull { it.id == activeGuildId } ?: social.myGuilds.firstOrNull()
    }

    val guildFeed = remember(social.feed, activeGuild) {
        if (activeGuild == null) emptyList() else social.feed.filter { it.guildId == activeGuild.id }
    }

    val guildMembers = remember(social.leaderboard, activeGuild) {
        if (activeGuild == null) emptyList()
        else social.leaderboard.filter { activeGuild.memberUids.contains(it.userId) }
    }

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
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_accountability_guild")
                    ) {
                        Text("My Squad", style = MaterialTheme.typography.labelLarge)
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_hunter_rankings")
                    ) {
                        Text("Rankings & Body Scan", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (selectedTab == 0) {
                // SHARED SOCIAL ACCOUNTABILITY DASHBOARD
                if (activeGuild != null) {
                    item {
                        SystemHudPanel(accentColor = QuestEmerald, elevated = true) {
                            SystemHeaderTag(
                                tag = "ACTIVE GUILD // CODE: ${activeGuild.inviteCode}",
                                title = activeGuild.name,
                                accentColor = QuestEmerald,
                                trailing = {
                                    RankBadgePill(
                                        rankText = "${activeGuild.memberUids.size} MEMBERS",
                                        color = SystemCyan
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Squad Directive: ${activeGuild.focusGoal} • Share code ${activeGuild.inviteCode} to recruit squadmates.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (guildMembers.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "SQUAD COMPLIANCE ROSTER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SystemCyan
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                guildMembers.forEach { member ->
                                    val rTier = HunterRankTier.fromRaw(member.rankTier)
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        color = SystemObsidian.copy(alpha = 0.7f),
                                        border = BorderStroke(1.dp, HudBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = member.hunterName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    RankBadgePill(rankText = rTier.name, color = rankColor(rTier))
                                                }
                                                Text(
                                                    text = "Compliance ${member.complianceRate}% • Streak ${member.streakDays}d • ${member.totalXp} XP",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = QuestEmerald
                                                )
                                            }
                                            if (member.userId != currentUserId) {
                                                OutlinedButton(
                                                    onClick = { onSendRallyBoost(member) },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    border = BorderStroke(1.dp, MonarchViolet)
                                                ) {
                                                    Icon(Icons.Default.Bolt, contentDescription = "Boost", tint = MonarchViolet, modifier = Modifier.size(16.dp))
                                                    Text("Boost", style = MaterialTheme.typography.labelSmall, color = MonarchViolet)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = checkinInput,
                                    onValueChange = { checkinInput = it.take(200) },
                                    label = { Text("Post accountability check-in...") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("guild_checkin_input"),
                                    singleLine = true
                                )
                                IconButton(
                                    onClick = {
                                        if (checkinInput.isNotBlank()) {
                                            onPostGuildCheckin(activeGuild, checkinInput)
                                            checkinInput = ""
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("post_guild_checkin_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post Check-in", tint = QuestEmerald)
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "[ SHARED ACCOUNTABILITY FEED ]",
                            style = MaterialTheme.typography.labelLarge,
                            color = SystemCyan
                        )
                    }

                    if (guildFeed.isEmpty()) {
                        item {
                            SystemHudPanel(accentColor = SystemCyan) {
                                Text(
                                    text = "No guild activity logged yet. Complete a workout, clear a daily routine, or post a check-in above!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(guildFeed, key = { it.id }) { event ->
                            val rTier = HunterRankTier.fromRaw(event.rankTier)
                            SystemHudPanel(accentColor = rankColor(rTier)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = event.hunterName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        RankBadgePill(rankText = rTier.name, color = rankColor(rTier))
                                    }
                                    Text(
                                        text = "${event.compliancePercent}% COMP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = QuestEmerald
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = event.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                } else {
                    // NO GUILD JOINED YET: CREATE OR JOIN BY CODE / PUBLIC LIST
                    item {
                        SystemHudPanel(accentColor = MonarchViolet, elevated = true) {
                            SystemHeaderTag(
                                tag = "SOCIAL ACCOUNTABILITY",
                                title = "Form or Join a Hunter Guild",
                                accentColor = MonarchViolet
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Track daily routine compliance together, broadcast cleared quests, and hold your squad accountable.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_create_guild_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SystemCyan,
                                    contentColor = SystemObsidian
                                )
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Found New Guild", fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = inviteCodeInput,
                                    onValueChange = { inviteCodeInput = it.take(12) },
                                    label = { Text("Enter Guild Invite Code") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (inviteCodeInput.isNotBlank()) {
                                            onJoinGuildByCode(inviteCodeInput)
                                            inviteCodeInput = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("join_by_code_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = MonarchViolet)
                                ) {
                                    Text("Join")
                                }
                            }
                        }
                    }
                }

                // PUBLIC GUILDS DISCOVERY
                item {
                    SystemHudPanel(accentColor = SystemCyan) {
                        SystemHeaderTag(
                            tag = "GUILD REGISTRY",
                            title = "Discover Open Guilds",
                            accentColor = SystemCyan,
                            trailing = {
                                if (activeGuild != null) {
                                    OutlinedButton(
                                        onClick = { showCreateDialog = true },
                                        border = BorderStroke(1.dp, SystemCyan)
                                    ) {
                                        Text("New Guild", style = MaterialTheme.typography.labelSmall, color = SystemCyan)
                                    }
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (social.publicGuilds.isEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "No public guilds yet. Found the first Guild above!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                social.publicGuilds.forEach { guild ->
                                    val isMember = guild.memberUids.contains(currentUserId)
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        color = SystemPanelElevated,
                                        border = BorderStroke(1.dp, HudBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = guild.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${guild.focusGoal} • ${guild.memberUids.size} hunters • Code ${guild.inviteCode}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (isMember) {
                                                RankBadgePill(rankText = "JOINED", color = QuestEmerald)
                                            } else {
                                                Button(
                                                    onClick = { onJoinGuild(guild) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = SystemCyan,
                                                        contentColor = SystemObsidian
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Join", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // COMPETITIVE HUNTER RANKINGS LEADERBOARD
                item {
                    val scanColor = latestBodyScan?.let { difficultyColor(it.bodyRank) } ?: SystemCyan
                    SystemHudPanel(accentColor = scanColor, elevated = true) {
                        SystemHeaderTag(
                            tag = "BODY RANK ASSESSMENT",
                            title = latestBodyScan?.rankTitle ?: "Body Rank: Unscanned",
                            accentColor = scanColor,
                            trailing = {
                                if (latestBodyScan != null) {
                                    RankBadgePill(rankText = "${latestBodyScan.physiqueScore}/100", color = scanColor)
                                } else {
                                    Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = SystemCyan)
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (latestBodyScan != null) {
                                "Scanned Frame: ${latestBodyScan.physiqueArchetype} • Target Zone: ${latestBodyScan.priorityWeakZone.label}"
                            } else {
                                "Scan your body with camera pose detection to unlock your E–S Physique Rank & tailored exercises."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onOpenBodyScan,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guild_open_body_scan_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scanColor,
                                contentColor = SystemObsidian
                            )
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (latestBodyScan == null) "Scan Body for Rank" else "Open Body Rank & Exercises",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                item {
                    SystemHudPanel(accentColor = RankGold, elevated = true) {
                        SystemHeaderTag(
                            tag = "COMPETITIVE ARENA",
                            title = "Global Hunter Rankings",
                            accentColor = RankGold,
                            trailing = {
                                Icon(Icons.Default.EmojiEvents, contentDescription = "Trophy", tint = RankGold)
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ranked by Total XP earned from body quests and daily routine compliance. Send Rally Boosts to support rival hunters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (social.leaderboard.isEmpty()) {
                    item {
                        SystemHudPanel(accentColor = SystemCyan) {
                            Text(
                                text = "Syncing Hunter Association leaderboard...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    itemsIndexed(social.leaderboard, key = { _, h -> h.userId }) { index, hunter ->
                        val isMe = hunter.userId == currentUserId
                        val rTier = HunterRankTier.fromRaw(hunter.rankTier)
                        val rColor = rankColor(rTier)
                        SystemHudPanel(
                            accentColor = if (isMe) SystemCyan else rColor,
                            elevated = isMe
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "#${index + 1}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = if (index < 3) RankGold else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (isMe) "${hunter.hunterName} (You)" else hunter.hunterName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            RankBadgePill(rankText = rTier.name, color = rColor)
                                        }
                                        Text(
                                            text = "LV.${hunter.level} • ${hunter.totalXp} XP • ${hunter.complianceRate}% comp • ${hunter.streakDays}d streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Boosts received: ${hunter.boostsReceived}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MonarchViolet
                                        )
                                    }
                                }
                                if (!isMe) {
                                    OutlinedButton(
                                        onClick = { onSendRallyBoost(hunter) },
                                        modifier = Modifier.testTag("boost_hunter_${hunter.userId}"),
                                        border = BorderStroke(1.dp, MonarchViolet)
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = "Rally Boost", tint = MonarchViolet, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("+1", style = MaterialTheme.typography.labelMedium, color = MonarchViolet)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateGuildDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, goal, isPrivate ->
                onCreateGuild(name, goal, isPrivate)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateGuildDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, focusGoal: String, isPrivate: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var focusGoal by remember { mutableStateOf("100% Daily Compliance") }
    var isPrivate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemPanelElevated,
        title = {
            Text("[ FOUND HUNTER GUILD ]", style = MaterialTheme.typography.titleLarge, color = SystemCyan)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Guild Name (e.g. Ahjin Guild)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = focusGoal,
                    onValueChange = { focusGoal = it.take(40) },
                    label = { Text("Squad Focus Goal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Invite-Only Squad", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name.ifBlank { "Ahjin Guild" },
                        focusGoal.ifBlank { "Daily Quest 100%" },
                        isPrivate
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SystemCyan, contentColor = SystemObsidian),
                modifier = Modifier.testTag("confirm_create_guild_button")
            ) {
                Text("Found Guild")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
