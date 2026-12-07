package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.model.DecorumEngine
import com.example.model.Match
import com.example.model.MatchStatus
import com.example.ui.SoloGameViewModel
import com.example.ui.UiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoloOfflineCujTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `unauthenticated user opens straight into salon hub and starts solo match without logging in`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            assertNull("User must start signed out", Firebase.auth.currentUser)
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Playing as Guest • Solo Ready").assertIsDisplayed()
        composeRule.onNodeWithTag("solo_bot_chip_3")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("deal_solo_match_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Solo Salon (3P)").assertIsDisplayed()
        composeRule.onNodeWithTag("open_chat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("table_back_button")
            .assertIsDisplayed()
            .performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Playing as Guest • Solo Ready").assertIsDisplayed()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `solo viewmodel completes full 3 round match against bots offline`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val vm = SoloGameViewModel()
            vm.startNewSoloGame(playerCount = 2)

            // Let bot_1 place its initial bid
            advanceTimeBy(800L)
            advanceUntilIdle()

            for (round in 1..DecorumEngine.MAX_ROUNDS) {
                var match = (vm.matchState.value as UiState.Success<Match?>).data!!
                assertEquals(round.toLong(), match.roundNumber)

                //Wait for local player's bid turn if bot goes first
                if (match.parsedStatus == MatchStatus.BIDDING &&
                    match.currentTurnSeatId != SoloGameViewModel.LOCAL_PLAYER_ID
                ) {
                    advanceTimeBy(800L)
                    advanceUntilIdle()
                    match = (vm.matchState.value as UiState.Success<Match?>).data!!
                }

                if (match.parsedStatus == MatchStatus.BIDDING &&
                    match.currentTurnSeatId == SoloGameViewModel.LOCAL_PLAYER_ID
                ) {
                    vm.submitBid(2)
                    advanceTimeBy(800L)
                    advanceUntilIdle()
                }

                // Play all 7 tricks of the round
                var safetyCounter = 0
                while (safetyCounter < 30) {
                    safetyCounter++
                    match = (vm.matchState.value as UiState.Success<Match?>).data!!
                    val status = match.parsedStatus
                    if (status == MatchStatus.ROUND_SUMMARY || status == MatchStatus.FINISHED) {
                        break
                    }
                    if (status == MatchStatus.PLAYING &&
                        match.currentTurnSeatId == SoloGameViewModel.LOCAL_PLAYER_ID
                    ) {
                        val hand = match.hands[SoloGameViewModel.LOCAL_PLAYER_ID].orEmpty()
                        val playable = DecorumEngine.playableCardCodes(hand, match.leadSuit)
                        assertTrue("Player should have a legal card", playable.isNotEmpty())
                        vm.playCard(playable.first())
                    }
                    advanceTimeBy(800L)
                    advanceUntilIdle()
                }

                match = (vm.matchState.value as UiState.Success<Match?>).data!!
                if (round < DecorumEngine.MAX_ROUNDS) {
                    assertEquals(MatchStatus.ROUND_SUMMARY, match.parsedStatus)
                    vm.advanceNextRound()
                    advanceTimeBy(800L)
                    advanceUntilIdle()
                } else {
                    assertEquals(MatchStatus.FINISHED, match.parsedStatus)
                    assertTrue(match.winnerSeatId.isNotBlank())
                }
            }

            // Local emoji chat and instant replay work offline
            vm.sendChatMessage("Well played!", "👏")
            val messages = (vm.messagesState.value as UiState.Success).data
            assertTrue(messages.any { it.text == "Well played!" })

            vm.restartSameTable()
            val restarted = (vm.matchState.value as UiState.Success<Match?>).data
            assertNotNull(restarted)
            assertEquals(1L, restarted!!.roundNumber)
            assertEquals(MatchStatus.BIDDING, restarted.parsedStatus)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
