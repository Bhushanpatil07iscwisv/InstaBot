package com.instabot.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instabot.app.data.model.GoalType
import com.instabot.app.domain.RewardCalculator
import com.instabot.app.ui.theme.*

@Composable
fun GoalSelectionScreen(
    currentLimit: Int,
    currentGoalType: GoalType,
    onSaveGoal: (Int, GoalType) -> Unit
) {
    var selectedLimit by remember { mutableStateOf(currentLimit) }
    var selectedGoalType by remember { mutableStateOf(GoalType.REELS_COUNT) }
    val eligibleCoins = RewardCalculator.calculateEligibleCoins(selectedLimit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Daily Goals & Rewards",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextLight
        )
        Text(
            text = "Goals apply today. Changing the limit after counting starts forfeits today’s demo reward.",
            fontSize = 13.sp,
            color = TextMuted,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        // Goal Mode Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CharcoalSurface, shape = RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            Button(
                onClick = { selectedGoalType = GoalType.REELS_COUNT },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedGoalType == GoalType.REELS_COUNT) MintLight else Color.Transparent
                )
            ) {
                Text(
                    text = "Reels Limit Mode",
                    color = if (selectedGoalType == GoalType.REELS_COUNT) CharcoalBg else TextLight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = { },
                enabled = false,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedGoalType == GoalType.WHOLE_APP_TIME) LavenderLight else Color.Transparent
                )
            ) {
                Text(
                    text = "Time Mode (not ready)",
                    color = if (selectedGoalType == GoalType.WHOLE_APP_TIME) CharcoalBg else TextLight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (selectedGoalType == GoalType.WHOLE_APP_TIME) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
            ) {
                Row(modifier = Modifier.padding(14.dp)) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = LavenderLight,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Time-limit mode is not connected in this version. It may also affect messages and feed access. Note: Time-mode sessions do not earn reel-based cash rewards.",
                        fontSize = 12.sp,
                        color = TextMuted,
                        lineHeight = 16.sp
                    )
                }
            }
        } else {
            // Zero-Reel Mode Highlight
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedLimit = 0 },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selectedLimit == 0) CharcoalCard else CharcoalSurface
                ),
                border = if (selectedLimit == 0) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(MintLight)) else null
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Zero-Reel Mode (Quit Reels)",
                                fontWeight = FontWeight.Bold,
                                color = TextLight,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Badge(containerColor = MintLight) {
                                Text("Max 8,000 Coins", color = CharcoalBg, fontSize = 10.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Triggers immediate intervention when entering the Reels viewer. Eligible for 8,000 coins (₹80) after a monitored day.",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                    if (selectedLimit == 0) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = MintLight
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Select Daily Reel Limit (10 – 500)",
                color = TextLight,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Grid of limits 10 to 100 in steps of 10
            val limits = listOf(10, 20, 30, 40, 50) + (100..500 step 50).toList()
            for (chunk in limits.chunked(2)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (lim in chunk) {
                        val coins = RewardCalculator.calculateEligibleCoins(lim)
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedLimit = lim }
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedLimit == lim) CharcoalCard else CharcoalSurface
                            ),
                            border = if (selectedLimit == lim) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(MintLight)) else null
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "$lim reels/day",
                                    fontWeight = FontWeight.Bold,
                                    color = TextLight,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$coins coins (₹${RewardCalculator.formatRupees(coins)})",
                                    color = MintLight,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Transparent Reward Summary Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = LavenderLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Transparent Earnings Preview",
                        fontWeight = FontWeight.Bold,
                        color = TextLight,
                        fontSize = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "• Selected Goal: ${if (selectedLimit == 0) "Zero Reels" else "$selectedLimit reels"}\n• Reward at this limit: $eligibleCoins coins (₹${RewardCalculator.formatRupees(eligibleCoins)})\n• 30-Day Potential: ${eligibleCoins * 30} coins (₹${RewardCalculator.formatRupees(eligibleCoins * 30)})\n• Actual daily count determines the tier, only if you stay within your limit. Under 50 reels: 8,000 coins (₹80).\n• Amounts are reward previews; real payouts are not enabled.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { onSaveGoal(selectedLimit, selectedGoalType) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MintLight)
        ) {
            Text(
                text = "Apply Goal Today",
                color = CharcoalBg,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
    }
}
