package com.instabot.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.instabot.app.billing.MembershipApi
import com.instabot.app.ui.theme.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

@Composable
fun MembershipScreen() {
    val context = LocalContext.current
    val api = remember { MembershipApi(context) }
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf(api.baseUrl) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signedIn by remember { mutableStateOf(api.loggedIn()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<JSONObject?>(null) }
    fun refresh() {
        if (busy || !api.loggedIn()) return
        scope.launch {
            busy = true
            try { status = api.status(); message = "Membership status refreshed." }
            catch(e: Exception) { message = e.message ?: "Could not connect" }
            finally { busy = false; signedIn = api.loggedIn() }
        }
    }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        lifecycle.lifecycle.addObserver(observer)
        refresh()
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    Column(Modifier.fillMaxSize().background(CharcoalBg).padding(20.dp).verticalScroll(rememberScrollState())) {
        Text("Membership · Test mode", color = TextLight, fontSize = 24.sp)
        Spacer(Modifier.height(12.dp))
        Text("₹20 for your first calendar month, then ₹50 per month. Renew manually. No automatic charges or real money in this test build.", color = TextMuted)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Backend HTTPS address") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
        Button(enabled = !busy, onClick = {
            runCatching { api.configure(address); status = null; signedIn = api.loggedIn(); message = "Backend address saved." }
                .onFailure { message = it.message ?: "Invalid address" }
        }) { Text("Save backend address") }
        if (!signedIn) {
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Account email") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password (8+ characters)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(false, true).forEach { register ->
                    Button(enabled = !busy && api.baseUrl.isNotBlank(), onClick = {
                        scope.launch {
                            busy = true
                            try {
                                api.login(email.trim(), password, register); password = ""; signedIn = true
                                status = api.status(); message = "Signed in."
                            } catch(e: Exception) { message = e.message ?: "Sign-in failed" }
                            finally { busy = false; signedIn = api.loggedIn() }
                        }
                    }) { Text(if (register) "Create account" else "Sign in") }
                }
            }
        } else {
            val active = status?.optBoolean("active") == true
            val expiry = status?.optLong("expiresAt", 0) ?: 0L
            Spacer(Modifier.height(16.dp))
            Text(if (active) "Test membership active" else "No active test membership", color = if (active) MintLight else TextLight, fontSize = 20.sp)
            if (expiry > 0) Text("Paid through: " + DateFormat.getDateTimeInstance().format(Date(expiry)), color = TextMuted)
            Button(enabled = !busy, onClick = { refresh() }) { Text("Refresh membership") }
            Button(enabled = !busy && status?.optBoolean("configured") == true, onClick = {
                scope.launch {
                    busy = true
                    try {
                        val url = api.checkout()
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        message = "Complete the test checkout in your browser, then return and refresh."
                    } catch(e: Exception) { message = e.message ?: "Could not open checkout" }
                    finally { busy = false }
                }
            }) { Text("${if (active) "Extend" else "Start"} month · ₹${(status?.optInt("nextPricePaise", 2000) ?: 2000) / 100}") }
            if (status?.optBoolean("configured") == false) Text("Test checkout needs Razorpay test keys configured on the backend.", color = WarningAmber)
            TextButton(enabled = !busy, onClick = { api.logout(); signedIn = false; status = null; message = "Signed out." }) { Text("Sign out") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(message, color = TextLight, modifier = Modifier.padding(vertical = 12.dp))
        Text("Closing checkout does not activate membership. Only verified captured test payments count. Local demo reward coins are separate and are not cash payouts. Membership currently records payment status; local tracking remains available during testing.", color = TextMuted)
    }
}
