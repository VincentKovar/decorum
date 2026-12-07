package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ChatMessage
import com.example.model.DecorumCard
import com.example.model.DecorumEngine
import com.example.model.DecorumSuit
import com.example.model.Match
import com.example.model.MatchStatus
import com.example.model.TableCardEntry
import com.example.ui.MatchViewModel
import com.example.ui.SoloGameViewModel
import com.example.ui.UiState
import com.example.ui.components.CardBackMiniStack
import com.example.ui.components.DecreeSuitBadge
import com.example.ui.components.EmojiChatSheet
import com.example.ui.components.PlayingCardView
import com.example.ui.components.RulesDialog
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.EmeraldTable
import com.example.ui.theme.EmeraldVoid
import kotlinx.coroutines.delay

@Composable
fun GameTableScreen(
    viewModel: MatchViewModel,
    currentUserId: String,
    fallbackDisplayName: String,
    onExitToLobby: () -> Unit
) {
    val matchState by viewModel.matchState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    GameTableScaffold(
        matchState = matchState,
        messagesState = messagesState,
        isSubmitting = isSubmitting,
        errorBanner = errorBanner,
        currentUserId = currentUserId,
        fallbackDisplayName = fallbackDisplayName,
        exitLabel = "Return to Salon Hub",
        onClearError = { viewModel.clearError() },
        onToggleReady = { viewModel.toggleReady() },
        onAddAutomaton = { viewModel.addAutomaton() },
        onStartMatch = { viewModel.startGame() },
        onLeaveOrClose = { isHost ->
            viewModel.leaveOrCloseLobby(isHost = isHost, onLeft = onExitToLobby)
        },
        onSubmitBid = { bid -> viewModel.submitBid(bid) },
        onPlayCard = { code -> viewModel.playCard(code) },
        onNextRound = { viewModel.advanceNextRound() },
        onSendMessage = { senderName, text, emoji, memberUids ->
            viewModel.sendChatMessage(senderName, text, emoji, memberUids)
        },
        onPlayAgain = null,
        onExit = onExitToLobby
    )
}

@Composable
fun SoloGameScreen(
    viewModel: SoloGameViewModel,
    onExitToWelcome: () -> Unit
) {
    val matchState by viewModel.matchState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    GameTableScaffold(
        matchState = matchState,
        messagesState = messagesState,
        isSubmitting = isSubmitting,
        errorBanner = errorBanner,
        currentUserId = SoloGameViewModel.LOCAL_PLAYER_ID,
        fallbackDisplayName = "You",
        exitLabel = "Back to Salon Hub",
        onClearError = { viewModel.clearError() },
        onToggleReady = {},
        onAddAutomaton = {},
        onStartMatch = {},
        onLeaveOrClose = { onExitToWelcome() },
        onSubmitBid = { bid -> viewModel.submitBid(bid) },
        onPlayCard = { code -> viewModel.playCard(code) },
        onNextRound = { viewModel.advanceNextRound() },
        onSendMessage = { _, text, emoji, _ ->
            viewModel.sendChatMessage(text, emoji)
        },
        onPlayAgain = { viewModel.restartSameTable() },
        onExit = onExitToWelcome
    )
}

