package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DecorumRepository
import com.example.model.ChatMessage
import com.example.model.DecorumEngine
import com.example.model.Match
import com.example.model.MatchStatus
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

private fun unwrapFirestoreRootError(error: Throwable): Throwable {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    return firestoreError ?: error
}

class LobbyViewModel(
    private val repository: DecorumRepository,
    private val currentUserId: String
) : ViewModel() {

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreRootError(error)
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val publicMatches: StateFlow<UiState<List<Match>>> = repository.observePublicWaitingMatches()
        .map<List<Match>, UiState<List<Match>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreRootError(error)
            Log.w(TAG, "Error observing public lobbies", root)
            emit(UiState.Error(root.message ?: "Failed to load open tables"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val myMatches: StateFlow<UiState<List<Match>>> = repository.observeMyMatches(currentUserId)
        .map<List<Match>, UiState<List<Match>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreRootError(error)
            Log.w(TAG, "Error observing my matches", root)
            emit(UiState.Error(root.message ?: "Failed to load your tables"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfile(user)
            }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateNotificationPreference(currentUserId, enabled)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update notification setting" }
        }
    }

    fun quickMatch(playerName: String, preferredMaxPlayers: Int, onMatchEntered: (String) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.quickMatch(playerName, preferredMaxPlayers)
            _isBusy.value = false
            result.onSuccess(onMatchEntered)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Matchmaking failed" }
        }
    }

    fun createMatch(
        title: String,
        maxPlayers: Int,
        publicRoom: Boolean,
        hostName: String,
        onMatchEntered: (String) -> Unit
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createMatch(title, maxPlayers, publicRoom, hostName)
            _isBusy.value = false
            result.onSuccess(onMatchEntered)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not create table" }
        }
    }

    fun joinByCode(code: String, playerName: String, onMatchEntered: (String) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinByRoomCode(code, playerName)
            _isBusy.value = false
            result.onSuccess(onMatchEntered)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not join room" }
        }
    }

    fun joinPublicMatch(matchId: String, playerName: String, onMatchEntered: (String) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinMatch(matchId, playerName)
            _isBusy.value = false
            result.onSuccess { onMatchEntered(matchId) }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not join table" }
        }
    }

    private companion object {
        const val TAG = "LobbyVM"
    }
}

class MatchViewModel(
    private val repository: DecorumRepository,
    private val currentUserId: String,
    private val matchId: String
) : ViewModel() {

    val matchState: StateFlow<UiState<Match?>> = repository.observeMatch(matchId)
        .map<Match?, UiState<Match?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreRootError(error)
            Log.w(TAG, "Error observing match $matchId", root)
            emit(UiState.Error(root.message ?: "Failed to load match"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = repository.observeMessages(matchId, currentUserId)
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreRootError(error)
            Log.w(TAG, "Error observing messages", root)
            emit(UiState.Error(root.message ?: "Failed to load chat"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private var recordedFinalStats = false
    private var lastBotActionKey: String? = null

    init {
        // Host executes Automaton Bot turns sequentially with realistic pacing
        viewModelScope.launch {
            matchState.collectLatest { state ->
                val match = (state as? UiState.Success)?.data ?: return@collectLatest
                if (match.parsedStatus == MatchStatus.FINISHED && !recordedFinalStats) {
                    recordedFinalStats = true
                    val myScore = match.scores[currentUserId] ?: 0L
                    val won = match.winnerSeatId == currentUserId
                    repository.recordCompletedMatchStats(currentUserId, won, myScore)
                }

                if (match.hostUid != currentUserId) return@collectLatest
                val activeSeat = match.currentTurnSeatId
                if (!DecorumEngine.isBotSeat(activeSeat)) return@collectLatest

                val actionKey = "${match.status}_${match.roundNumber}_${match.trickNumber}_${match.tableCards.size}_$activeSeat"
                if (actionKey == lastBotActionKey) return@collectLatest
                lastBotActionKey = actionKey

                delay(750L)
                when (match.parsedStatus) {
                    MatchStatus.BIDDING -> {
                        val botHand = match.hands[activeSeat].orEmpty()
                        val bid = DecorumEngine.computeBotBid(botHand, match.decreeSuit)
                        repository.submitBid(match.id, activeSeat, bid)
                    }
                    MatchStatus.PLAYING -> {
                        val botHand = match.hands[activeSeat].orEmpty()
                        if (botHand.isNotEmpty()) {
                            val cardCode = DecorumEngine.computeBotCardCode(
                                handCodes = botHand,
                                leadSuitRaw = match.leadSuit,
                                decreeSuitRaw = match.decreeSuit,
                                tableCards = match.parsedTableCards(),
                                botBid = (match.bids[activeSeat] ?: 0L).toInt(),
                                botTricksWon = (match.tricksWon[activeSeat] ?: 0L).toInt()
                            )
                            repository.playCard(match.id, activeSeat, cardCode)
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    fun clearError() {
        _errorBanner.value = null
    }

    fun toggleReady() {
        viewModelScope.launch {
            repository.toggleReady(matchId)
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to update ready state" }
        }
    }

    fun addAutomaton() {
        viewModelScope.launch {
            repository.addAutomatonBot(matchId)
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Could not add Automaton" }
        }
    }

    fun startGame() {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = repository.startGame(matchId)
            _isSubmitting.value = false
            res.onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to start match" }
        }
    }

    fun leaveOrCloseLobby(isHost: Boolean, onLeft: () -> Unit) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = if (isHost) {
                repository.deleteWaitingMatch(matchId)
            } else {
                repository.leaveWaitingMatch(matchId)
            }
            _isSubmitting.value = false
            res.onSuccess { onLeft() }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Could not leave table" }
        }
    }

    fun submitBid(bid: Int) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = repository.submitBid(matchId, currentUserId, bid)
            _isSubmitting.value = false
            res.onFailure { _errorBanner.value = it.localizedMessage ?: "Bid rejected" }
        }
    }

    fun playCard(cardCode: String) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = repository.playCard(matchId, currentUserId, cardCode)
            _isSubmitting.value = false
            res.onFailure { _errorBanner.value = it.localizedMessage ?: "Play rejected" }
        }
    }

    fun advanceNextRound() {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = repository.advanceNextRound(matchId)
            _isSubmitting.value = false
            res.onFailure { _errorBanner.value = it.localizedMessage ?: "Could not deal next round" }
        }
    }

    fun sendChatMessage(senderName: String, text: String, reactionEmoji: String?, memberUids: List<String>) {
        viewModelScope.launch {
            repository.sendMessage(
                matchId = matchId,
                senderName = senderName,
                text = text,
                reactionEmoji = reactionEmoji,
                memberUids = memberUids
            ).onFailure { _errorBanner.value = it.localizedMessage ?: "Message failed to send" }
        }
    }

    private companion object {
        const val TAG = "MatchVM"
    }
}
