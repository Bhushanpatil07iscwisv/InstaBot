package com.instabot.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.instabot.app.data.repository.ReelsTrackerRepository
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instabot.app.data.model.DiagnosticLog
import com.instabot.app.data.model.InstagramSurface
import com.instabot.app.ui.theme.*

@Composable
fun DiagnosticsAndFeasibilityScreen(
    currentSurface: InstagramSurface,
    isInstagramInForeground: Boolean,
    diagnostics: List<DiagnosticLog>,
    detectedCount: Int,
    onSimulateTransition: (String) -> Unit
) {
    var manualLabelCount by remember { mutableStateOf(0) }
    val trackerConnected by ReelsTrackerRepository.getInstance(LocalContext.current).trackerConnected.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Diagnostics & Feasibility Lab",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextLight
        )
        Text(
            text = "Compare live detector accuracy against manually labelled test sessions",
            fontSize = 13.sp,
            color = TextMuted,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        // Live Engine Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "Detector Engine Status", fontWeight = FontWeight.Bold, color = TextLight, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Instagram Foreground:", color = TextMuted, fontSize = 12.sp)
                    Text(
                        text = if (isInstagramInForeground) "Active (com.instagram.android)" else "Inactive",
                        color = if (isInstagramInForeground) MintLight else TextMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Classified Surface:", color = TextMuted, fontSize = 12.sp)
                    Text(text = currentSurface.name, color = LavenderLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Detection Status:", color = TextMuted, fontSize = 12.sp)
                    Text(text = if (trackerConnected) "Connected" else "Disconnected", color = if (trackerConnected) MintLight else WarningAmber, fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Ground Truth vs Detector Benchmark Tool
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "Feasibility Benchmark Session", fontWeight = FontWeight.Bold, color = TextLight, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Today’s Count comes from the stored daily counter. Simulation adds one test reel and forfeits today’s demo reward.",
                    fontSize = 12.sp,
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = CharcoalCard)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "Manual Count", fontSize = 11.sp, color = TextMuted)
                            Text(text = "$manualLabelCount", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TextLight)
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = CharcoalCard)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "Today’s Count", fontSize = 11.sp, color = TextMuted)
                            Text(text = "$detectedCount", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MintLight)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { manualLabelCount++ },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LavenderLight)
                    ) {
                        Text(text = "+1 Manual Ground Truth", color = CharcoalBg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            onSimulateTransition("sim_sig_${System.currentTimeMillis() % 1000}")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintLight)
                    ) {
                        Text(text = "Simulate Transition", color = CharcoalBg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Live Diagnostic Event Logs
        Text(
            text = "Recent Diagnostic Telemetry",
            color = TextLight,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (diagnostics.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(text = "No diagnostic events logged yet.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else {
            diagnostics.take(15).forEach { log ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = log.eventType, fontWeight = FontWeight.Bold, color = LavenderLight, fontSize = 12.sp)
                            Text(text = log.confidence, color = if (log.confidence == "HIGH") MintLight else WarningAmber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = log.details, color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
