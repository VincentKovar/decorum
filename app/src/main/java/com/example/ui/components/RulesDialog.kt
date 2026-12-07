package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun RulesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.primary,
        title = {
            Text(
                text = stringResource(R.string.how_to_play),
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RuleSection(
                    heading = "1. The Four Houses & Decree Suit",
                    body = "Each of the 3 rounds deals 7 cards per player from a 52-card deck across Velvet (♠), Gilt (♦), Sage (♣), and Slate (♥). One card is turned face-up to establish the round's Decree (Trump) Suit."
                )
                RuleSection(
                    heading = "2. Poise Bidding",
                    body = "Before playing, each player declares a Poise Bid (0 to 7) predicting the exact number of tricks they will win this round."
                )
                RuleSection(
                    heading = "3. Following Suit & Winning Tricks",
                    body = "Players must follow the Lead Suit if they hold one. Otherwise, any card may be played—including the Decree Trump Suit, which beats all non-Decree cards. Highest rank wins the trick and leads next."
                )
                RuleSection(
                    heading = "4. Harmony Equal-Rank Bonus",
                    body = "Play a card matching the exact rank of the card immediately before yours in a trick to trigger a Harmony flourish (+1 Prestige at round end)."
                )
                RuleSection(
                    heading = "5. Prestige Scoring",
                    body = "• +1 Prestige per trick won\n• +4 Poise Bonus for hitting your exact bid\n• -1 Penalty if you bid 0 and take tricks\n• Highest Prestige after 3 rounds wins the Crown of Decorum."
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Got It")
            }
        }
    )
}

@Composable
private fun RuleSection(heading: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
