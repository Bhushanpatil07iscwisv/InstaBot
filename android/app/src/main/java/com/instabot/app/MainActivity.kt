package com.instabot.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.instabot.app.data.model.DailyGoal
import com.instabot.app.data.model.GoalType
import com.instabot.app.data.model.InstagramSurface
import com.instabot.app.data.repository.ReelsTrackerRepository
import com.instabot.app.ui.navigation.MainAppContainer
import com.instabot.app.ui.screens.PermissionScreen
import com.instabot.app.ui.screens.WelcomeScreen
import com.instabot.app.ui.theme.InstaBotTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var repository: ReelsTrackerRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = ReelsTrackerRepository.getInstance(applicationContext)

        val prefs = getSharedPreferences("instabot_prefs", Context.MODE_PRIVATE)
        val initialOnboardingDone = prefs.getBoolean("onboarding_complete", false)

        setContent {
            InstaBotTheme {
                var onboardingStep by remember { mutableStateOf(if (initialOnboardingDone) 2 else 0) }

                val todayGoal by repository.observeTodayGoal().collectAsState(initial = null)
                val currentSurface by repository.currentSurface.collectAsState()
                val isInstagramInForeground by repository.isInstagramInForeground.collectAsState()
                val recentGoals by repository.observeRecentGoals().collectAsState(initial = emptyList())
                val walletBalance by repository.observeWalletBalance().collectAsState(initial = 0)
                val ledgerEntries by repository.observeLedgerEntries().collectAsState(initial = emptyList())
                val diagnostics by repository.observeDiagnostics().collectAsState(initial = emptyList())

                when (onboardingStep) {
                    0 -> WelcomeScreen(
                        onContinue = { onboardingStep = 1 }
                    )
                    1 -> PermissionScreen(
                        onContinue = {
                            prefs.edit().putBoolean("onboarding_complete", true).apply()
                            onboardingStep = 2
                        }
                    )
                    else -> MainAppContainer(
                        initialRoute = intent.getStringExtra("NAV_DESTINATION") ?: "today",
                        todayGoal = todayGoal,
                        currentSurface = currentSurface,
                        isInstagramInForeground = isInstagramInForeground,
                        recentGoals = recentGoals,
                        walletBalance = walletBalance,
                        ledgerEntries = ledgerEntries,
                        diagnostics = diagnostics,
                        onSaveGoal = { limit, goalType ->
                            lifecycleScope.launch {
                                val message = repository.saveGoal(limit, goalType)
                                android.widget.Toast.makeText(this@MainActivity, message, android.widget.Toast.LENGTH_LONG).show()
                            }
                        },
                        onSimulateTransition = { signature ->
                            lifecycleScope.launch {
                                repository.applyOverride()
                                repository.recordReelTransition(signature, "SIMULATED")
                            }
                        },
                        onTriggerRedemption = { coins ->
                            lifecycleScope.launch {
                                repository.logDiagnostic(
                                    "SANDBOX_REDEMPTION",
                                    "Simulating atomic redemption of $coins coins (₹10.00)"
                                )
                            }
                        },
                        onClearData = {
                            lifecycleScope.launch {
                                stopService(android.content.Intent(this@MainActivity, com.instabot.app.service.FloatingOverlayService::class.java))
                                repository.clearLocalData()
                                com.instabot.app.billing.MembershipApi(this@MainActivity).logout()
                                getSharedPreferences("instabot_focus", Context.MODE_PRIVATE).edit().clear().apply()
                                prefs.edit().clear().apply()
                                onboardingStep = 0
                            }
                        }
                    )
                }
            }
        }
    }
}
