package com.instabot.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.instabot.app.data.model.DailyGoal
import com.instabot.app.data.model.DiagnosticLog
import com.instabot.app.data.model.GoalType
import com.instabot.app.data.model.InstagramSurface
import com.instabot.app.data.model.LedgerEntry
import com.instabot.app.ui.screens.*
import com.instabot.app.ui.theme.*

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Today : Screen("today", "Today", Icons.Default.Dashboard)
    object Goals : Screen("goals", "Goals", Icons.Default.TrackChanges)
    object Focus : Screen("focus", "Focus", Icons.Default.HourglassBottom)
    object Insights : Screen("insights", "Insights", Icons.Default.BarChart)
    object Wallet : Screen("wallet", "Wallet", Icons.Default.AccountBalanceWallet)
    object Diagnostics : Screen("diagnostics", "Diagnostics", Icons.Default.BugReport)
    object Subscription : Screen("subscription", "Pricing", Icons.Default.Star)
    object Settings : Screen("settings", "Settings", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContainer(
    todayGoal: DailyGoal?,
    currentSurface: InstagramSurface,
    isInstagramInForeground: Boolean,
    recentGoals: List<DailyGoal>,
    walletBalance: Int,
    ledgerEntries: List<LedgerEntry>,
    diagnostics: List<DiagnosticLog>,
    onSaveGoal: (Int, GoalType) -> Unit,
    onSimulateTransition: (String) -> Unit,
    onTriggerRedemption: (Int) -> Unit,
    onClearData: () -> Unit,
    initialRoute: String = Screen.Today.route
) {
    var currentRoute by remember { mutableStateOf(initialRoute) }

    val bottomNavItems = listOf(
        Screen.Today,
        Screen.Goals,
        Screen.Focus,
        Screen.Insights,
        Screen.Wallet
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = CharcoalSurface,
                contentColor = TextLight,
                tonalElevation = 8.dp
            ) {
                bottomNavItems.forEach { screen ->
                    val selected = currentRoute == screen.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentRoute = screen.route },
                        icon = {
                            Icon(
                                imageVector = screen.icon,
                                contentDescription = screen.title,
                                tint = if (selected) MintLight else TextMuted
                            )
                        },
                        label = {
                            Text(
                                text = screen.title,
                                fontSize = 11.sp,
                                color = if (selected) MintLight else TextMuted
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = CharcoalCard
                        )
                    )
                }
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Insta Bot",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextLight
                    )
                },
                actions = {
                    IconButton(onClick = { currentRoute = Screen.Diagnostics.route }) {
                        Icon(imageVector = Icons.Default.BugReport, contentDescription = "Diagnostics", tint = if (currentRoute == Screen.Diagnostics.route) MintLight else TextMuted)
                    }
                    IconButton(onClick = { currentRoute = Screen.Subscription.route }) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = "Subscription", tint = if (currentRoute == Screen.Subscription.route) LavenderLight else TextMuted)
                    }
                    IconButton(onClick = { currentRoute = Screen.Settings.route }) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings", tint = if (currentRoute == Screen.Settings.route) MintLight else TextMuted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CharcoalBg
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(CharcoalBg)
        ) {
            when (currentRoute) {
                Screen.Today.route -> TodayDashboardScreen(
                    todayGoal = todayGoal,
                    currentSurface = currentSurface,
                    isInstagramInForeground = isInstagramInForeground,
                    walletBalance = walletBalance,
                    onNavigateToGoals = { currentRoute = Screen.Goals.route },
                    onNavigateToFocus = { currentRoute = Screen.Focus.route },
                    onNavigateToDiagnostics = { currentRoute = Screen.Diagnostics.route }
                )
                Screen.Goals.route -> GoalSelectionScreen(
                    currentLimit = todayGoal?.committedLimit ?: 50,
                    currentGoalType = todayGoal?.goalType ?: GoalType.REELS_COUNT,
                    onSaveGoal = { limit, type ->
                        onSaveGoal(limit, type)
                        currentRoute = Screen.Today.route
                    }
                )
                Screen.Focus.route -> FocusTimerScreen()
                Screen.Insights.route -> WeeklyInsightsScreen(recentGoals = recentGoals)
                Screen.Wallet.route -> WalletScreen(
                    walletBalance = walletBalance,
                    ledgerEntries = ledgerEntries,
                    onTriggerRedemption = onTriggerRedemption
                )
                Screen.Diagnostics.route -> DiagnosticsAndFeasibilityScreen(
                    currentSurface = currentSurface,
                    isInstagramInForeground = isInstagramInForeground,
                    diagnostics = diagnostics,
                    detectedCount = todayGoal?.observedCount ?: 0,
                    onSimulateTransition = onSimulateTransition
                )
                Screen.Subscription.route -> SubscriptionScreen()
                "permissions" -> PermissionScreen(onContinue = { currentRoute = Screen.Today.route })
                Screen.Settings.route -> SettingsScreen(onClearData = onClearData,
                    onPermissions = { currentRoute = "permissions" })
            }
        }
    }
}
