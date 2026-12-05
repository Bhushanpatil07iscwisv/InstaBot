package com.instabot.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instabot.app.data.model.DailyGoal
import com.instabot.app.data.model.InstagramSurface
import com.instabot.app.domain.RewardCalculator
import com.instabot.app.service.FloatingOverlayService
import com.instabot.app.ui.InterventionActivity
import com.instabot.app.ui.theme.*

@Composable
fun TodayDashboardScreen(
    todayGoal: DailyGoal?,
    currentSurface: InstagramSurface,
    isInstagramInForeground: Boolean,
    walletBalance: Int,
    onNavigateToGoals: () -> Unit,
    onNavigateToFocus: () -> Unit,
    onNavigateToDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val repository = com.instabot.app.data.repository.ReelsTrackerRepository.getInstance(context)
    val overlayRunning by repository.overlayRunning.collectAsState()
    val trackerConnected by repository.trackerConnected.collectAsState()
    val observed = todayGoal?.observedCount ?: 0
    val limit = todayGoal?.committedLimit ?: 50
    val progress = if (limit > 0) (observed.toFloat() / limit).coerceIn(0f, 1f) else 0f
    val minutesSaved = RewardCalculator.calculateEstimatedMinutesSaved(limit, observed)
    val eligibleCoins = RewardCalculator.calculateEligibleCoins(limit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Header with status indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Today's Focus",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextLight
                )
                Text(
                    text = todayGoal?.rewardDate ?: "Today",
                    fontSize = 13.sp,
                    color = TextMuted
                )
            }

            // Status Pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isInstagramInForeground) CharcoalCard else CharcoalSurface,
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(if (isInstagramInForeground) MintLight else CharcoalBorder))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (isInstagramInForeground) MintLight else TextMuted,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isInstagramInForeground) currentSurface.name else "Standby",
                        fontSize = 11.sp,
                        color = TextLight,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Hero Card: Usage Count & Gauge
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (limit == 0) "Zero-Reel Mode Active" else "Observed Reel Usage",
                    fontSize = 13.sp,
                    color = TextMuted,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "$observed",
                    fontSize = 54.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (progress >= 0.9f) DangerRose else if (progress >= 0.8f) WarningAmber else MintLight
                )

                Text(
                    text = if (limit == 0) "0 reel limit" else "of $limit allowed reels",
                    fontSize = 14.sp,
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(16.dp))

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = if (progress >= 0.9f) DangerRose else if (progress >= 0.8f) WarningAmber else MintLight,
                    trackColor = CharcoalBorder,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${(limit - observed).coerceAtLeast(0)} remaining",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                    Text(
                        text = if (todayGoal?.overrideUsed == true) "Override Used (No Coins)" else "At your limit: $eligibleCoins coins",
                        fontSize = 12.sp,
                        color = if (todayGoal?.overrideUsed == true) DangerRose else LavenderLight,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Time Saved Estimate Card with Disclosed Baseline
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = LavenderLight,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Estimated $minutesSaved mins saved today",
                        fontWeight = FontWeight.Bold,
                        color = TextLight,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Disclosed baseline: based on an estimated 30s per reel. Self-reported metrics are indicative.",
                        fontSize = 11.sp,
                        color = TextMuted,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick Controls
        Text(
            text = "Active Assistant & Tools",
            color = TextLight,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        if (Settings.canDrawOverlays(context)) {
                            val serviceIntent = Intent(context, FloatingOverlayService::class.java)
                            if (overlayRunning) context.stopService(serviceIntent)
                            else {
                                context.startForegroundService(serviceIntent)
                                android.widget.Toast.makeText(context,
                                    if (trackerConnected) "Assistant started. Open Instagram to see it."
                                    else "Enable Reels Detector in Settings > Check permissions first.",
                                    android.widget.Toast.LENGTH_LONG).show()
                            }
                        } else {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }
                    },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = MintLight,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (overlayRunning) "Stop Floating Pill" else "Start Floating Pill",
                        fontWeight = FontWeight.Bold,
                        color = TextLight,
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (trackerConnected) "Detector connected" else "Detector disconnected: check permissions",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigateToFocus() },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Icon(
                        imageVector = Icons.Default.HourglassBottom,
                        contentDescription = null,
                        tint = LavenderLight,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Focus Timer",
                        fontWeight = FontWeight.Bold,
                        color = TextLight,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "25m study blocks",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigateToGoals() },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Icon(
                        imageVector = Icons.Default.TrackChanges,
                        contentDescription = null,
                        tint = MintLight,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Adjust Goal",
                        fontWeight = FontWeight.Bold,
                        color = TextLight,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Applies tomorrow",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        // Demo intervention trigger
                        val intent = Intent(context, InterventionActivity::class.java).apply {
                            putExtra(InterventionActivity.EXTRA_LIMIT, limit)
                        }
                        context.startActivity(intent)
                    },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = WarningAmber,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Test Intervention",
                        fontWeight = FontWeight.Bold,
                        color = TextLight,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Preview friction modal",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
