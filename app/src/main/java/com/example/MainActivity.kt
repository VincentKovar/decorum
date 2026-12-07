package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.DecorumRepository
import com.example.model.MatchStatus
import com.example.notifications.TurnNotificationHelper
import com.example.ui.LobbyViewModel
import com.example.ui.MatchViewModel
import com.example.ui.SoloGameViewModel
import com.example.ui.UiState
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.GuestLobbyHubScreen
import com.example.ui.screens.LobbyHubScreen
import com.example.ui.screens.SoloGameScreen
import com.example.ui.theme.DecorumTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    private var pendingMatchId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TurnNotificationHelper.ensureChannel(this)
        pendingMatchId = intent?.getStringExtra("matchId")

        setContent {
            DecorumTheme {
                DecorumRoot(
                    deepLinkMatchId = pendingMatchId,
                    onDeepLinkConsumed = { pendingMatchId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("matchId")?.let { matchId ->
            pendingMatchId = matchId
        }
    }
}

@Composable
private fun DecorumRoot(
    deepLinkMatchId: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val firebaseAuth = remember(context) {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth else null
        }.getOrNull()
    }
    var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }
    var soloPlayerCount by rememberSaveable { mutableStateOf<Int?>(null) }
    var soloSessionCounter by rememberSaveable { mutableIntStateOf(0) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose {}
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) {
                    soloPlayerCount = null
                }
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    if (user == null) {
        Crossfade(targetState = soloPlayerCount, label = "guest_hub_nav") { activeSoloCount ->
            if (activeSoloCount == null) {
                GuestLobbyHubScreen(
                    onPlaySolo = { playerCount ->
                        soloSessionCounter++
                        soloPlayerCount = playerCount
                    },
                    onAuthSuccess = { currentUser = firebaseAuth?.currentUser }
                )
            } else {
                val soloViewModel: SoloGameViewModel = viewModel(
                    key = "solo_${soloSessionCounter}_$activeSoloCount",
                    factory = viewModelFactory {
                        initializer {
                            SoloGameViewModel().apply {
                                startNewSoloGame(activeSoloCount)
                            }
                        }
                    }
                )
                SoloGameScreen(
                    viewModel = soloViewModel,
                    onExitToWelcome = { soloPlayerCount = null }
                )
            }
        }
    } else {
        key(user.uid) {
            AuthenticatedDecorumApp(
                currentUserId = user.uid,
                fallbackDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Salon Guest",
                deepLinkMatchId = deepLinkMatchId,
                onDeepLinkConsumed = onDeepLinkConsumed
            )
        }
    }
}

@Composable
private fun AuthenticatedDecorumApp(
    currentUserId: String,
    fallbackDisplayName: String,
    deepLinkMatchId: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val lobbyViewModel: LobbyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LobbyViewModel(DecorumRepository(db), currentUserId)
            }
        }
    )

    var activeMatchId by remember(currentUserId) { mutableStateOf<String?>(null) }
    var soloPlayerCount by rememberSaveable(currentUserId) { mutableStateOf<Int?>(null) }
    var soloSessionCounter by rememberSaveable(currentUserId) { mutableIntStateOf(0) }
    var isAppForeground by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isAppForeground = true
                Lifecycle.Event.ON_STOP -> isAppForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(deepLinkMatchId) {
        if (!deepLinkMatchId.isNullOrBlank()) {
            soloPlayerCount = null
            activeMatchId = deepLinkMatchId
            onDeepLinkConsumed()
        }
    }

    // Turn Alert Notifications: notify when a match transitions into currentUserId's turn
    val myMatchesState by lobbyViewModel.myMatches.collectAsStateWithLifecycle()
    val profileState by lobbyViewModel.userProfile.collectAsStateWithLifecycle()
    val notificationsEnabled = (profileState as? UiState.Success)?.data?.notificationsEnabled ?: true
    val notifiedTurnTokens = remember(currentUserId) { mutableStateMapOf<String, String>() }

    LaunchedEffect(myMatchesState, activeMatchId, isAppForeground, notificationsEnabled) {
        val matches = (myMatchesState as? UiState.Success)?.data ?: return@LaunchedEffect
        for (match in matches) {
            val status = match.parsedStatus
            val isMyTurn = match.currentTurnSeatId == currentUserId &&
                (status == MatchStatus.BIDDING || status == MatchStatus.PLAYING)

            if (!isMyTurn) {
                notifiedTurnTokens.remove(match.id)
                continue
            }

            val viewingThisMatch = isAppForeground && activeMatchId == match.id
            if (viewingThisMatch) {
                TurnNotificationHelper.cancelForMatch(context, match.id)
                notifiedTurnTokens[match.id] = "${match.status}_${match.roundNumber}_${match.trickNumber}_${match.tableCards.size}"
                continue
            }

            val token = "${match.status}_${match.roundNumber}_${match.trickNumber}_${match.tableCards.size}"
            if (notificationsEnabled && notifiedTurnTokens[match.id] != token) {
                notifiedTurnTokens[match.id] = token
                TurnNotificationHelper.notifyTurnReady(
                    context = context,
                    matchId = match.id,
                    tableTitle = match.title,
                    isBidding = status == MatchStatus.BIDDING
                )
            }
        }
    }

    val navTarget = when {
        soloPlayerCount != null -> "solo_${soloSessionCounter}_$soloPlayerCount"
        activeMatchId != null -> "match_$activeMatchId"
        else -> "hub"
    }

    Crossfade(targetState = navTarget, label = "decorum_nav") { target ->
        when {
            target.startsWith("solo_") -> {
                val count = soloPlayerCount ?: 2
                val soloViewModel: SoloGameViewModel = viewModel(
                    key = "${currentUserId}_$target",
                    factory = viewModelFactory {
                        initializer {
                            SoloGameViewModel().apply {
                                startNewSoloGame(count)
                            }
                        }
                    }
                )
                SoloGameScreen(
                    viewModel = soloViewModel,
                    onExitToWelcome = { soloPlayerCount = null }
                )
            }
            target.startsWith("match_") -> {
                val matchId = activeMatchId!!
                val matchViewModel: MatchViewModel = viewModel(
                    key = "${currentUserId}_$matchId",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            MatchViewModel(DecorumRepository(db), currentUserId, matchId)
                        }
                    }
                )

                GameTableScreen(
                    viewModel = matchViewModel,
                    currentUserId = currentUserId,
                    fallbackDisplayName = fallbackDisplayName,
                    onExitToLobby = { activeMatchId = null }
                )
            }
            else -> {
                LobbyHubScreen(
                    viewModel = lobbyViewModel,
                    currentUserId = currentUserId,
                    fallbackDisplayName = fallbackDisplayName,
                    onOpenMatch = { id -> activeMatchId = id },
                    onPlaySolo = { count ->
                        soloSessionCounter++
                        soloPlayerCount = count
                    },
                    onSignOutClicked = {
                        activeMatchId = null
                        soloPlayerCount = null
                        signOut(credentialManager, scope)
                    }
                )
            }
        }
    }
}
