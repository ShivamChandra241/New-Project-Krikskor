package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.KrikSkorDatabase
import com.example.data.entities.BallDeliveryEntity
import com.example.data.entities.MatchEntity
import com.example.data.entities.PlayerEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMathEngineTest {

    private lateinit var database: KrikSkorDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            KrikSkorDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testPlayerInsertionAndFetch() = runBlocking {
        val playerDao = database.playerDao()
        val player = PlayerEntity(
            firstName = "Shivam",
            lastName = "Chandra",
            displayNameOverride = "C Shivam"
        )
        val id = playerDao.insertPlayer(player)
        val fetchedPlayer = playerDao.getPlayerById(id)
        
        assertNotNull(fetchedPlayer)
        assertEquals("Shivam", fetchedPlayer?.firstName)
        assertEquals("Chandra", fetchedPlayer?.lastName)
        assertEquals("C Shivam", fetchedPlayer?.displayNameOverride)
    }

    @Test
    fun testActiveMatchAndPocketDialGuard() = runBlocking {
        val matchDao = database.matchDao()
        
        // Assert initially null
        assertNull(matchDao.getActiveMatch())

        val match1 = MatchEntity(
            matchId = "match_001",
            dateString = "2026-05-23",
            timeString = "10:00",
            teamAName = "Rockers",
            teamBName = "Strikers",
            totalOvers = 5,
            hostDeviceToken = "token_xyz",
            isCompleted = false
        )
        matchDao.insertMatch(match1)

        val activeMatch = matchDao.getActiveMatch()
        assertNotNull(activeMatch)
        assertEquals("match_001", activeMatch?.matchId)

        // Complete the match
        matchDao.endMatch("match_001")
        assertNull(matchDao.getActiveMatch())
    }

    @Test
    fun testMathEngineRunsAndWickets() = runBlocking {
        val matchId = "test_match"
        val innings = 1
        
        val deliveryDao = database.ballDeliveryDao()

        // Insert first ball: 4 runs scored
        deliveryDao.insertDelivery(
            BallDeliveryEntity(
                matchId = matchId,
                inningsNumber = innings,
                overNumber = 0,
                ballNumber = 1,
                bowlerId = 1L,
                strikerId = 2L,
                nonStrikerId = 3L,
                runsScored = 4,
                isOneDeclare = false,
                isNoBall = false,
                isWide = false,
                isWicket = false,
                isFreeHit = false
            )
        )

        // Insert second ball: wide ball (runsScored=0, isWide=true -> counts as 1 run)
        deliveryDao.insertDelivery(
            BallDeliveryEntity(
                matchId = matchId,
                inningsNumber = innings,
                overNumber = 0,
                ballNumber = 2,
                bowlerId = 1L,
                strikerId = 2L,
                nonStrikerId = 3L,
                runsScored = 0,
                isOneDeclare = false,
                isNoBall = false,
                isWide = true,
                isWicket = false,
                isFreeHit = false
            )
        )

        // Insert third ball: No Ball + 1 run off bat (runsScored=1, isNoBall=true -> counts as 2 runs: 1 off bat + 1 extra)
        deliveryDao.insertDelivery(
            BallDeliveryEntity(
                matchId = matchId,
                inningsNumber = innings,
                overNumber = 0,
                ballNumber = 3,
                bowlerId = 1L,
                strikerId = 2L,
                nonStrikerId = 3L,
                runsScored = 1,
                isOneDeclare = false,
                isNoBall = true,
                isWide = false,
                isWicket = false,
                isFreeHit = false
            )
        )

        // Insert fourth ball: Wicket (isWicket=true, runsScored=0)
        deliveryDao.insertDelivery(
            BallDeliveryEntity(
                matchId = matchId,
                inningsNumber = innings,
                overNumber = 0,
                ballNumber = 4,
                bowlerId = 1L,
                strikerId = 2L,
                nonStrikerId = 3L,
                runsScored = 0,
                isOneDeclare = false,
                isNoBall = false,
                isWide = false,
                isWicket = true,
                wicketType = "Bowled",
                isFreeHit = false
            )
        )

        // Verify runs:
        // Ball 1: 4 runs (bat)
        // Ball 2: 1 run (wide)
        // Ball 3: 2 runs (1 off bat + 1 extra)
        // Ball 4: 0 runs
        // Total should be: 4 + 1 + 2 + 0 = 7 runs.
        
        val totalRuns = deliveryDao.getTotalRuns(matchId, innings).first()
        val totalRunsSync = deliveryDao.getTotalRunsSync(matchId, innings)
        assertEquals(7, totalRuns)
        assertEquals(7, totalRunsSync)

        // Verify wickets: 1 wicket (Ball 4)
        val totalWickets = deliveryDao.getTotalWickets(matchId, innings).first()
        val totalWicketsSync = deliveryDao.getTotalWicketsSync(matchId, innings)
        assertEquals(1, totalWickets)
        assertEquals(1, totalWicketsSync)
    }
}
