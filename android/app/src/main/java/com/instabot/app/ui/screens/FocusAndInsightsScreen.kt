package com.instabot.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instabot.app.data.model.DailyGoal
import com.instabot.app.domain.RewardCalculator
import com.instabot.app.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun FocusTimerScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("instabot_focus", android.content.Context.MODE_PRIVATE) }
    var sessionMode by remember { mutableStateOf(prefs.getString("mode", "25m Study") ?: "25m Study") }
    var endAt by remember { mutableStateOf(prefs.getLong("endAt", 0L)) }
    var isRunning by remember { mutableStateOf(endAt > System.currentTimeMillis()) }
    var totalSeconds by remember { mutableStateOf(
        if (endAt > 0) ((endAt - System.currentTimeMillis()).coerceAtLeast(0) / 1000).toInt()
        else prefs.getInt("remaining", 25 * 60)) }

    fun persist() {
        prefs.edit().putString("mode", sessionMode).putInt("remaining", totalSeconds)
            .putLong("endAt", if (isRunning) endAt else 0L).apply()
    }
    DisposableEffect(Unit) { onDispose { persist() } }
    LaunchedEffect(isRunning, endAt, sessionMode) {
        persist()
        while (isRunning) {
            totalSeconds = ((endAt - System.currentTimeMillis()).coerceAtLeast(0) / 1000).toInt()
            if (totalSeconds == 0) { isRunning = false; persist(); break }
            delay(250L)
        }
    }

    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val formattedTime = String.format("%02d:%02d", minutes, seconds)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Focus Tools & Study Timer",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextLight
        )
        Text(
            text = "Structured distraction-free sessions to study or work with intention",
            fontSize = 13.sp,
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 28.dp)
        )

        // Circular Timer Display
        Box(
            modifier = Modifier
                .size(220.dp)
                .background(CharcoalSurface, shape = CircleShape)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = sessionMode,
                    fontSize = 13.sp,
                    color = LavenderLight,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formattedTime,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextLight
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isRunning) "Deep Focus Active" else "Paused",
                    fontSize = 12.sp,
                    color = if (isRunning) MintLight else TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Timer Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    isRunning = false
                    totalSeconds = if (sessionMode == "25m Study") 25 * 60 else 5 * 60
                    persist()
                },
                modifier = Modifier
                    .size(48.dp)
                    .background(CharcoalSurface, shape = CircleShape)
            ) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = "Reset", tint = TextLight)
            }

            Spacer(modifier = Modifier.width(20.dp))

            Button(
                onClick = {
                    if (isRunning) isRunning = false
                    else {
                        if (totalSeconds == 0) totalSeconds = if (sessionMode == "25m Study") 1500 else 300
                        endAt = System.currentTimeMillis() + totalSeconds * 1000L
                        isRunning = true
                    }
                    persist()
                },
                modifier = Modifier
                    .height(56.dp)
                    .width(160.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) WarningAmber else MintLight
                )
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = CharcoalBg
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRunning) "Pause" else "Start",
                    color = CharcoalBg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Session Presets
        Text(
            text = "Session Presets",
            color = TextLight,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.Start)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PresetCard(
                title = "25m Study",
                subtitle = "Pomodoro block",
                isSelected = sessionMode == "25m Study",
                modifier = Modifier.weight(1f),
                onClick = {
                    sessionMode = "25m Study"
                    totalSeconds = 25 * 60
                    isRunning = false
                }
            )

            PresetCard(
                title = "5m Break",
                subtitle = "Mindful rest",
                isSelected = sessionMode == "5m Break",
                modifier = Modifier.weight(1f),
                onClick = {
                    sessionMode = "5m Break"
                    totalSeconds = 5 * 60
                    isRunning = false
                }
            )
        }
    }
}

@Composable
fun PresetCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) CharcoalCard else CharcoalSurface
        ),
        border = if (isSelected) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(MintLight)) else null
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = title, fontWeight = FontWeight.Bold, color = TextLight, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, color = TextMuted, fontSize = 12.sp)
        }
    }
}

@Composable
fun WeeklyInsightsScreen(
    recentGoals: List<DailyGoal>
) {
    val history = recentGoals.filter { it.rewardDate <= com.instabot.app.domain.TimezoneManager.getCurrentRewardDate() }.take(7)
    val completedDays = history.filter { it.status != com.instabot.app.data.model.DayStatus.ACTIVE }
    val totalReelsWatched = history.sumOf { it.observedCount }
    val successfulDays = completedDays.count { it.status == com.instabot.app.data.model.DayStatus.COMPLETED_SUCCESS }
    val totalCoinsEarned = history.sumOf { it.coinsAwarded }
    val totalHoursSaved = (history.sumOf { RewardCalculator.calculateEstimatedMinutesSaved(it.committedLimit, it.observedCount) } / 60.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Weekly Insights",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextLight
        )
        Text(
            text = "Track your consistency and mindful Instagram reduction over time",
            fontSize = 13.sp,
            color = TextMuted,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        // Summary Statistics Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                title = "Success Rate",
                value = if (completedDays.isEmpty()) "No completed days" else "$successfulDays / ${completedDays.size} d",
                accent = MintLight,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = "Total Coins",
                value = "$totalCoinsEarned",
                accent = LavenderLight,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = "Est. Saved",
                value = String.format("%.1f hrs", totalHoursSaved),
                accent = WarningAmber,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Recent Daily History",
            color = TextLight,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (history.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No history recorded yet. Daily records will appear here as you browse intentionally.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            history.forEach { goal ->
                val isSuccess = goal.status == com.instabot.app.data.model.DayStatus.COMPLETED_SUCCESS
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = goal.rewardDate,
                                fontWeight = FontWeight.Bold,
                                color = TextLight,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${goal.observedCount} / ${goal.committedLimit} reels ${if (goal.overrideUsed) "• Override used" else ""}",
                                color = if (goal.overrideUsed) DangerRose else TextMuted,
                                fontSize = 12.sp
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSuccess) MintLight.copy(alpha = 0.15f) else DangerRose.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = if (isSuccess) "+${goal.coinsAwarded} coins" else if (goal.status == com.instabot.app.data.model.DayStatus.ACTIVE) "In progress" else "No verified reward",
                                color = if (isSuccess) MintLight else DangerRose,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = title, fontSize = 11.sp, color = TextMuted)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}