@Composable
private fun GameTableScaffold(
    matchState: UiState<Match?>,
    messagesState: UiState<List<ChatMessage>>,
    isSubmitting: Boolean,
    errorBanner: String?,
    currentUserId: String,
    fallbackDisplayName: String,
    exitLabel: String,
    onClearError: () -> Unit,
    onToggleReady: () -> Unit,
    onAddAutomaton: () -> Unit,
    onStartMatch: () -> Unit,
    onLeaveOrClose: (isHost: Boolean) -> Unit,
    onSubmitBid: (Int) -> Unit,
    onPlayCard: (String) -> Unit,
    onNextRound: () -> Unit,
    onSendMessage: (senderName: String, text: String, reactionEmoji: String?, memberUids: List<String>) -> Unit,
    onPlayAgain: (() -> Unit)?,
    onExit: () -> Unit
) {
    BackHandler { onExit() }

    val snackbarHostState = remember { SnackbarHostState() }
    var showChatSheet by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var seenMessageCount by remember { mutableIntStateOf(0) }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(showChatSheet, messages.size) {
        if (showChatSheet) {
            seenMessageCount = messages.size
        }
    }
    val unreadCount = if (showChatSheet) 0 else (messages.size - seenMessageCount).coerceAtLeast(0)

    LaunchedEffect(errorBanner) {
        val msg = errorBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearError()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(EmeraldTable, EmeraldVoid),
                        radius = 1200f
                    )
                )
                .drawBehind {
                    val inset = 12.dp.toPx()
                    drawRoundRect(
                        color = BurnishedGold.copy(alpha = 0.22f),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
                .padding(innerPadding)
        ) {
            when (val state = matchState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onExit) {
                            Text(exitLabel)
                        }
                    }
                }
                is UiState.Success -> {
                    val match = state.data
                    if (match == null) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "This salon table has been closed.",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(onClick = onExit) {
                                Text(exitLabel)
                            }
                        }
                    } else {
                        val myName = match.playerNames[currentUserId] ?: fallbackDisplayName
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                                .align(Alignment.TopCenter)
                        ) {
                            TableTopBar(
                                match = match,
                                unreadCount = unreadCount,
                                onBack = onExit,
                                onOpenRules = { showRules = true },
                                onOpenChat = {
                                    seenMessageCount = messages.size
                                    showChatSheet = true
                                }
                            )

                            when (match.parsedStatus) {
                                MatchStatus.WAITING -> WaitingLobbyContent(
                                    match = match,
                                    currentUserId = currentUserId,
                                    isSubmitting = isSubmitting,
                                    onToggleReady = onToggleReady,
                                    onAddAutomaton = onAddAutomaton,
                                    onStartMatch = onStartMatch,
                                    onLeaveOrClose = {
                                        onLeaveOrClose(match.hostUid == currentUserId)
                                    }
                                )
                                MatchStatus.BIDDING,
                                MatchStatus.PLAYING -> ActiveCardTableContent(
                                    match = match,
                                    currentUserId = currentUserId,
                                    isSubmitting = isSubmitting,
                                    onSubmitBid = onSubmitBid,
                                    onPlayCard = onPlayCard,
                                    onIllegalTapHint = {}
                                )
                                MatchStatus.ROUND_SUMMARY -> RoundSummaryContent(
                                    match = match,
                                    currentUserId = currentUserId,
                                    isSubmitting = isSubmitting,
                                    onNextRound = onNextRound
                                )
                                MatchStatus.FINISHED -> MatchFinishedContent(
                                    match = match,
                                    currentUserId = currentUserId,
                                    exitLabel = exitLabel,
                                    onPlayAgain = onPlayAgain,
                                    onReturnToLobby = onExit
                                )
                            }
                        }

                        if (showChatSheet) {
                            EmojiChatSheet(
                                messages = messages,
                                currentUserId = currentUserId,
                                onSendMessage = { text, emoji ->
                                    onSendMessage(myName, text, emoji, match.memberUids)
                                },
                                onDismiss = { showChatSheet = false }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRules) {
        RulesDialog(onDismiss = { showRules = false })
    }
}

