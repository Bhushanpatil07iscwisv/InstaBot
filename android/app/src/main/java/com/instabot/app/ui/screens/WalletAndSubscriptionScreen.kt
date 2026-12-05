package com.instabot.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instabot.app.data.model.LedgerEntry
import com.instabot.app.domain.RewardCalculator
import com.instabot.app.ui.theme.*

@Composable
fun WalletScreen(
    walletBalance: Int,
    ledgerEntries: List<LedgerEntry>,
    onTriggerRedemption: (Int) -> Unit
) {
    val balanceRupees = RewardCalculator.formatRupees(walletBalance)
    val minRedemption = RewardCalculator.MINIMUM_REDEMPTION_COINS
    val canRedeem = walletBalance >= minRedemption
    var showRedeemDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Wallet & Rewards",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextLight
        )
        Text(
            text = "1,000 coins = ₹10 (1 coin = 1 paise). Local demo balance only; not redeemable cash.",
            fontSize = 13.sp,
            color = TextMuted,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        // Balance Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "Local Demo Balance", fontSize = 12.sp, color = TextMuted)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$walletBalance Coins",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MintLight
                )
                Text(
                    text = "≈ ₹$balanceRupees",
                    fontSize = 15.sp,
                    color = TextLight,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { showRedeemDialog = true },
                    enabled = false,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintLight,
                        disabledContainerColor = CharcoalBorder
                    )
                ) {
                    Text(
                        text = "Cash redemption not connected",
                        color = if (canRedeem) CharcoalBg else TextMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Daily reward tiers: 500 reels = 1,000 coins; 450 = 1,500; 400 = 2,000; 350 = 2,500; 300 = 3,000; 250 = 3,500; 200 = 4,000; 150 = 4,500; 100 = 5,000; 50 = 5,500; under 50 = 8,000. Cash payouts are not live.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Ledger History
        Text(
            text = "Append-Only Transaction History",
            color = TextLight,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (ledgerEntries.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No ledger entries yet. Daily rewards will appear once each eligible day closes.",
                        color = TextMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            ledgerEntries.forEach { entry ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = entry.description, fontWeight = FontWeight.Bold, color = TextLight, fontSize = 13.sp)
                            Text(text = "${entry.rewardDate} • Status: ${entry.status}", color = TextMuted, fontSize = 11.sp)
                        }

                        Text(
                            text = if (entry.coins >= 0) "+${entry.coins} coins" else "${entry.coins} coins",
                            fontWeight = FontWeight.Bold,
                            color = if (entry.coins >= 0) MintLight else DangerRose,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }

    if (showRedeemDialog) {
        AlertDialog(
            onDismissRequest = { showRedeemDialog = false },
            title = { Text("Sandbox Payout Request", color = TextLight, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Requesting redemption of 1,000 coins (₹10.00). In version one, this simulates an atomic UPI sandbox transfer with server-controlled coin reservation.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRedeemDialog = false
                        onTriggerRedemption(1000)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintLight)
                ) {
                    Text("Confirm Sandbox Transfer", color = CharcoalBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRedeemDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            },
            containerColor = CharcoalSurface
        )
    }
}

@Composable
fun SubscriptionScreen() { MembershipScreen() }

@Composable
fun SubscriptionFeatureItem(text: String) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = MintLight,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = text, color = TextLight, fontSize = 12.sp)
    }
}
