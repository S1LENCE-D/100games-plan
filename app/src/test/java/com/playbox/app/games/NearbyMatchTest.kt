package com.playbox.app.games

import com.playbox.app.games.nearby.ConnectFourMatch
import com.playbox.app.games.nearby.ReversiMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyMatchTest {
    @Test
    fun `connect four host and guest stay in sync`() {
        val host = ConnectFourMatch(localPlayer = 1)
        val guest = ConnectFourMatch(localPlayer = 2)
        val hostMoves = listOf(0, 1, 2, 3)
        val guestMoves = listOf(5, 5, 5)
        hostMoves.forEachIndexed { index, column ->
            assertTrue(host.dropLocal(column))
            assertTrue(guest.dropRemote(column))
            assertEquals(host.board, guest.board)
            if (index < guestMoves.size) {
                assertTrue(guest.dropLocal(guestMoves[index]))
                assertTrue(host.dropRemote(guestMoves[index]))
                assertEquals(host.board, guest.board)
            }
        }
        assertEquals(1, host.winner)
        assertEquals(1, guest.winner)
        assertTrue(host.isGameOver)
        assertTrue(guest.isGameOver)
    }

    @Test
    fun `reversi host and guest stay in sync`() {
        val host = ReversiMatch(localPlayer = 1)
        val guest = ReversiMatch(localPlayer = 2)
        assertTrue(host.playLocal(19))
        assertTrue(guest.playRemote(19))
        assertEquals(host.board, guest.board)
        assertEquals(2, guest.currentPlayer)
        val whiteMove = guest.legalMoves.first()
        assertTrue(guest.playLocal(whiteMove))
        assertTrue(host.playRemote(whiteMove))
        assertEquals(host.board, guest.board)
        assertEquals(host.blackCount, guest.blackCount)
        assertEquals(host.whiteCount, guest.whiteCount)
    }

    @Test
    fun `connect four rejects a remote move on the local turn`() {
        val host = ConnectFourMatch(localPlayer = 1)
        val guest = ConnectFourMatch(localPlayer = 2)
        assertTrue(host.dropLocal(0))
        assertTrue(guest.dropRemote(0))
        // Current turn belongs to guest; a remote (host) move must be rejected.
        assertFalse(guest.dropRemote(1))
        assertTrue(guest.dropLocal(1))
        assertTrue(host.dropRemote(1))
        // Current turn belongs to host; a remote (guest) move must be rejected.
        assertFalse(host.dropRemote(2))
    }

    @Test
    fun `reversi rejects a remote move on the local turn`() {
        val host = ReversiMatch(localPlayer = 1)
        val guest = ReversiMatch(localPlayer = 2)
        assertTrue(host.playLocal(19))
        assertTrue(guest.playRemote(19))
        // Current turn belongs to guest (white); guest cannot apply a remote move.
        assertFalse(guest.playRemote(guest.legalMoves.first()))
    }
}