@Composable
private fun TableTopBar(
    match: Match,
    unreadCount: Int,
    onBack: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenChat: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("table_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to lobby",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column {
                Text(
                    text = match.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = match.roomCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (match.parsedStatus != MatchStatus.WAITING) {
                        Text(
                            text = "Round ${match.roundNumber}/${match.maxRounds}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenRules,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "Decorum rules",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenChat,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("open_chat_button")
            ) {
                BadgedBox(
                    badge = {
                        if (unreadCount > 0) {
                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                Text(
                                    text = unreadCount.coerceAtMost(9).toString(),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Open emoji chat",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun WaitingLobbyContent(
    match: Match,
    currentUserId: String,
    isSubmitting: Boolean,
    onToggleReady: () -> Unit,
    onAddAutomaton: () -> Unit,
    onStartMatch: () -> Unit,
    onLeaveOrClose: () -> Unit
) {
    val isHost = match.hostUid == currentUserId
    val isReady = currentUserId in match.readyUids
    val hasRoom = match.seatOrder.size < match.maxPlayers

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Room Code Showcase
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "SALON ROOM CODE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = match.roomCode,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (match.publicRoom) {
                        "Public Table • Open in Matchmaking & Lobbies"
                    } else {
                        "Private Table • Share code with friends"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Text(
            text = "Seated Players (${match.seatOrder.size}/${match.maxPlayers})",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            match.seatOrder.forEach { seatId ->
                val name = match.playerNames[seatId] ?: "Player"
                val seatReady = seatId in match.readyUids
                val isBot = DecorumEngine.isBotSeat(seatId)

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (seatReady) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.outline
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isBot) {
                                        Icon(
                                            Icons.Filled.SmartToy,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = name.firstOrNull()?.uppercase() ?: "P",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            Column {
                                Text(
                                    text = if (seatId == currentUserId) "$name (You)" else name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        seatId == match.hostUid -> "Table Host"
                                        isBot -> "Automaton Opponent"
                                        else -> "Guest"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (seatReady) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Ready",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        if (isHost && hasRoom) {
            OutlinedButton(
                onClick = onAddAutomaton,
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("add_automaton_button"),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
            ) {
                Icon(Icons.Filled.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Seat Automaton Opponent")
            }
        }

        if (isHost) {
            Button(
                onClick = onStartMatch,
                enabled = !isSubmitting && match.seatOrder.size >= 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("start_match_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (match.seatOrder.size >= 2) {
                        "Deal Round 1"
                    } else {
                        "Need 2+ Players or an Automaton"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        } else {
            Button(
                onClick = onToggleReady,
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(if (isReady) "Marked Ready ✓" else "Ready Up")
            }
        }

        TextButton(
            onClick = onLeaveOrClose,
            enabled = !isSubmitting,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                text = if (isHost) "Close Table" else "Leave Table",
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun ActiveCardTableContent(
    match: Match,
    currentUserId: String,
    isSubmitting: Boolean,
    onSubmitBid: (Int) -> Unit,
    onPlayCard: (String) -> Unit,
    onIllegalTapHint: (String) -> Unit
) {
    val myHand = remember(match.hands, currentUserId) {
        match.hands[currentUserId].orEmpty().mapNotNull { DecorumCard.fromCode(it) }
    }
    val playableCodes = remember(match.hands, match.leadSuit, currentUserId) {
        DecorumEngine.playableCardCodes(match.hands[currentUserId].orEmpty(), match.leadSuit)
    }

    val isMyTurn = match.currentTurnSeatId == currentUserId
    val status = match.parsedStatus
    val decreeSuit = DecorumSuit.fromWire(match.decreeSuit)
    val decreeCard = DecorumCard.fromCode(match.decreeCardCode)

    // Selected card for 2-tap / lift-preview confirmation
    var selectedCardCode by remember(match.trickNumber, match.roundNumber, currentUserId) {
        mutableStateOf<String?>(null)
    }
    var shakeCardCode by remember { mutableStateOf<String?>(null) }
    var shakeCount by remember { mutableIntStateOf(0) }
    var localHint by remember { mutableStateOf<String?>(null) }

    // Capture resolving trick briefly so players see the final card land before sweeping away
    var prevTrickCards by remember { mutableStateOf<List<TableCardEntry>>(emptyList()) }
    var prevTrickNum by remember { mutableIntStateOf(match.trickNumber.toInt()) }
    var showcaseCards by remember { mutableStateOf<List<TableCardEntry>?>(null) }

    val currentTableCards = match.parsedTableCards()
    LaunchedEffect(match.trickNumber, currentTableCards) {
        val tNum = match.trickNumber.toInt()
        if (tNum > prevTrickNum && prevTrickCards.isNotEmpty()) {
            showcaseCards = prevTrickCards
            prevTrickNum = tNum
            delay(1050L)
            showcaseCards = null
        } else {
            prevTrickNum = tNum
        }
        if (currentTableCards.isNotEmpty()) {
            prevTrickCards = currentTableCards
        }
    }

    LaunchedEffect(localHint) {
        if (localHint != null) {
            delay(1800L)
            localHint = null
        }
    }

    // Rotate seats so opponents appear cleanly across the top
    val mySeatIdx = match.seatOrder.indexOf(currentUserId).coerceAtLeast(0)
    val opponents = remember(match.seatOrder, mySeatIdx) {
        if (match.seatOrder.size <= 1) emptyList()
        else (1 until match.seatOrder.size).map { offset ->
            match.seatOrder[(mySeatIdx + offset) % match.seatOrder.size]
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Opponent Seats Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            opponents.forEach { seatId ->
                val isTurn = match.currentTurnSeatId == seatId
                val seatName = match.playerNames[seatId] ?: "Player"
                val bid = match.bids[seatId] ?: -1L
                val won = match.tricksWon[seatId] ?: 0L
                val score = match.scores[seatId] ?: 0L
                val handCount = match.hands[seatId]?.size ?: 0

                val borderColor by animateColorAsState(
                    targetValue = if (isTurn) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                    },
                    label = "seat_border"
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                    border = BorderStroke(if (isTurn) 2.dp else 1.dp, borderColor),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = seatName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${score}★",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bidText = if (bid >= 0) "Tricks $won/$bid" else "Bidding…"
                            Text(
                                text = bidText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CardBackMiniStack(cardCount = handCount)
                        }
                    }
                }
            }
        }

        // 2. Center Felt: Decree Trump, Trick Area & Status Banner
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DecreeSuitBadge(suit = decreeSuit)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "Trick ${match.trickNumber + 1}/7",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Animated Table Note
            AnimatedContent(
                targetState = localHint ?: match.lastTrickNote,
                transitionSpec = { (fadeIn() + slideInVertically { -it / 3 }) togetherWith fadeOut() },
                label = "trick_note"
            ) { note ->
                if (note.isNotBlank()) {
                    Surface(
                        color = if (note.contains("Harmony", ignoreCase = true)) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (note.contains("Harmony", ignoreCase = true)) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            }
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (note.contains("Harmony", ignoreCase = true)) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Center Trick Cards + Decree Card
            val displayEntries = showcaseCards ?: currentTableCards
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp),
                contentAlignment = Alignment.Center
            ) {
                if (displayEntries.isEmpty()) {
                    // Show Decree card & invite lead
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (decreeCard != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                PlayingCardView(
                                    card = decreeCard,
                                    modifier = Modifier.size(width = 72.dp, height = 102.dp),
                                    isHighlighted = true,
                                    compact = true
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Decree Card",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isMyTurn) 0.7f else 0.25f)
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.size(width = 140.dp, height = 102.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                val turnName = match.playerNames[match.currentTurnSeatId] ?: "Player"
                                Text(
                                    text = when {
                                        status == MatchStatus.BIDDING && isMyTurn -> "Declare your Poise Bid below"
                                        status == MatchStatus.BIDDING -> "$turnName is bidding…"
                                        isMyTurn -> "Your lead!\nTap a card to play"
                                        else -> "Waiting for $turnName…"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMyTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-8).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        displayEntries.forEachIndexed { idx, entry ->
                            val tilt = (idx - (displayEntries.size - 1) / 2f) * 5f
                            val isShowcaseWinner = showcaseCards != null && entry.seatId == match.lastTrickWinnerSeatId
                            AnimatedVisibility(
                                visible = true,
                                enter = scaleIn(
                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                ) + fadeIn()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.graphicsLayer { rotationZ = tilt }
                                ) {
                                    PlayingCardView(
                                        card = entry.card,
                                        modifier = Modifier.size(width = 86.dp, height = 122.dp),
                                        isHighlighted = isShowcaseWinner
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (entry.seatId == currentUserId) "You"
                                        else (match.playerNames[entry.seatId] ?: "").take(10),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isShowcaseWinner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Turn Action Banner / Poise Bid Picker / My Score Strip
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (status == MatchStatus.BIDDING && isMyTurn) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Declare Your Poise Bid (Target Tricks)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            (0..myHand.size.coerceAtMost(DecorumEngine.CARDS_PER_HAND)).forEach { bidVal ->
                                Button(
                                    onClick = { onSubmitBid(bidVal) },
                                    enabled = !isSubmitting,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("bid_button_$bidVal"),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                ) {
                                    Text(
                                        text = bidVal.toString(),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (status == MatchStatus.PLAYING && isMyTurn && selectedCardCode != null) {
                val selectedCard = DecorumCard.fromCode(selectedCardCode!!)
                if (selectedCard != null) {
                    Button(
                        onClick = {
                            val code = selectedCard.code
                            selectedCardCode = null
                            onPlayCard(code)
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("confirm_play_card_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text("Play ${selectedCard.shortLabel} to Felt", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            // Player HUD Bar
            val myBid = match.bids[currentUserId] ?: -1L
            val myTricks = match.tricksWon[currentUserId] ?: 0L
            val myScore = match.scores[currentUserId] ?: 0L
            val myHarmony = match.harmonyBonus[currentUserId] ?: 0L
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                border = BorderStroke(
                    width = if (isMyTurn) 2.dp else 1.dp,
                    color = if (isMyTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isMyTurn) "YOUR TURN" else "Your Hand",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isMyTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (myBid >= 0) "Tricks $myTricks/$myBid" else "Bid pending",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (myHarmony > 0) {
                        Text(
                            text = "+$myHarmony Harmony",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(
                        text = "$myScore Prestige",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 4. Player Hand Fan
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                if (myHand.isEmpty()) {
                    Text(
                        text = "Hand complete",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    val cardWidth = 76.dp
                    val cardHeight = 110.dp
                    val count = myHand.size
                    val availableWidth = maxWidth - 16.dp
                    val totalRaw = cardWidth * count
                    val step = if (count <= 1) {
                        0.dp
                    } else if (totalRaw <= availableWidth) {
                        cardWidth + 6.dp
                    } else {
                        ((availableWidth - cardWidth) / (count - 1)).coerceAtLeast(34.dp)
                    }
                    val totalSpan = cardWidth + step * (count - 1)
                    val startOffset = -totalSpan / 2 + cardWidth / 2

                    Box(modifier = Modifier.fillMaxSize()) {
                        myHand.forEachIndexed { index, card ->
                            val canPlayCard = status == MatchStatus.PLAYING &&
                                isMyTurn &&
                                !isSubmitting &&
                                card.code in playableCodes
                            val isDimmed = status == MatchStatus.PLAYING &&
                                isMyTurn &&
                                card.code !in playableCodes
                            val isSelected = selectedCardCode == card.code
                            val archRatio = if (count > 1) {
                                (index - (count - 1) / 2f) / ((count - 1) / 2f)
                            } else 0f
                            val archY = (archRatio * archRatio * 8f).dp
                            val archTilt = archRatio * 6f
                            val xOffset = startOffset + step * index

                            PlayingCardView(
                                card = card,
                                isPlayable = !isDimmed,
                                isSelected = isSelected,
                                isHighlighted = canPlayCard && !isSelected,
                                shakeTrigger = if (shakeCardCode == card.code) shakeCount else 0,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(x = xOffset, y = archY)
                                    .size(width = cardWidth, height = cardHeight)
                                    .graphicsLayer { rotationZ = if (isSelected) 0f else archTilt }
                                    .testTag("hand_card_${card.code}"),
                                onClick = {
                                    if (status != MatchStatus.PLAYING || !isMyTurn || isSubmitting) {
                                        return@PlayingCardView
                                    }
                                    if (card.code !in playableCodes) {
                                        shakeCardCode = card.code
                                        shakeCount++
                                        val lead = DecorumSuit.fromWire(match.leadSuit)
                                        localHint = if (lead != null) {
                                            "Must follow Lead Suit: ${lead.displayName} ${lead.symbol}"
                                        } else {
                                            "Cannot play this card right now"
                                        }
                                        onIllegalTapHint(localHint!!)
                                    } else if (selectedCardCode == card.code) {
                                        selectedCardCode = null
                                        onPlayCard(card.code)
                                    } else {
                                        selectedCardCode = card.code
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundSummaryContent(
    match: Match,
    currentUserId: String,
    isSubmitting: Boolean,
    onNextRound: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Round ${match.roundNumber} Complete",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = match.lastTrickNote,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        ScoreboardCard(match = match, currentUserId = currentUserId)

        Button(
            onClick = onNextRound,
            enabled = !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("next_round_button")
        ) {
            Text(
                text = "Deal Round ${match.roundNumber + 1} of ${match.maxRounds}",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun MatchFinishedContent(
    match: Match,
    currentUserId: String,
    exitLabel: String,
    onPlayAgain: (() -> Unit)?,
    onReturnToLobby: () -> Unit
) {
    val winnerName = match.playerNames[match.winnerSeatId] ?: "Champion"
    val iWon = match.winnerSeatId == currentUserId

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = "Winner trophy",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Text(
            text = if (iWon) "Crown of Decorum!" else "$winnerName Wins!",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )

        Text(
            text = match.lastTrickNote,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        ScoreboardCard(match = match, currentUserId = currentUserId)

        if (onPlayAgain != null) {
            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("play_again_solo_button")
            ) {
                Text("Play Again", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(
                onClick = onReturnToLobby,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("return_to_lobby_button")
            ) {
                Text(exitLabel, style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Button(
                onClick = onReturnToLobby,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("return_to_lobby_button")
            ) {
                Text(exitLabel, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun ScoreboardCard(
    match: Match,
    currentUserId: String
) {
    val ranked = match.seatOrder.sortedByDescending { match.scores[it] ?: 0L }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Salon Standings",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            ranked.forEachIndexed { idx, seatId ->
                val name = match.playerNames[seatId] ?: "Player"
                val score = match.scores[seatId] ?: 0L
                val bid = match.bids[seatId] ?: 0L
                val tricks = match.tricksWon[seatId] ?: 0L
                val harmony = match.harmonyBonus[seatId] ?: 0L
                val exactPoise = bid == tricks

                Surface(
                    color = if (seatId == currentUserId) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. $name" + if (seatId == currentUserId) " (You)" else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Bid $bid • Won $tricks" +
                                    (if (exactPoise) " (+4 Poise)" else "") +
                                    (if (harmony > 0) " • +$harmony Harmony" else ""),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "$score ★",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
