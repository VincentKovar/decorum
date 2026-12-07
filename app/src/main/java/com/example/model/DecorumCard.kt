package com.example.model

import kotlin.random.Random

enum class DecorumSuit(
    val displayName: String,
    val symbol: String
) {
    VELVET("Velvet", "♠"),
    GILT("Gilt", "♦"),
    SAGE("Sage", "♣"),
    SLATE("Slate", "♥");

    companion object {
        fun fromWire(raw: String?): DecorumSuit? =
            entries.firstOrNull { it.name == raw }
    }
}

data class DecorumCard(
    val suit: DecorumSuit,
    val rank: Int // 2..14 (11=J, 12=Q, 13=K, 14=A)
) {
    val code: String
        get() = "${suit.name}_${rank.toString().padStart(2, '0')}"

    val rankLabel: String
        get() = when (rank) {
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            14 -> "A"
            else -> rank.toString()
        }

    val shortLabel: String
        get() = "$rankLabel${suit.symbol}"

    companion object {
        fun fromCode(code: String): DecorumCard? {
            val parts = code.split("_")
            if (parts.size != 2) return null
            val suit = DecorumSuit.fromWire(parts[0]) ?: return null
            val rank = parts[1].toIntOrNull() ?: return null
            if (rank !in 2..14) return null
            return DecorumCard(suit, rank)
        }
    }
}

data class TableCardEntry(
    val seatId: String,
    val card: DecorumCard
)

object DecorumEngine {
    const val CARDS_PER_HAND = 7
    const val MAX_ROUNDS = 3

    fun createShuffledDeck(random: Random = Random.Default): List<DecorumCard> {
        val deck = buildList {
            for (suit in DecorumSuit.entries) {
                for (rank in 2..14) {
                    add(DecorumCard(suit, rank))
                }
            }
        }
        return deck.shuffled(random)
    }

    data class DealtRound(
        val hands: Map<String, List<String>>,
        val decreeCard: DecorumCard
    )

    fun dealRound(seatOrder: List<String>, random: Random = Random.Default): DealtRound {
        val deck = createShuffledDeck(random)
        var cursor = 0
        val hands = linkedMapOf<String, List<String>>()
        for (seatId in seatOrder) {
            val dealt = deck.subList(cursor, cursor + CARDS_PER_HAND)
                .sortedWith(compareBy<DecorumCard> { it.suit.ordinal }.thenBy { it.rank })
                .map { it.code }
            hands[seatId] = dealt
            cursor += CARDS_PER_HAND
        }
        val decreeCard = deck[cursor]
        return DealtRound(hands = hands, decreeCard = decreeCard)
    }

    fun playableCardCodes(handCodes: List<String>, leadSuitRaw: String): Set<String> {
        val cards = handCodes.mapNotNull { DecorumCard.fromCode(it) }
        val leadSuit = DecorumSuit.fromWire(leadSuitRaw)
        if (leadSuit == null) {
            return cards.map { it.code }.toSet()
        }
        val matchingLead = cards.filter { it.suit == leadSuit }
        return if (matchingLead.isNotEmpty()) {
            matchingLead.map { it.code }.toSet()
        } else {
            cards.map { it.code }.toSet()
        }
    }

    fun isHarmonyPlay(tableCards: List<TableCardEntry>, playedCard: DecorumCard): Boolean {
        val previous = tableCards.lastOrNull()?.card ?: return false
        return previous.rank == playedCard.rank
    }

    fun evaluateTrickWinner(
        tableCards: List<TableCardEntry>,
        leadSuitRaw: String,
        decreeSuitRaw: String
    ): TableCardEntry? {
        if (tableCards.isEmpty()) return null
        val leadSuit = DecorumSuit.fromWire(leadSuitRaw) ?: tableCards.first().card.suit
        val decreeSuit = DecorumSuit.fromWire(decreeSuitRaw)

        return tableCards.maxWithOrNull { a, b ->
            compareCardsInTrick(a.card, b.card, leadSuit, decreeSuit)
        }
    }

    private fun compareCardsInTrick(
        a: DecorumCard,
        b: DecorumCard,
        leadSuit: DecorumSuit,
        decreeSuit: DecorumSuit?
    ): Int {
        val aTier = when {
            decreeSuit != null && a.suit == decreeSuit -> 2
            a.suit == leadSuit -> 1
            else -> 0
        }
        val bTier = when {
            decreeSuit != null && b.suit == decreeSuit -> 2
            b.suit == leadSuit -> 1
            else -> 0
        }
        return if (aTier != bTier) {
            aTier.compareTo(bTier)
        } else {
            a.rank.compareTo(b.rank)
        }
    }

    fun calculateRoundPrestigeDelta(
        bid: Int,
        tricksWon: Int,
        harmonyBonus: Int
    ): Int {
        val trickPoints = tricksWon
        val poiseBonus = when {
            bid == tricksWon -> 4
            bid == 0 && tricksWon > 0 -> -1
            else -> 0
        }
        return (trickPoints + poiseBonus + harmonyBonus).coerceAtLeast(0)
    }

    fun computeBotBid(handCodes: List<String>, decreeSuitRaw: String): Int {
        val decreeSuit = DecorumSuit.fromWire(decreeSuitRaw)
        val cards = handCodes.mapNotNull { DecorumCard.fromCode(it) }
        var expectedTricks = 0.0
        for (card in cards) {
            expectedTricks += when {
                card.suit == decreeSuit && card.rank >= 11 -> 0.9
                card.suit == decreeSuit -> 0.5
                card.rank >= 13 -> 0.8
                card.rank >= 11 -> 0.45
                else -> 0.1
            }
        }
        return expectedTricks.toInt().coerceIn(0, 4)
    }

    fun computeBotCardCode(
        handCodes: List<String>,
        leadSuitRaw: String,
        decreeSuitRaw: String,
        tableCards: List<TableCardEntry>,
        botBid: Int,
        botTricksWon: Int
    ): String {
        val playable = playableCardCodes(handCodes, leadSuitRaw)
        val candidates = handCodes.filter { it in playable }.mapNotNull { DecorumCard.fromCode(it) }
        if (candidates.isEmpty()) return handCodes.first()

        val decreeSuit = DecorumSuit.fromWire(decreeSuitRaw)
        val wantToWin = botTricksWon < botBid

        if (tableCards.isEmpty()) {
            val sorted = candidates.sortedWith(
                compareBy<DecorumCard> { if (it.suit == decreeSuit) 1 else 0 }.thenBy { it.rank }
            )
            return if (wantToWin) sorted.last().code else sorted.first().code
        }

        val currentBest = evaluateTrickWinner(tableCards, leadSuitRaw, decreeSuitRaw)?.card
        val leadSuit = DecorumSuit.fromWire(leadSuitRaw) ?: tableCards.first().card.suit
        val winningChoices = if (currentBest != null) {
            candidates.filter { compareCardsInTrick(it, currentBest, leadSuit, decreeSuit) > 0 }
        } else {
            emptyList()
        }

        return if (wantToWin && winningChoices.isNotEmpty()) {
            winningChoices.minByOrNull { it.rank }!!.code
        } else {
            val nonWinning = candidates.filter { it !in winningChoices }
            val pool = nonWinning.ifEmpty { candidates }
            pool.minWithOrNull(
                compareBy<DecorumCard> { if (it.suit == decreeSuit) 1 else 0 }.thenBy { it.rank }
            )!!.code
        }
    }

    fun isBotSeat(seatId: String): Boolean = seatId.startsWith("bot_")
}
