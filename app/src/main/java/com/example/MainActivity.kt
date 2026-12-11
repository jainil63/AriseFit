package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AriseRepository
import com.example.data.SystemAiCoachRepository
import com.example.data.UserProfile
import com.example.data.configureAppCheck
import com.example.data.signOut
import com.example.pose.BodyScanHistoryStore
import com.example.ui.AriseViewModel
import com.example.ui.SocialBundle
import com.example.ui.UiState
import com.example.ui.screens.AiCoachScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BodyOnboardingScreen
import com.example.ui.screens.BodyScanRankScreen
import com.example.ui.screens.BodyWorkoutScreen
import com.example.ui.screens.DailyRoutineScreen
import com.example.ui.screens.GuildArenaScreen
import com.example.ui.screens.StatusDashboardScreen
import com.example.ui.theme.AriseFitTheme
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.QuestEmerald
import com.example.ui.theme.RankGold
import com.example.ui.theme.SystemCyan
import com.example.ui.theme.SystemObsidian
import com.example.ui.theme.SystemPanelElevated
import com.example.ui.theme.SystemVoidSurface
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_STATUS = "status_dashboard"
const val ROUTE_QUESTS = "body_quests"
const val ROUTE_ROUTINE = "daily_routine"
const val ROUTE_COACH = "ai_architect"
const val ROUTE_GUILD = "guild_arena"
const val ROUTE_BODY_SCAN = "body_rank_scan"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val AriseTabs = listOf(
    NavTab(ROUTE_STATUS, R.string.nav_status, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_status"),
    NavTab(ROUTE_QUESTS, R.string.nav_quests, Icons.Filled.Bolt, Icons.Outlined.Bolt, "nav_quests"),
    NavTab(ROUTE_ROUTINE, R.string.nav_routine, Icons.Filled.Checklist, Icons.Outlined.Checklist, "nav_routine"),
    NavTab(ROUTE_COACH, R.string.nav_coach, Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_coach"),
    NavTab(ROUTE_GUILD, R.string.nav_guild, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_guild")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            AriseFitTheme {
                AppContent()
            }
        }
    }
}

private sealed interface AuthGateState {
    data object Restoring : AuthGateState
    data object SignedOut : AuthGateState
    data class SignedIn(val user: com.google.firebase.auth.FirebaseUser) : AuthGateState
}

@Composable
fun AppContent() {
    var authGateState by remember {
        val existing = Firebase.auth.currentUser
        mutableStateOf<AuthGateState>(
            if (existing != null) AuthGateState.SignedIn(existing) else AuthGateState.Restoring
        )
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            authGateState = if (user != null) {
                AuthGateState.SignedIn(user)
            } else {
                AuthGateState.SignedOut
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    when (val state = authGateState) {
        is AuthGateState.Restoring -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SystemObsidian),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = SystemCyan)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "[ RESTORING HUNTER SESSION... ]",
                        style = MaterialTheme.typography.labelLarge,
                        color = SystemCyan
                    )
                }
            }
        }

        is AuthGateState.SignedOut -> {
            AuthScreen(
                onAuthSuccess = {
                    val user = Firebase.auth.currentUser
                    if (user != null) {
                        authGateState = AuthGateState.SignedIn(user)
                    }
                }
            )
        }

        is AuthGateState.SignedIn -> {
            val uid = state.user.uid
            val displayName = state.user.displayName ?: "Shadow Hunter"
            key(uid) {
                AuthenticatedAriseShell(
                    currentUserId = uid,
                    defaultDisplayName = displayName
                )
            }
        }
    }
}

