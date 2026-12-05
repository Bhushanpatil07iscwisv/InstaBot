package com.instabot.app.ui

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instabot.app.MainActivity
import com.instabot.app.data.repository.ReelsTrackerRepository
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

class InterventionActivity : ComponentActivity() {

    companion object {
        const val EXTRA_LIMIT = "EXTRA_LIMIT"
    }

    private lateinit var repository: ReelsTrackerRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = ReelsTrackerRepository.getInstance(applicationContext)

        val limit = intent.getIntExtra(EXTRA_LIMIT, 50)

        setContent {
            InterventionScreen(
                limit = limit,
                onExitInstagram = {
                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(homeIntent)
                    finish()
                },
                onOpenFocusTools = {
                    val mainIntent = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra("NAV_DESTINATION", "focus")
                    }
                    startActivity(mainIntent)
                    finish()
                },
                onConfirmOverride = {
                    lifecycleScopeLaunch {
                        repository.applyOverride()
                        finish()
                    }
                }
            )
        }
    }

    private fun lifecycleScopeLaunch(block: suspend () -> Unit) {
        lifecycleScope.launch {
            block()
        }
    }
}

@Composable
fun InterventionScreen(
    limit: Int,
    onExitInstagram: () -> Unit,
    onOpenFocusTools: () -> Unit,
    onConfirmOverride: () -> Unit
) {
    var showOverrideDialog by remember { mutableStateOf(false) }
    var countdownSeconds by remember { mutableStateOf(10) }

    LaunchedEffect(showOverrideDialog) {
        if (showOverrideDialog) {
            countdownSeconds = 10
            while (countdownSeconds > 0) {
                kotlinx.coroutines.delay(1000L)
                countdownSeconds -= 1
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6121316))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2024)),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.HourglassTop,
                    contentDescription = "Mindful Pause",
                    tint = Color(0xFF2DD4BF),
                    modifier = Modifier.size(52.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (limit == 0) "Zero-Reel Mode Active" else "Daily Limit Reached",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF8F9FA)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (limit == 0)
                        "You committed to staying away from Reels today. Take this moment to pause and protect your focus."
                    else
                        "You've reached your chosen limit of $limit reels today. Choose intention over endless scroll.",
                    fontSize = 14.sp,
                    color = Color(0xFF9CA3AF),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Primary Exit Button
                Button(
                    onClick = onExitInstagram,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2DD4BF))
                ) {
                    Text(
                        text = "Exit Instagram & Stay Focused",
                        color = Color(0xFF121316),
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Focus Tools Button
                OutlinedButton(
                    onClick = onOpenFocusTools,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFA78BFA))
                ) {
                    Text(text = "Start a 25-Min Study Session")
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Honest friction override option
                TextButton(
                    onClick = { showOverrideDialog = true }
                ) {
                    Text(
                        text = "Override limit for today",
                        color = Color(0xFF9CA3AF),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }

    if (showOverrideDialog) {
        AlertDialog(
            onDismissRequest = { showOverrideDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "Warning",
                    tint = Color(0xFFF59E0B)
                )
            },
            title = {
                Text(
                    text = "Confirm Limit Override",
                    color = Color(0xFFF8F9FA),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Overriding your limit allows you to continue browsing Instagram today, but you will forfeit all coin reward eligibility for today.",
                        color = Color(0xFFD1D5DB),
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (countdownSeconds > 0)
                            "Mindful reflection: Please wait $countdownSeconds seconds..."
                        else
                            "You may now confirm if you still wish to proceed.",
                        color = Color(0xFFA78BFA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            containerColor = Color(0xFF1E2024),
            confirmButton = {
                Button(
                    onClick = onConfirmOverride,
                    enabled = countdownSeconds == 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        disabledContainerColor = Color(0xFF4B5563)
                    )
                ) {
                    Text(
                        text = if (countdownSeconds > 0) "Wait ($countdownSeconds s)" else "Confirm Override",
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverrideDialog = false }) {
                    Text(text = "Cancel", color = Color(0xFF9CA3AF))
                }
            }
        )
    }
}
