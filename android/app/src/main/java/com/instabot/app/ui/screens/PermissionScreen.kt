package com.instabot.app.ui.screens

import android.app.AppOpsManager
import android.content.ComponentName
import android.os.Process
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.instabot.app.service.InstagramAccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instabot.app.ui.theme.*

@Composable
fun PermissionScreen(
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    var hasUsageAccess by remember { mutableStateOf(false) }
    var hasAccessibility by remember { mutableStateOf(false) }
    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        fun refreshPermissions() {
            hasOverlay = Settings.canDrawOverlays(context)
            val service = ComponentName(context, InstagramAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            hasAccessibility = Settings.Secure.getInt(context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1 &&
                enabled.split(':').any { ComponentName.unflattenFromString(it) == service }
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            hasUsageAccess = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        refreshPermissions()
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Permissions & Compatibility",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextLight
        )
        Text(
            text = "Each permission is requested separately with full transparency. You may decline any optional permission.",
            fontSize = 13.sp,
            color = TextMuted,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        // Privacy Guarantee Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PrivacyTip,
                    contentDescription = null,
                    tint = MintLight,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Accessibility access can expose text visible inside Instagram. Insta Bot inspects limited visible labels/text locally to detect Reel changes, stores only a one-way fingerprint, and does not upload raw screen text, screenshots, passwords, or messages. Camera, microphone, contacts, and location are not requested.",
                    fontSize = 12.sp,
                    color = TextLight,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 1. Accessibility Service Card
        PermissionItemCard(
            title = "1. Reels Detector (Accessibility)",
            description = "Reads visible Instagram accessibility labels and selected text only while Instagram is in the foreground to distinguish Reels and count transitions. A short one-way fingerprint is stored on this device; raw screen text, screenshots, passwords, and messages are not uploaded. This is a digital wellbeing tool, not a disability support service.",
            isGranted = hasAccessibility,
            onGrant = { showAccessibilityDisclosure = true },
            onDecline = {
                // User may decline and use manual / time limit mode
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 2. Floating Assistant Overlay Card
        PermissionItemCard(
            title = "2. Floating Assistant (Overlay)",
            description = "Displays the compact Dynamic Island-style pill counter over Instagram so you always know your remaining allowance.",
            isGranted = hasOverlay,
            onGrant = {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                context.startActivity(intent)
            },
            onDecline = {}
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Usage Access Card
        PermissionItemCard(
            title = "3. Usage Access (App Detection)",
            description = "Checks when Instagram is in the foreground to keep the detector battery-efficient and hide the pill when other apps are open.",
            isGranted = hasUsageAccess,
            onGrant = {
                val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                context.startActivity(intent)
            },
            onDecline = {}
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MintLight)
        ) {
            Text(
                text = "Continue to Daily Goals",
                color = CharcoalBg,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
    }
    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            title = { Text("How Insta Bot uses Accessibility") },
            text = {
                Text(
                    "If you enable this service, Insta Bot can read visible accessibility labels and selected text in Instagram while Instagram is on screen. It uses this only to identify the Reels viewer and count Reel transitions. A short one-way fingerprint is stored locally. Raw screen text, screenshots, passwords and messages are not uploaded. The service does not control Instagram or perform actions for you. You can decline, or turn the service off later in Android Accessibility settings."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    context.getSharedPreferences("instabot_privacy", Context.MODE_PRIVATE)
                        .edit().putBoolean("accessibility_disclosure_accepted", true).apply()
                    showAccessibilityDisclosure = false
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) {
                    Text("I agree, continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) {
                    Text("Not now")
                }
            }
        )
    }

}

@Composable
fun PermissionItemCard(
    title: String,
    description: String,
    isGranted: Boolean,
    onGrant: () -> Unit,
    onDecline: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    color = TextLight,
                    fontSize = 14.sp
                )
                if (isGranted) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Granted",
                        tint = MintLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = description,
                fontSize = 12.sp,
                color = TextMuted,
                lineHeight = 17.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onGrant,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isGranted) CharcoalBorder else MintLight
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isGranted) "Enabled" else "Not enabled · Enable",
                        color = if (isGranted) TextMuted else CharcoalBg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onDecline,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMuted),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = "Not Now", fontSize = 12.sp)
                }
            }
        }
    }
}
