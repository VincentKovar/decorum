package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.DecorumCard
import com.example.model.DecorumEngine
import com.example.model.Match
import com.example.model.MatchStatus
import com.example.model.TableCardEntry
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class DecorumRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val safeName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "Salon Guest").take(40)
            val safeEmail = user.email?.trim()?.take(160)

            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "notificationsEnabled" to true,
                    "gamesPlayed" to 0L,
                    "gamesWon" to 0L,
                    "totalPrestige" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateNotificationPreference(userId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile write." }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "notificationsEnabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCompletedMatchStats(
        userId: String,
        won: Boolean,
        prestigeEarned: Long
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user stats write." }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "gamesPlayed" to FieldValue.increment(1L),
                        "gamesWon" to FieldValue.increment(if (won) 1L else 0L),
                        "totalPrestige" to FieldValue.increment(prestigeEarned.coerceAtLeast(0L)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePublicWaitingMatches(): Flow<List<Match>> = flow {
        val uid = requireUserId()
        val path = "matches"
        emitAll(
            db.collection("matches")
                .whereEqualTo("publicRoom", true)
                .whereEqualTo("status", MatchStatus.WAITING.wire)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Match::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyMatches(userId: String): Flow<List<Match>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user match list observation." }
        val path = "matches"
        emitAll(
            db.collection("matches")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Match::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMatch(matchId: String): Flow<Match?> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId"
        emitAll(
            db.collection("matches").document(matchId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        Match::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createMatch(
        title: String,
        maxPlayers: Int,
        publicRoom: Boolean,
        hostName: String
    ): Result<String> {
        var path = "matches"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifEmpty { "Velvet Salon" }.take(40).let {
                if (it.length < 3) "Salon Table" else it
            }
            val cleanName = hostName.trim().ifEmpty { "Salon Host" }.take(32)
            val clampedMax = maxPlayers.coerceIn(2, 4).toLong()
            val roomCode = generateUniqueRoomCode()

            val matchRef = db.collection("matches").document()
            val codeRef = db.collection("room_codes").document(roomCode)
            path = matchRef.path

            val matchPayload = mapOf(
                "hostUid" to uid,
                "title" to cleanTitle,
                "roomCode" to roomCode,
                "publicRoom" to publicRoom,
                "status" to MatchStatus.WAITING.wire,
                "maxPlayers" to clampedMax,
                "memberUids" to listOf(uid),
                "seatOrder" to listOf(uid),
                "playerNames" to mapOf(uid to cleanName),
                "readyUids" to listOf(uid),
                "roundNumber" to 1L,
                "maxRounds" to DecorumEngine.MAX_ROUNDS.toLong(),
                "decreeSuit" to "",
                "decreeCardCode" to "",
                "leadSuit" to "",
                "currentTurnSeatId" to "",
                "dealerIndex" to 0L,
                "trickNumber" to 0L,
                "hands" to emptyMap<String, List<String>>(),
                "bids" to emptyMap<String, Long>(),
                "tricksWon" to emptyMap<String, Long>(),
                "harmonyBonus" to emptyMap<String, Long>(),
                "scores" to mapOf(uid to 0L),
                "tableCards" to emptyList<Map<String, String>>(),
                "lastTrickWinnerSeatId" to "",
                "lastTrickNote" to "Waiting for players to gather…",
                "winnerSeatId" to "",
                "updatedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val codePayload = mapOf(
                "matchId" to matchRef.id,
                "hostUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.batch().apply {
                set(matchRef, matchPayload)
                set(codeRef, codePayload)
            }.commit().await()

            Result.success(matchRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun quickMatch(playerName: String, preferredMaxPlayers: Int = 2): Result<String> {
        return try {
            val uid = requireUserId()
            val candidates = db.collection("matches")
                .whereEqualTo("publicRoom", true)
                .whereEqualTo("status", MatchStatus.WAITING.wire)
                .limit(12)
                .get()
                .await()
                .toObjects(Match::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { uid !in it.memberUids && it.seatOrder.size < it.maxPlayers }
                .sortedByDescending { it.seatOrder.size }

            for (candidate in candidates) {
                val joined = joinMatch(candidate.id, playerName)
                if (joined.isSuccess) {
                    return Result.success(candidate.id)
                }
            }

            createMatch(
                title = "${playerName.trim().ifEmpty { "Salon" }.take(20)}'s Table",
                maxPlayers = preferredMaxPlayers.coerceIn(2, 4),
                publicRoom = true,
                hostName = playerName
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "matches")
            Result.failure(e)
        }
    }

    suspend fun joinByRoomCode(rawCode: String, playerName: String): Result<String> {
        val code = rawCode.trim().uppercase()
        if (!Regex("^[A-Z0-9]{6}$").matches(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val path = "room_codes/$code"
        return try {
            requireUserId()
            val codeSnap = db.collection("room_codes").document(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalStateException("No salon table found for code $code."))
            }
            val matchId = codeSnap.getString("matchId")
                ?: return Result.failure(IllegalStateException("Room code $code is incomplete."))
            val joined = joinMatch(matchId, playerName)
            joined.map { matchId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinMatch(matchId: String, playerName: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val cleanName = playerName.trim().ifEmpty { "Guest" }.take(32)
            val matchRef = db.collection("matches").document(matchId)

            db.runTransaction { tx ->
                val snap = tx.get(matchRef)
                val match = snap.toObject(Match::class.java)
                    ?: throw IllegalStateException("Table no longer exists.")
                if (match.status != MatchStatus.WAITING.wire) {
                    throw IllegalStateException("This match has already started.")
                }
                if (uid in match.memberUids) {
                    return@runTransaction
                }
                if (match.seatOrder.size >= match.maxPlayers) {
                    throw IllegalStateException("This table is already full.")
                }
                val newMembers = match.memberUids + uid
                val newSeats = match.seatOrder + uid
                val newNames = match.playerNames + (uid to cleanName)
                val newReady = (match.readyUids + uid).distinct()

                tx.update(
                    matchRef,
                    mapOf(
                        "memberUids" to newMembers,
                        "seatOrder" to newSeats,
                        "playerNames" to newNames,
                        "readyUids" to newReady,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReady(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("matches").document(matchId)
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(Match::class.java)
                    ?: throw IllegalStateException("Match not found.")
                check(match.status == MatchStatus.WAITING.wire) { "Match already started." }
                check(uid in match.memberUids) { "Not a table member." }
                val newReady = if (uid in match.readyUids) {
                    match.readyUids - uid
                } else {
                    match.readyUids + uid
                }
                tx.update(
                    matchRef,
                    mapOf(
                        "readyUids" to newReady,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addAutomatonBot(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("matches").document(matchId)
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(Match::class.java)
                    ?: throw IllegalStateException("Match not found.")
                check(match.hostUid == uid) { "Only the host can seat an Automaton." }
                check(match.status == MatchStatus.WAITING.wire) { "Match already started." }
                check(match.seatOrder.size < match.maxPlayers) { "Table is full." }

                val botNumber = match.seatOrder.count { DecorumEngine.isBotSeat(it) } + 1
                val botId = "bot_$botNumber"
                val botName = when (botNumber) {
                    1 -> "Automaton Clara"
                    2 -> "Automaton Julian"
                    else -> "Automaton Vera"
                }
                tx.update(
                    matchRef,
                    mapOf(
                        "seatOrder" to (match.seatOrder + botId),
                        "playerNames" to (match.playerNames + (botId to botName)),
                        "readyUids" to (match.readyUids + botId).distinct(),
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveWaitingMatch(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("matches").document(matchId)
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(Match::class.java) ?: return@runTransaction
                if (match.status != MatchStatus.WAITING.wire) return@runTransaction
                if (match.hostUid == uid) {
                    throw IllegalStateException("Host should close the table instead of leaving.")
                }
                tx.update(
                    matchRef,
                    mapOf(
                        "memberUids" to (match.memberUids - uid),
                        "seatOrder" to (match.seatOrder - uid),
                        "playerNames" to (match.playerNames - uid),
                        "readyUids" to (match.readyUids - uid),
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWaitingMatch(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("matches").document(matchId)
            val snap = matchRef.get().await()
            val match = snap.toObject(Match::class.java) ?: return Result.success(Unit)
            check(match.hostUid == uid && match.status == MatchStatus.WAITING.wire) {
                "Only the host can close an unstarted table."
            }
            val batch = db.batch()
            batch.delete(matchRef)
            if (match.roomCode.isNotBlank()) {
                batch.delete(db.collection("room_codes").document(match.roomCode))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun startGame(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("matches").document(matchId)
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(Match::class.java)
                    ?: throw IllegalStateException("Match not found.")
                check(match.hostUid == uid) { "Only the host can start the match." }
                check(match.status == MatchStatus.WAITING.wire) { "Match already started." }
                check(match.seatOrder.size >= 2) { "Seat at least 2 players or an Automaton first." }

                val dealt = DecorumEngine.dealRound(match.seatOrder)
                val firstTurn = match.seatOrder[1 % match.seatOrder.size]
                val initialBids = match.seatOrder.associateWith { -1L }
                val zeros = match.seatOrder.associateWith { 0L }

                tx.update(
                    matchRef,
                    mapOf(
                        "status" to MatchStatus.BIDDING.wire,
                        "roundNumber" to 1L,
                        "decreeSuit" to dealt.decreeCard.suit.name,
                        "decreeCardCode" to dealt.decreeCard.code,
                        "leadSuit" to "",
                        "currentTurnSeatId" to firstTurn,
                        "dealerIndex" to 0L,
                        "trickNumber" to 0L,
                        "hands" to dealt.hands,
                        "bids" to initialBids,
                        "tricksWon" to zeros,
                        "harmonyBonus" to zeros,
                        "scores" to zeros,
                        "tableCards" to emptyList<Map<String, String>>(),
                        "lastTrickWinnerSeatId" to "",
                        "lastTrickNote" to "Round 1 • Decree Suit: ${dealt.decreeCard.suit.displayName} ${dealt.decreeCard.suit.symbol}",
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitBid(matchId: String, seatId: String, bid: Int): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("matches").document(matchId)
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(Match::class.java)
                    ?: throw IllegalStateException("Match not found.")
                check(match.status == MatchStatus.BIDDING.wire) { "Not in bidding phase." }
                check(match.currentTurnSeatId == seatId) { "Not this player's turn to bid." }
                if (!DecorumEngine.isBotSeat(seatId)) {
                    check(seatId == uid) { "Cannot bid for another human player." }
                }

                val clampedBid = bid.coerceIn(0, DecorumEngine.CARDS_PER_HAND).toLong()
                val newBids = match.bids.toMutableMap().apply { put(seatId, clampedBid) }

                val currentIdx = match.seatOrder.indexOf(seatId)
                val nextIdx = (currentIdx + 1) % match.seatOrder.size
                val nextSeat = match.seatOrder[nextIdx]
                val allBid = match.seatOrder.all { (newBids[it] ?: -1L) >= 0L }

                val leadStarter = match.seatOrder[(match.dealerIndex.toInt() + 1) % match.seatOrder.size]
                val seatName = match.playerNames[seatId] ?: "Player"

                tx.update(
                    matchRef,
                    mapOf(
                        "status" to if (allBid) MatchStatus.PLAYING.wire else MatchStatus.BIDDING.wire,
                        "bids" to newBids,
                        "currentTurnSeatId" to if (allBid) leadStarter else nextSeat,
                        "lastTrickNote" to if (allBid) {
                            "All Poise Bids set! ${match.playerNames[leadStarter] ?: "Leader"} leads."
                        } else {
                            "$seatName declared a Poise Bid of $clampedBid"
                        },
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun playCard(matchId: String, seatId: String, cardCode: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val playedCard = DecorumCard.fromCode(cardCode)
                ?: return Result.failure(IllegalArgumentException("Invalid card code."))
            val matchRef = db.collection("matches").document(matchId)

            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(Match::class.java)
                    ?: throw IllegalStateException("Match not found.")
                check(match.status == MatchStatus.PLAYING.wire) { "Not in card play phase." }
                check(match.currentTurnSeatId == seatId) { "Not this player's turn." }
                if (!DecorumEngine.isBotSeat(seatId)) {
                    check(seatId == uid) { "Cannot play a card for another human player." }
                }

                val hand = match.hands[seatId].orEmpty()
                check(cardCode in hand) { "Card not in hand." }
                val playable = DecorumEngine.playableCardCodes(hand, match.leadSuit)
                check(cardCode in playable) { "You must follow the lead suit." }

                val newHands = match.hands.toMutableMap().apply {
                    put(seatId, hand - cardCode)
                }
                val priorEntries: List<TableCardEntry> = match.parsedTableCards()
                val harmonyTriggered = DecorumEngine.isHarmonyPlay(priorEntries, playedCard)
                val newHarmony = match.harmonyBonus.toMutableMap().apply {
                    if (harmonyTriggered) {
                        put(seatId, (get(seatId) ?: 0L) + 1L)
                    }
                }

                val newEntries = priorEntries + TableCardEntry(seatId, playedCard)
                val newLeadSuit = match.leadSuit.ifBlank { playedCard.suit.name }
                val seatName = match.playerNames[seatId] ?: "Player"

                if (newEntries.size < match.seatOrder.size) {
                    val nextSeat = match.seatOrder[(match.seatOrder.indexOf(seatId) + 1) % match.seatOrder.size]
                    val note = if (harmonyTriggered) {
                        "Harmony! $seatName matched ${playedCard.rankLabel} (+1)"
                    } else {
                        "$seatName played ${playedCard.shortLabel}"
                    }
                    tx.update(
                        matchRef,
                        mapOf(
                            "hands" to newHands,
                            "harmonyBonus" to newHarmony,
                            "leadSuit" to newLeadSuit,
                            "tableCards" to newEntries.map { mapOf("seatId" to it.seatId, "card" to it.card.code) },
                            "currentTurnSeatId" to nextSeat,
                            "lastTrickNote" to note.take(140),
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val trickWinner = DecorumEngine.evaluateTrickWinner(
                        tableCards = newEntries,
                        leadSuitRaw = newLeadSuit,
                        decreeSuitRaw = match.decreeSuit
                    ) ?: throw IllegalStateException("Unable to evaluate trick winner.")

                    val newTricks = match.tricksWon.toMutableMap().apply {
                        put(trickWinner.seatId, (get(trickWinner.seatId) ?: 0L) + 1L)
                    }
                    val winnerName = match.playerNames[trickWinner.seatId] ?: "Player"
                    val roundOver = newHands.values.all { it.isEmpty() }

                    if (!roundOver) {
                        val note = buildString {
                            append("$winnerName won trick with ${trickWinner.card.shortLabel}")
                            if (harmonyTriggered) append(" • Harmony!")
                        }.take(140)

                        tx.update(
                            matchRef,
                            mapOf(
                                "hands" to newHands,
                                "harmonyBonus" to newHarmony,
                                "tricksWon" to newTricks,
                                "leadSuit" to "",
                                "tableCards" to emptyList<Map<String, String>>(),
                                "trickNumber" to (match.trickNumber + 1L),
                                "currentTurnSeatId" to trickWinner.seatId,
                                "lastTrickWinnerSeatId" to trickWinner.seatId,
                                "lastTrickNote" to note,
                                "updatedByUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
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
                            tx.update(
                                matchRef,
                                mapOf(
                                    "status" to MatchStatus.FINISHED.wire,
                                    "hands" to newHands,
                                    "harmonyBonus" to newHarmony,
                                    "tricksWon" to newTricks,
                                    "scores" to newScores,
                                    "leadSuit" to "",
                                    "tableCards" to emptyList<Map<String, String>>(),
                                    "currentTurnSeatId" to "",
                                    "lastTrickWinnerSeatId" to trickWinner.seatId,
                                    "winnerSeatId" to championSeat,
                                    "lastTrickNote" to "$championName wins the Crown of Decorum!".take(140),
                                    "updatedByUid" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            tx.update(
                                matchRef,
                                mapOf(
                                    "status" to MatchStatus.ROUND_SUMMARY.wire,
                                    "hands" to newHands,
                                    "harmonyBonus" to newHarmony,
                                    "tricksWon" to newTricks,
                                    "scores" to newScores,
                                    "leadSuit" to "",
                                    "tableCards" to emptyList<Map<String, String>>(),
                                    "currentTurnSeatId" to "",
                                    "lastTrickWinnerSeatId" to trickWinner.seatId,
                                    "lastTrickNote" to "Round ${match.roundNumber} complete! $winnerName took final trick.".take(140),
                                    "updatedByUid" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceNextRound(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("matches").document(matchId)
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(Match::class.java)
                    ?: throw IllegalStateException("Match not found.")
                check(match.status == MatchStatus.ROUND_SUMMARY.wire) { "Round is not ready to advance." }
                check(uid in match.memberUids) { "Not a match member." }

                val nextRound = (match.roundNumber + 1L).coerceAtMost(match.maxRounds)
                val nextDealer = (match.dealerIndex.toInt() + 1) % match.seatOrder.size
                val dealt = DecorumEngine.dealRound(match.seatOrder)
                val firstBidder = match.seatOrder[(nextDealer + 1) % match.seatOrder.size]
                val initialBids = match.seatOrder.associateWith { -1L }
                val zeros = match.seatOrder.associateWith { 0L }

                tx.update(
                    matchRef,
                    mapOf(
                        "status" to MatchStatus.BIDDING.wire,
                        "roundNumber" to nextRound,
                        "dealerIndex" to nextDealer.toLong(),
                        "trickNumber" to 0L,
                        "decreeSuit" to dealt.decreeCard.suit.name,
                        "decreeCardCode" to dealt.decreeCard.code,
                        "leadSuit" to "",
                        "currentTurnSeatId" to firstBidder,
                        "hands" to dealt.hands,
                        "bids" to initialBids,
                        "tricksWon" to zeros,
                        "harmonyBonus" to zeros,
                        "tableCards" to emptyList<Map<String, String>>(),
                        "lastTrickWinnerSeatId" to "",
                        "lastTrickNote" to "Round $nextRound • Decree Suit: ${dealt.decreeCard.suit.displayName} ${dealt.decreeCard.suit.symbol}",
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(matchId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user chat observation." }
        val path = "matches/$matchId/messages"
        emitAll(
            db.collection("matches").document(matchId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        matchId: String,
        senderName: String,
        text: String,
        reactionEmoji: String?,
        memberUids: List<String>
    ): Result<Unit> {
        var path = "matches/$matchId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(300)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val cleanName = senderName.trim().ifEmpty { "Player" }.take(40)
            val cleanEmoji = reactionEmoji?.trim()?.takeIf { it.isNotEmpty() }?.take(16)

            val docRef = db.collection("matches").document(matchId)
                .collection("messages").document()
            path = docRef.path

            val payload = mapOf(
                "matchId" to matchId,
                "senderUid" to uid,
                "senderName" to cleanName,
                "text" to cleanText,
                "reactionEmoji" to cleanEmoji,
                "memberUids" to memberUids,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun generateUniqueRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(5) {
            val candidate = buildString(6) {
                repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
            }
            val existing = db.collection("room_codes").document(candidate).get().await()
            if (!existing.exists()) return candidate
        }
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }
}
