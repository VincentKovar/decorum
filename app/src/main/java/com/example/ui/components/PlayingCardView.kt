package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DecorumCard
import com.example.model.DecorumSuit
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.IvoryParchment
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.SuitGiltAmber
import com.example.ui.theme.SuitSageTeal
import com.example.ui.theme.SuitSlateIndigo
import com.example.ui.theme.SuitVelvetCrimson
import com.example.ui.theme.WarmCream

fun DecorumSuit.accentColor(): Color = when (this) {
    DecorumSuit.VELVET -> SuitVelvetCrimson
    DecorumSuit.GILT -> SuitGiltAmber
    DecorumSuit.SAGE -> SuitSageTeal
    DecorumSuit.SLATE -> SuitSlateIndigo
}

@Composable
fun PlayingCardView(
    card: DecorumCard,
    modifier: Modifier = Modifier,
    faceDown: Boolean = false,
    isPlayable: Boolean = true,
    isSelected: Boolean = false,
    isHighlighted: Boolean = false,
    shakeTrigger: Int = 0,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val density = LocalDensity.current.density

    val flipRotation by animateFloatAsState(
        targetValue = if (faceDown) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "card_flip"
    )

    val scale by animateFloatAsState(
        targetValue = when {
            isSelected -> 1.09f
            isHighlighted -> 1.04f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = 380f
        ),
        label = "card_scale"
    )

    val liftOffset by animateDpAsState(
        targetValue = if (isSelected) (-18).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = 0.6f,
            stiffness = 400f
        ),
        label = "card_lift"
    )

    val cardAlpha by animateFloatAsState(
        targetValue = if (isPlayable) 1f else 0.52f,
        animationSpec = tween(220),
        label = "card_alpha"
    )

    val shakeX = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            val offsets = listOf(-12f, 12f, -8f, 8f, -4f, 0f)
            for (target in offsets) {
                shakeX.animateTo(target, tween(38))
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "playable_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    val suitColor = card.suit.accentColor()
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isHighlighted -> BurnishedGold.copy(alpha = pulseAlpha)
        else -> suitColor.copy(alpha = 0.35f)
    }

    val shape = RoundedCornerShape(if (compact) 10.dp else 14.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .offset(y = liftOffset)
            .graphicsLayer {
                this.rotationY = flipRotation
                this.scaleX = scale
                this.scaleY = scale
                this.translationX = shakeX.value
                this.alpha = cardAlpha
                this.cameraDistance = 12f * density
            }
            .shadow(
                elevation = if (isSelected) 16.dp else 6.dp,
                shape = shape,
                ambientColor = BurnishedGold.copy(alpha = 0.3f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = suitColor),
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
    ) {
        if (flipRotation <= 90f) {
            // Card Front (Ivory Parchment with Art Deco Inlay)
            Surface(
                color = IvoryParchment,
                shape = shape,
                border = BorderStroke(
                    width = if (isSelected || isHighlighted) 2.dp else 1.dp,
                    color = borderColor
                ),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (compact) 4.dp else 6.dp)
                        .border(
                            width = 0.8.dp,
                            color = suitColor.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(if (compact) 6.dp else 9.dp)
                        )
                        .padding(if (compact) 3.dp else 5.dp)
                ) {
                    // Top-left index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            text = card.rankLabel,
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 13.sp else 17.sp,
                            lineHeight = if (compact) 14.sp else 18.sp,
                            color = suitColor
                        )
                        Text(
                            text = card.suit.symbol,
                            fontSize = if (compact) 11.sp else 14.sp,
                            lineHeight = if (compact) 12.sp else 15.sp,
                            color = suitColor
                        )
                    }

                    // Center Art Deco medallion + suit emblem
                    Box(
                        modifier = Modifier.align(Alignment.Center),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier.size(if (compact) 28.dp else 44.dp)
                        ) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val r = size.minDimension / 2f
                            val diamond = Path().apply {
                                moveTo(cx, cy - r)
                                lineTo(cx + r * 0.82f, cy)
                                lineTo(cx, cy + r)
                                lineTo(cx - r * 0.82f, cy)
                                close()
                            }
                            drawPath(
                                path = diamond,
                                color = WarmCream
                            )
                            drawPath(
                                path = diamond,
                                color = suitColor.copy(alpha = 0.45f),
                                style = Stroke(width = 1.6f)
                            )
                        }
                        Text(
                            text = card.suit.symbol,
                            fontSize = if (compact) 16.sp else 24.sp,
                            color = suitColor
                        )
                    }

                    // Bottom-right mirrored index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .graphicsLayer { rotationZ = 180f }
                    ) {
                        Text(
                            text = card.rankLabel,
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 13.sp else 17.sp,
                            lineHeight = if (compact) 14.sp else 18.sp,
                            color = suitColor
                        )
                        Text(
                            text = card.suit.symbol,
                            fontSize = if (compact) 11.sp else 14.sp,
                            lineHeight = if (compact) 12.sp else 15.sp,
                            color = suitColor
                        )
                    }
                }
            }
        } else {
            // Card Back (Art Deco Gold Filigree on Deep Emerald)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.rotationY = 180f }
                    .background(InkCharcoal)
                    .border(1.5.dp, BurnishedGold.copy(alpha = 0.7f), shape)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_card_back_pattern_1796680439203),
                    contentDescription = "Playing card back",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun CardBackMiniStack(
    cardCount: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy((-14).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val visible = cardCount.coerceIn(0, 5)
        repeat(visible) { idx ->
            Box(
                modifier = Modifier
                    .size(width = 22.dp, height = 31.dp)
                    .graphicsLayer { rotationZ = (idx - visible / 2f) * 4f }
                    .clip(RoundedCornerShape(4.dp))
                    .border(0.8.dp, BurnishedGold.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_card_back_pattern_1796680439203),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun DecreeSuitBadge(
    suit: DecorumSuit?,
    modifier: Modifier = Modifier
) {
    if (suit == null) return
    val color = suit.accentColor()
    Surface(
        color = IvoryParchment,
        border = BorderStroke(1.5.dp, BurnishedGold),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = suit.symbol,
                fontSize = 15.sp,
                color = color
            )
            Text(
                text = "Decree: ${suit.displayName}",
                style = MaterialTheme.typography.labelLarge,
                color = InkCharcoal
            )
        }
    }
}
