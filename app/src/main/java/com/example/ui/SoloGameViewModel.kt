package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.ChatMessage
import com.example.model.DecorumCard
import com.example.model.DecorumEngine
import com.example.model.Match
import com.example.model.MatchStatus
import com.example.model.TableCardEntry
import com.google.firebase.Timestamp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SoloGameViewModel : ViewModel() {

    companion object {
        const val LOCAL_PLAYER_ID = "local_player"
        private val BOT_NAMES = listOf(
            "bot_1" to "Automaton Clara",
            "bot_2" to "Automaton Julian",
            "bot_3" to "Automaton Vera"
        )
    }

    private val _matchState = MutableStateFlow<UiState<Match?>>(UiState.Loading)
    val matchState: StateFlow<UiState<Match?>> = _matchState.asStateFlow()

    private val _messagesState = MutableStateFlow<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _messagesState.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private var botTurnJob: Job? = null
    private var messageCounter = 0

    fun startNewSoloGame(playerCount: Int = 2) {
        botTurnJob?.cancel()
        val clamped = playerCount.coerceIn(2, 4)
        val bots = BOT_NAMES.take(clamped - 1)
        val seatOrder = listOf(LOCAL_PLAYER_ID) + bots.map { it.first }
        val playerNames = buildMap {
            put(LOCAL_PLAYER_ID, "You")
            bots.forEach { put(it.first, it.second) }
        }

        val dealt = DecorumEngine.dealRound(seatOrder)
        val firstTurn = seatOrder[1 % seatOrder.size]
        val initialBids = seatOrder.associateWith { -1L }
        val zeros = seatOrder.associateWith { 0L }

        val match = Match(
            id = "solo_local",
            hostUid = LOCAL_PLAYER_ID,
            title = "Solo Salon (${clamped}P)",
            roomCode = "SOLO00",
            publicRoom = false,
            status = MatchStatus.BIDDING.wire,
            maxPlayers = clamped.toLong(),
            memberUids = listOf(LOCAL_PLAYER_ID),
            seatOrder = seatOrder,
            playerNames = playerNames,
            readyUids = seatOrder,
            roundNumber = 1L,
            maxRounds = DecorumEngine.MAX_ROUNDS.toLong(),
            decreeSuit = dealt.decreeCard.suit.name,
            decreeCardCode = dealt.decreeCard.code,
            leadSuit = "",
            currentTurnSeatId = firstTurn,
            dealerIndex = 0L,
            trickNumber = 0L,
            hands = dealt.hands,
            bids = initialBids,
            tricksWon = zeros,
            harmonyBonus = zeros,
            scores = zeros,
            tableCards = emptyList(),
            lastTrickWinnerSeatId = "",
            lastTrickNote = "Round 1 • Decree Suit: ${dealt.decreeCard.suit.displayName} ${dealt.decreeCard.suit.symbol}",
            winnerSeatId = "",
            updatedByUid = LOCAL_PLAYER_ID
        )

        _matchState.value = UiState.Success(match)
        _messagesState.value = UiState.Success(
            listOf(
                ChatMessage(
                    id = "solo_welcome",
                    matchId = "solo_local",
                    senderUid = bots.first().first,
                    senderName = bots.first().second,
                    text = "Welcome to the salon! May poise guide your hand. 🎭",
                    reactionEmoji = "🎭",
                    memberUids = listOf(LOCAL_PLAYER_ID),
                    createdAt = Timestamp.now()
                )
            )
        )
        scheduleBotTurnIfNeeded(match)
    }

    fun restartSameTable() {
        val current = (_matchState.value as? UiState.Success)?.data
        val count = current?.seatOrder?.size ?: 2
        startNewSoloGame(count)
    }

    fun clearError() {
        _errorBanner.value = null
    }

    fun submitBid(bid: Int) {
        val current = (_matchState.value as? UiState.Success)?.data ?: return
        applyBid(current, LOCAL_PLAYER_ID, bid)
    }

    fun playCard(cardCode: String) {
        val current = (_matchState.value as? UiState.Success)?.data ?: return
        applyPlayCard(current, LOCAL_PLAYER_ID, cardCode)
    }

    fun advanceNextRound() {
        val match = (_matchState.value as? UiState.Success)?.data ?: return
        if (match.parsedStatus != MatchStatus.ROUND_SUMMARY) return

        val nextRound = (match.roundNumber + 1L).coerceAtMost(match.maxRounds)
        val nextDealer = (match.dealerIndex.toInt() + 1) % match.seatOrder.size
        val dealt = DecorumEngine.dealRound(match.seatOrder)
        val firstBidder = match.seatOrder[(nextDealer + 1) % match.seatOrder.size]
        val initialBids = match.seatOrder.associateWith { -1L }
        val zeros = match.seatOrder.associateWith { 0L }

        val updated = match.copy(
            status = MatchStatus.BIDDING.wire,
            roundNumber = nextRound,
            dealerIndex = nextDealer.toLong(),
            trickNumber = 0L,
            decreeSuit = dealt.decreeCard.suit.name,
            decreeCardCode = dealt.decreeCard.code,
            leadSuit = "",
            currentTurnSeatId = firstBidder,
            hands = dealt.hands,
            bids = initialBids,
            tricksWon = zeros,
            harmonyBonus = zeros,
            tableCards = emptyList(),
            lastTrickWinnerSeatId = "",
            lastTrickNote = "Round $nextRound • Decree Suit: ${dealt.decreeCard.suit.displayName} ${dealt.decreeCard.suit.symbol}"
        )
        _matchState.value = UiState.Success(updated)
        scheduleBotTurnIfNeeded(updated)
    }

    fun sendChatMessage(text: String, reactionEmoji: String?) {
        val clean = text.trim().take(300)
        if (clean.isEmpty()) return
        val currentMessages = (_messagesState.value as? UiState.Success)?.data.orEmpty()
        messageCounter++
        val newMsg = ChatMessage(
            id = "solo_msg_$messageCounter",
            matchId = "solo_local",
            senderUid = LOCAL_PLAYER_ID,
            senderName = "You",
            text = clean,
            reactionEmoji = reactionEmoji,
            memberUids = listOf(LOCAL_PLAYER_ID),
            createdAt = Timestamp.now()
        )
        _messagesState.value = UiState.Success(currentMessages + newMsg)
    }

    private fun applyBid(match: Match, seatId: String, bid: Int) {
        if (match.parsedStatus != MatchStatus.BIDDING || match.currentTurnSeatId != seatId) return
        val clampedBid = bid.coerceIn(0, DecorumEngine.CARDS_PER_HAND).toLong()
        val newBids = match.bids.toMutableMap().apply { put(seatId, clampedBid) }

        val currentIdx = match.seatOrder.indexOf(seatId)
        val nextSeat = match.seatOrder[(currentIdx + 1) % match.seatOrder.size]
        val allBid = match.seatOrder.all { (newBids[it] ?: -1L) >= 0L }
        val leadStarter = match.seatOrder[(match.dealerIndex.toInt() + 1) % match.seatOrder.size]
        val seatName = match.playerNames[seatId] ?: "Player"

        val updated = match.copy(
            status = if (allBid) MatchStatus.PLAYING.wire else MatchStatus.BIDDING.wire,
            bids = newBids,
            currentTurnSeatId = if (allBid) leadStarter else nextSeat,
            lastTrickNote = if (allBid) {
                "All Poise Bids set! ${match.playerNames[leadStarter] ?: "Leader"} leads."
            } else {
                "$seatName declared a Poise Bid of $clampedBid"
            }
        )
        _matchState.value = UiState.Success(updated)
        scheduleBotTurnIfNeeded(updated)
    }

    private fun applyPlayCard(match: Match, seatId: String, cardCode: String) {
        if (match.parsedStatus != MatchStatus.PLAYING || match.currentTurnSeatId != seatId) return
        val playedCard = DecorumCard.fromCode(cardCode) ?: return
        val hand = match.hands[seatId].orEmpty()
        if (cardCode !in hand) return
        val playable = DecorumEngine.playableCardCodes(hand, match.leadSuit)
        if (cardCode !in playable) {
            _errorBanner.value = "You must follow the lead suit."
            return
        }

        val newHands = match.hands.toMutableMap().apply { put(seatId, hand - cardCode) }
        val priorEntries = match.parsedTableCards()
        val harmonyTriggered = DecorumEngine.isHarmonyPlay(priorEntries, playedCard)
        val newHarmony = match.harmonyBonus.toMutableMap().apply {
            if (harmonyTriggered) put(seatId, (get(seatId) ?: 0L) + 1L)
        }
        val newEntries = priorEntries + TableCardEntry(seatId, playedCard)
        val newLeadSuit = match.leadSuit.ifBlank { playedCard.suit.name }
        val seatName = match.playerNames[seatId] ?: "Player"

        val updated = if (newEntries.size < match.seatOrder.size) {
            val nextSeat = match.seatOrder[(match.seatOrder.indexOf(seatId) + 1) % match.seatOrder.size]
            val note = if (harmonyTriggered) {
                "Harmony! $seatName matched ${playedCard.rankLabel} (+1)"
            } else {
                "$seatName played ${playedCard.shortLabel}"
            }
            match.copy(
                hands = newHands,
                harmonyBonus = newHarmony,
                leadSuit = newLeadSuit,
                tableCards = newEntries.map { mapOf("seatId" to it.seatId, "card" to it.card.code) },
                currentTurnSeatId = nextSeat,
                lastTrickNote = note
            )
        } else {
            val trickWinner = DecorumEngine.evaluateTrickWinner(
                tableCards = newEntries,
                leadSuitRaw = newLeadSuit,
                decreeSuitRaw = match.decreeSuit
            ) ?: return

            val newTricks = match.tricksWon.toMutableMap().apply {
                put(trickWinner.seatId, (get(trickWinner.seatId) ?: 0L) + 1L)
            }
            val winnerName = match.playerNames[trickWinner.seatId] ?: "Player"
            val roundOver = newHands.values.all { it.isEmpty() }

            if (!roundOver) {
                val note = buildString {
                    append("$winnerName won trick with ${trickWinner.card.shortLabel}")
                    if (harmonyTriggered) append(" • Harmony!")
                }
                match.copy(
                    hands = newHands,
                    harmonyBonus = newHarmony,
                    tricksWon = newTricks,
                    leadSuit = "",
                    tableCards = emptyList(),
                    trickNumber = match.trickNumber + 1L,
                    currentTurnSeatId = trickWinner.seatId,
                    lastTrickWinnerSeatId = trickWinner.seatId,
                    lastTrickNote = note
                )
            } else {
                val newScores = match.scores.toMutableMap()
                for (s in match.seatOrder) {
                    val delta = DecorumEngine.calculateRoundPrestigeDelta(
                        bid = (match.bids[s] ?: 0L).toInt(),
                        tricksWon = (newTricks[s] ?: 0L).toInt(),
                        harmonyBonus = (newHarmony[s] ?: 0L).toInt()
                    )
                    newScores[s] = (newScores[s] ?: 0L) + delta.toLong()
                }
                val isFinalRound = match.roundNumber >= match.maxRounds
                if (isFinalRound) {
                    val championSeat = newScores.maxByOrNull { it.value }?.key ?: match.seatOrder.first()
                    val championName = match.playerNames[championSeat] ?: "Champion"
                    match.copy(
                        status = MatchStatus.FINISHED.wire,
                        hands = newHands,
                        harmonyBonus = newHarmony,
                        tricksWon = newTricks,
                        scores = newScores,
                        leadSuit = "",
                        tableCards = emptyList(),
                        currentTurnSeatId = "",
                        lastTrickWinnerSeatId = trickWinner.seatId,
                        winnerSeatId = championSeat,
                        lastTrickNote = "$championName wins the Crown of Decorum!"
                    )
                } else {
                    match.copy(
                        status = MatchStatus.ROUND_SUMMARY.wire,
                        hands = newHands,
                        harmonyBonus = newHarmony,
                        tricksWon = newTricks,
                        scores = newScores,
                        leadSuit = "",
                        tableCards = emptyList(),
                        currentTurnSeatId = "",
                        lastTrickWinnerSeatId = trickWinner.seatId,
                        lastTrickNote = "Round ${match.roundNumber} complete! $winnerName took final trick."
                    )
                }
            }
        }

        if (harmonyTriggered && seatId != LOCAL_PLAYER_ID) {
            appendBotReaction(seatId, seatName, "✨ Nice Harmony!", "✨")
        }
        _matchState.value = UiState.Success(updated)
        scheduleBotTurnIfNeeded(updated)
    }

    private fun appendBotReaction(botId: String, botName: String, text: String, emoji: String) {
        val currentMessages = (_messagesState.value as? UiState.Success)?.data.orEmpty()
        messageCounter++
        _messagesState.value = UiState.Success(
            currentMessages + ChatMessage(
                id = "solo_bot_msg_$messageCounter",
                matchId = "solo_local",
                senderUid = botId,
                senderName = botName,
                text = text,
                reactionEmoji = emoji,
                memberUids = listOf(LOCAL_PLAYER_ID),
                createdAt = Timestamp.now()
            )
        )
    }

    private fun scheduleBotTurnIfNeeded(match: Match) {
        val activeSeat = match.currentTurnSeatId
        if (!DecorumEngine.isBotSeat(activeSeat)) return
        val status = match.parsedStatus
        if (status != MatchStatus.BIDDING && status != MatchStatus.PLAYING) return

        botTurnJob?.cancel()
        botTurnJob = viewModelScope.launch {
            delay(700L)
            val latest = (_matchState.value as? UiState.Success)?.data ?: return@launch
            if (latest.currentTurnSeatId != activeSeat) return@launch
            when (latest.parsedStatus) {
                MatchStatus.BIDDING -> {
                    val botHand = latest.hands[activeSeat].orEmpty()
                    val bid = DecorumEngine.computeBotBid(botHand, latest.decreeSuit)
                    applyBid(latest, activeSeat, bid)
                }
                MatchStatus.PLAYING -> {
                    val botHand = latest.hands[activeSeat].orEmpty()
                    if (botHand.isNotEmpty()) {
                        val cardCode = DecorumEngine.computeBotCardCode(
                            handCodes = botHand,
                            leadSuitRaw = latest.leadSuit,
                            decreeSuitRaw = latest.decreeSuit,
                            tableCards = latest.parsedTableCards(),
                            botBid = (latest.bids[activeSeat] ?: 0L).toInt(),
                            botTricksWon = (latest.tricksWon[activeSeat] ?: 0L).toInt()
                        )
                        applyPlayCard(latest, activeSeat, cardCode)
                    }
                }
                else -> Unit
            }
        }
    }
}
