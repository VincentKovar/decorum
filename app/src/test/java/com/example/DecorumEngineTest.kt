package com.example

import com.example.model.DecorumCard
import com.example.model.DecorumEngine
import com.example.model.DecorumSuit
import com.example.model.TableCardEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DecorumEngineTest {
    @Test
    fun dealRound_dealsUniqueCardsForAllSeats() {
        val seats = listOf("u1", "u2", "u3", "u4")
        val dealt = DecorumEngine.dealRound(seats, Random(42))

        val allDealt = dealt.hands.values.flatten()
        assertEquals(28, allDealt.size)
        assertEquals(28, allDealt.toSet().size)
        assertFalse(dealt.decreeCard.code in allDealt)
    }

    @Test
    fun playableCardCodes_enforcesFollowSuitWhenHeld() {
        val hand = listOf("VELVET_05", "VELVET_13", "GILT_14")
        val playable = DecorumEngine.playableCardCodes(hand, "VELVET")
        assertEquals(setOf("VELVET_05", "VELVET_13"), playable)

        val voidPlayable = DecorumEngine.playableCardCodes(hand, "SAGE")
        assertEquals(hand.toSet(), voidPlayable)
    }

    @Test
    fun evaluateTrickWinner_decreeTrumpBeatsHighLeadSuit() {
        val entries = listOf(
            TableCardEntry("p1", DecorumCard(DecorumSuit.VELVET, 14)),
            TableCardEntry("p2", DecorumCard(DecorumSuit.SAGE, 2)), // SAGE is Decree trump
            TableCardEntry("p3", DecorumCard(DecorumSuit.GILT, 13))   // Off-suit
        )
        val winner = DecorumEngine.evaluateTrickWinner(
            tableCards = entries,
            leadSuitRaw = "VELVET",
            decreeSuitRaw = "SAGE"
        )
        assertEquals("p2", winner?.seatId)
    }

    @Test
    fun harmonyAndPrestigeCalculation_awardsExactBidAndHarmony() {
        val entries = listOf(TableCardEntry("p1", DecorumCard(DecorumSuit.VELVET, 9)))
        assertTrue(DecorumEngine.isHarmonyPlay(entries, DecorumCard(DecorumSuit.GILT, 9)))
        assertFalse(DecorumEngine.isHarmonyPlay(entries, DecorumCard(DecorumSuit.GILT, 10)))

        // Exact bid 2 == 2 tricks (+4 poise) + 1 harmony = 7
        assertEquals(7, DecorumEngine.calculateRoundPrestigeDelta(bid = 2, tricksWon = 2, harmonyBonus = 1))
        // Missed bid 3 != 1 trick = 1 + 0 + 0 = 1
        assertEquals(1, DecorumEngine.calculateRoundPrestigeDelta(bid = 3, tricksWon = 1, harmonyBonus = 0))
    }
}
