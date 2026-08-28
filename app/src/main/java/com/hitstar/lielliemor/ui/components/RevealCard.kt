package com.hitstar.lielliemor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hitstar.lielliemor.data.model.SongModel
import com.hitstar.lielliemor.ui.theme.CardBorder
import com.hitstar.lielliemor.ui.theme.CardSurface
import com.hitstar.lielliemor.ui.theme.GoldLight
import com.hitstar.lielliemor.ui.theme.LiellieRose
import com.hitstar.lielliemor.ui.theme.LiellieSurface
import com.hitstar.lielliemor.ui.theme.MorBlue
import com.hitstar.lielliemor.ui.theme.MorBlueSurface
import com.hitstar.lielliemor.ui.theme.TextPrimary
import com.hitstar.lielliemor.ui.theme.TextSecondary
import com.hitstar.lielliemor.ui.theme.WarmGold

/**
 * Expandable card that reveals the answer to the current song's guessing challenge.
 *
 * ## Blind Mode Guarantee
 * When [isRevealed] is `false`, **no** identifying information (sender, rating, title,
 * or artist) is rendered in the Compose tree. The data is held only in [song] — it is
 * never placed in a hidden/invisible composable that could leak via accessibility APIs
 * or layout inspection.
 *
 * ## Animation
 * Reveal uses [expandVertically] + [fadeIn] with a spring curve for a satisfying
 * "unlock" feel. Collapse uses [shrinkVertically] + [fadeOut].
 *
 * @param song       The [SongModel] whose metadata is revealed. If `null`, the card
 *                   shows a loading placeholder.
 * @param isRevealed `true` → all metadata visible; `false` → fully hidden.
 * @param onRevealToggle Callback invoked when the reveal / hide button is tapped.
 * @param modifier   Standard Compose modifier.
 */
@Composable
fun RevealCard(
    song: SongModel?,
    isRevealed: Boolean,
    onRevealToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(20.dp)),
        color = CardSurface,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {

            // ── Reveal / Hide toggle button ───────────────────────────────────
            OutlinedButton(
                onClick = onRevealToggle,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (isRevealed) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = null,
                )
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text(
                    text = if (isRevealed) "Hide Answer" else "Reveal Answer",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = if (isRevealed) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                )
            }

            // ── Revealed content — only composed when isRevealed = true ───────
            AnimatedVisibility(
                visible = isRevealed,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness    = Spring.StiffnessMedium,
                    ),
                    expandFrom = Alignment.Top,
                ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
                exit = shrinkVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.padding(top = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (song == null) {
                        Text(
                            text = "Loading…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    } else {
                        // ── Sender badge ──────────────────────────────────────
                        SenderBadge(sender = song.sender)

                        // ── Rating badge ──────────────────────────────────────
                        RatingBadge(rating = song.rating)

                        Spacer(Modifier.height(4.dp))

                        // ── Song title ────────────────────────────────────────
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                        )

                        // ── Artist name ───────────────────────────────────────
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

// ── Internal badge composables ────────────────────────────────────────────────

/**
 * Colour-coded pill badge showing who sent the song.
 *
 * "Mor" → blue; "Liellie" → rose. Any other value falls back to the surface variant colour.
 */
@Composable
private fun SenderBadge(sender: String) {
    val (bgColour, textColour) = when (sender.lowercase()) {
        "mor"     -> MorBlueSurface to MorBlue
        "liellie" -> LiellieSurface to LiellieRose
        else      -> CardSurface to TextSecondary
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(bgColour)
            .border(1.dp, textColour.copy(alpha = 0.4f), RoundedCornerShape(50.dp))
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Sent by ",
            style = MaterialTheme.typography.labelLarge,
            color = textColour.copy(alpha = 0.7f),
        )
        Text(
            text = sender,
            style = MaterialTheme.typography.labelLarge,
            color = textColour,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Pill badge showing the song's rating out of 10 in warm gold.
 *
 * @param rating Integer 1–10.
 */
@Composable
private fun RatingBadge(rating: Int) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(Color(0xFF2A2010))
            .border(1.dp, WarmGold.copy(alpha = 0.4f), RoundedCornerShape(50.dp))
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Rating: ",
            style = MaterialTheme.typography.labelLarge,
            color = GoldLight.copy(alpha = 0.7f),
        )
        Text(
            text = "$rating",
            style = MaterialTheme.typography.titleMedium,
            color = WarmGold,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = " / 10",
            style = MaterialTheme.typography.labelLarge,
            color = GoldLight.copy(alpha = 0.7f),
        )
    }
}
