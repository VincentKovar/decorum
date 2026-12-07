package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MatchStatus(val wire: String) {
    WAITING("waiting"),
    BIDDING("bidding"),
    PLAYING("playing"),
    ROUND_SUMMARY("round_summary"),
    FINISHED("finished");

    companion object {
        fun fromWire(raw: String?): MatchStatus =
            entries.firstOrNull { it.wire == raw } ?: WAITING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val notificationsEnabled: Boolean = true,
    val gamesPlayed: Long = 0L,
    val gamesWon: Long = 0L,
    val totalPrestige: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Match(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val title: String = "",
    val roomCode: String = "",
    val publicRoom: Boolean = true,
    val status: String = MatchStatus.WAITING.wire,
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val seatOrder: List<String> = emptyList(),
    val playerNames: Map<String, String> = emptyMap(),
    val readyUids: List<String> = emptyList(),
    val roundNumber: Long = 1L,
    val maxRounds: Long = 3L,
    val decreeSuit: String = "",
    val decreeCardCode: String = "",
    val leadSuit: String = "",
    val currentTurnSeatId: String = "",
    val dealerIndex: Long = 0L,
    val trickNumber: Long = 0L,
    val hands: Map<String, List<String>> = emptyMap(),
    val bids: Map<String, Long> = emptyMap(),
    val tricksWon: Map<String, Long> = emptyMap(),
    val harmonyBonus: Map<String, Long> = emptyMap(),
    val scores: Map<String, Long> = emptyMap(),
    val tableCards: List<Map<String, String>> = emptyList(),
    val lastTrickWinnerSeatId: String = "",
    val lastTrickNote: String = "",
    val winnerSeatId: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: MatchStatus
        get() = MatchStatus.fromWire(status)

    fun parsedTableCards(): List<TableCardEntry> =
        tableCards.mapNotNull { map ->
            val seatId = map["seatId"] ?: return@mapNotNull null
            val cardCode = map["card"] ?: return@mapNotNull null
            val card = DecorumCard.fromCode(cardCode) ?: return@mapNotNull null
            TableCardEntry(seatId = seatId, card = card)
        }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val reactionEmoji: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)