@Composable
fun AuthenticatedAriseShell(
    currentUserId: String,
    defaultDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AriseViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AriseViewModel(
                    repository = AriseRepository(db),
                    aiCoach = SystemAiCoachRepository(),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName,
                    bodyScanStore = BodyScanHistoryStore(app.applicationContext)
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val socialState by viewModel.socialState.collectAsStateWithLifecycle()
    val calibrationState by viewModel.aiCalibrationState.collectAsStateWithLifecycle()
    val chatState by viewModel.aiChatState.collectAsStateWithLifecycle()
    val selectedHeatmapDate by viewModel.selectedHeatmapDate.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val streakCelebration by viewModel.streakCelebration.collectAsStateWithLifecycle()
    val isSavingOnboarding by viewModel.isSavingOnboarding.collectAsStateWithLifecycle()
    val latestBodyScan by viewModel.latestBodyScan.collectAsStateWithLifecycle()
    val bodyScanHistory by viewModel.bodyScanHistory.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var jumpToQuestsAfterOnboarding by remember { mutableStateOf(false) }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val successBundle = (dashboardState as? UiState.Success)?.data
    val loadedProfile = successBundle?.profile
    if (loadedProfile != null && !loadedProfile.onboardingCompleted) {
        BodyOnboardingScreen(
            initialProfile = loadedProfile,
            isSaving = isSavingOnboarding,
            onCompleteOnboarding = { name, bodyType, heightCm, weightKg, age, goal, zones ->
                viewModel.completeBodyOnboarding(
                    displayName = name,
                    bodyType = bodyType,
                    heightCm = heightCm,
                    bodyWeightKg = weightKg,
                    age = age,
                    goal = goal,
                    targetZones = zones,
                    onCompleted = { jumpToQuestsAfterOnboarding = true }
                )
            }
        )
        return
    }

    LaunchedEffect(jumpToQuestsAfterOnboarding, loadedProfile?.onboardingCompleted) {
        if (jumpToQuestsAfterOnboarding && loadedProfile?.onboardingCompleted == true) {
            jumpToQuestsAfterOnboarding = false
            navController.navigate(ROUTE_QUESTS) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SystemObsidian)
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = SystemObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = SystemVoidSurface,
                        contentColor = SystemCyan
                    ) {
                        AriseTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            val label = stringResource(id = tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SystemObsidian,
                                    selectedTextColor = SystemCyan,
                                    indicatorColor = SystemCyan,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = SystemVoidSurface,
                        contentColor = SystemCyan
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AriseTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            val label = stringResource(id = tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SystemObsidian,
                                    selectedTextColor = SystemCyan,
                                    indicatorColor = SystemCyan,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                when (val dash = dashboardState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = SystemCyan)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "[ SYNCING PLAYER SYSTEM... ]",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SystemCyan
                                )
                            }
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "[SYSTEM CONNECTION ERROR]",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PenaltyCrimson
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = dash.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = { signOut(context, credentialManager, scope) }
                                ) {
                                    Text("Switch Account")
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val bundle = dash.data
                        val social = (socialState as? UiState.Success)?.data
                            ?: SocialBundle(emptyList(), emptyList(), emptyList(), emptyList())

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_STATUS,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(ROUTE_STATUS) {
                                StatusDashboardScreen(
                                    bundle = bundle,
                                    latestBodyScan = latestBodyScan,
                                    selectedHeatmapDate = selectedHeatmapDate,
                                    todayDateKey = viewModel.todayDateKey(),
                                    onSelectHeatmapDate = viewModel::selectHeatmapDate,
                                    onNavigateToQuests = {
                                        navController.navigate(ROUTE_QUESTS) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onOpenBodyScan = {
                                        navController.navigate(ROUTE_BODY_SCAN) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onSaveBiometrics = viewModel::updateBiometricsAndProfile,
                                    onSignOut = { signOut(context, credentialManager, scope) }
                                )
                            }
                            composable(ROUTE_QUESTS) {
                                BodyWorkoutScreen(
                                    profile = bundle.profile ?: UserProfile(userId = currentUserId),
                                    workouts = bundle.workouts,
                                    preferredZones = bundle.profile?.targetBodyZones ?: emptyList(),
                                    todayDateKey = viewModel.todayDateKey(),
                                    lastActiveDate = bundle.hunter?.lastActiveDate,
                                    onLogWorkout = viewModel::logWorkout
                                )
                            }
                            composable(ROUTE_ROUTINE) {
                                val todayKey = viewModel.todayDateKey()
                                DailyRoutineScreen(
                                    routines = bundle.routines,
                                    todayWorkouts = bundle.workouts.filter { it.dateKey == todayKey },
                                    todayDateKey = todayKey,
                                    onAddRoutine = viewModel::addRoutine,
                                    onCompleteRoutineToday = viewModel::completeRoutineToday,
                                    onNavigateToQuests = {
                                        navController.navigate(ROUTE_QUESTS) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onDeleteRoutine = viewModel::deleteRoutine
                                )
                            }
                            composable(ROUTE_COACH) {
                                AiCoachScreen(
                                    profile = bundle.profile,
                                    calibrationState = calibrationState,
                                    chatState = chatState,
                                    onRunCalibration = viewModel::runAiCalibration,
                                    onApplySuggestedRoutine = viewModel::applyAiSuggestedRoutine,
                                    onLogCalibratedWorkout = { cal ->
                                        viewModel.logWorkout(
                                            title = cal.adjustedWorkoutTitle,
                                            bodyZone = cal.targetBodyZone,
                                            rankDifficulty = cal.recommendedRank,
                                            durationMinutes = cal.recommendedDurationMin.toLong(),
                                            totalVolumeKg = (cal.recommendedSets * cal.recommendedReps * 12.0),
                                            setsCompleted = cal.recommendedSets.toLong(),
                                            repsCompleted = cal.recommendedReps.toLong(),
                                            rpe = 8L,
                                            exercisesSummary = cal.exercisesPlan.joinToString("; "),
                                            aiAdjusted = true
                                        )
                                    },
                                    onAskCoach = viewModel::askAiCoach
                                )
                            }
                            composable(ROUTE_GUILD) {
                                GuildArenaScreen(
                                    currentUserId = currentUserId,
                                    activeGuildId = bundle.profile?.activeGuildId,
                                    social = social,
                                    latestBodyScan = latestBodyScan,
                                    onOpenBodyScan = {
                                        navController.navigate(ROUTE_BODY_SCAN) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onCreateGuild = viewModel::createGuild,
                                    onJoinGuild = viewModel::joinGuild,
                                    onJoinGuildByCode = viewModel::joinGuildByCode,
                                    onSendRallyBoost = viewModel::sendRallyBoost,
                                    onPostGuildCheckin = viewModel::postGuildCheckin
                                )
                            }
                            composable(ROUTE_BODY_SCAN) {
                                BodyScanRankScreen(
                                    profile = bundle.profile ?: UserProfile(userId = currentUserId),
                                    workoutsCompleted = bundle.workouts.size,
                                    latestScan = latestBodyScan,
                                    scanHistory = bodyScanHistory,
                                    onBack = { navController.navigateUp() },
                                    onSaveBodyScan = viewModel::saveBodyScanResult,
                                    onApplyPriorityZone = viewModel::applyScannedFocusZone,
                                    onLogScannedQuest = { quest, repsDetected, elapsedSeconds, exerciseType, formAccuracyPct ->
                                        val mins = ((elapsedSeconds + 59) / 60).coerceAtLeast(1).toLong()
                                        val loggedReps = if (repsDetected > 0) repsDetected.toLong() else quest.defaultReps.toLong()
                                        val loggedVol = if (repsDetected > 0) (repsDetected * 14.0) else quest.estimatedVolumeKg
                                        viewModel.logWorkout(
                                            title = quest.title,
                                            bodyZone = quest.bodyZone,
                                            rankDifficulty = quest.defaultRank,
                                            durationMinutes = mins,
                                            totalVolumeKg = loggedVol,
                                            setsCompleted = quest.exercises.size.coerceAtLeast(1).toLong(),
                                            repsCompleted = loggedReps,
                                            rpe = 8L,
                                            exercisesSummary = "Body Rank Quest (${exerciseType.label}): $repsDetected reps • Form ${formAccuracyPct}%",
                                            aiAdjusted = false,
                                            isFullDayExerciseComplete = false
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val celebration = streakCelebration
    if (celebration != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissStreakCelebration,
            containerColor = SystemPanelElevated,
            title = {
                Text(
                    text = if (celebration.isDayOne) {
                        "[ DAY 1 STREAK COMPLETE! ]"
                    } else {
                        "[ DAY ${celebration.streakDays} STREAK! ]"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = RankGold,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Quest Cleared: ${celebration.workoutTitle}",
                        style = MaterialTheme.typography.titleMedium,
                        color = SystemCyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You earned +${celebration.xpEarned} XP and completed your Day ${celebration.streakDays} Streak! Your System stats and Activity Heat Map have been updated.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::dismissStreakCelebration,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = QuestEmerald,
                        contentColor = SystemObsidian
                    ),
                    modifier = Modifier.testTag("dismiss_streak_celebration_button")
                ) {
                    Text("ARISE & CONTINUE", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
