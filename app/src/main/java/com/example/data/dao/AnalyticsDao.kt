package com.example.data.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class PlayerScore(
    val playerId: Long,
    val playerName: String,
    val displayOverride: String?,
    // Matches
    val matchesPlayed: Int = 0,
    val inningsPlayed: Int = 0,
    // Batting
    val runsScored: Int,
    val ballsFaced: Int,
    val highestScore: Int = 0,
    val fours: Int,
    val sixes: Int,
    val onesDeclare: Int = 0,
    val goldenDucks: Int,
    val silverDucks: Int = 0,
    // Bowling
    val wickets: Int,
    val ballsBowled: Int = 0,
    val runsConceded: Int = 0,
    val dotBallsBowled: Int = 0,
    val maidens: Int,
    val wicketMaidens: Int,
    val wides: Int = 0,
    val noBalls: Int = 0,
    // Fielding
    val runOuts: Int
)

@Dao
interface AnalyticsDao {

    @Query("""
        SELECT p.id as playerId, p.firstName || COALESCE(' ' || p.lastName, '') as playerName, p.displayNameOverride as displayOverride,
        
        COALESCE((SELECT COUNT(DISTINCT bd.matchId) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND (bd.strikerId = p.id OR bd.nonStrikerId = p.id OR bd.bowlerId = p.id) AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as matchesPlayed,
        COALESCE((SELECT COUNT(DISTINCT bd.matchId) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.strikerId = p.id AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as inningsPlayed,
        
        COALESCE((SELECT SUM(runsScored) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.strikerId = p.id AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) + p.overrideBatterRuns as runsScored,
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.strikerId = p.id AND bd.isWide = 0 AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) + p.overrideBatterBalls as ballsFaced,
        
        COALESCE((SELECT MAX(rScored) FROM (SELECT bd.matchId, SUM(bd.runsScored) as rScored FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.strikerId = p.id AND (:isOverall = 1 OR m.dateString = :dateFilter) GROUP BY bd.matchId)), 0) as highestScore,
        
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.strikerId = p.id AND bd.runsScored = 4 AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as fours,
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.strikerId = p.id AND bd.runsScored = 6 AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as sixes,
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.strikerId = p.id AND bd.isOneDeclare = 1 AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as onesDeclare,

        COALESCE((
            SELECT COUNT(*) FROM (
                SELECT bd.matchId, bd.inningsNumber, bd.strikerId, COUNT(*) as bFaced, SUM(bd.runsScored) as rScored, SUM(bd.isWicket) as isOut
                FROM ball_deliveries bd
                JOIN matches m ON bd.matchId = m.matchId
                WHERE m.isAbandoned = 0 AND bd.isWide = 0 AND (:isOverall = 1 OR m.dateString = :dateFilter)
                GROUP BY bd.matchId, bd.inningsNumber, bd.strikerId
            ) WHERE strikerId = p.id AND bFaced = 1 AND rScored = 0 AND isOut > 0
        ), 0) as goldenDucks,
        
        COALESCE((
            SELECT COUNT(*) FROM (
                SELECT bd.matchId, bd.inningsNumber, bd.strikerId, COUNT(*) as bFaced, SUM(bd.runsScored) as rScored, SUM(bd.isWicket) as isOut
                FROM ball_deliveries bd
                JOIN matches m ON bd.matchId = m.matchId
                WHERE m.isAbandoned = 0 AND bd.isWide = 0 AND (:isOverall = 1 OR m.dateString = :dateFilter)
                GROUP BY bd.matchId, bd.inningsNumber, bd.strikerId
            ) WHERE strikerId = p.id AND bFaced = 2 AND rScored = 0 AND isOut > 0
        ), 0) as silverDucks,
        
        COALESCE((SELECT SUM(isWicket) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.bowlerId = p.id AND bd.wicketType != 'Run Out' AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) + p.overrideBowlerWickets as wickets,
        
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.bowlerId = p.id AND bd.isWide = 0 AND bd.isNoBall = 0 AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) + p.overrideBowlerBalls as ballsBowled,
        COALESCE((SELECT SUM(runsScored + CASE WHEN isWide = 1 OR isNoBall = 1 THEN 1 ELSE 0 END) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.bowlerId = p.id AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) + p.overrideBowlerRuns as runsConceded,
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.bowlerId = p.id AND bd.runsScored = 0 AND bd.isWide = 0 AND bd.isNoBall = 0 AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as dotBallsBowled,
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.bowlerId = p.id AND bd.isWide = 1 AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as wides,
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.bowlerId = p.id AND bd.isNoBall = 1 AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as noBalls,
        
        COALESCE((
            SELECT COUNT(*) FROM (
                SELECT bd.matchId, bd.inningsNumber, bd.bowlerId, bd.overNumber, SUM(bd.runsScored) as rScored, COUNT(CASE WHEN bd.isWide = 0 AND bd.isNoBall = 0 THEN 1 END) as bBowled, SUM(bd.isWicket) as wTaken
                FROM ball_deliveries bd
                JOIN matches m ON bd.matchId = m.matchId
                WHERE m.isAbandoned = 0 AND (:isOverall = 1 OR m.dateString = :dateFilter)
                GROUP BY bd.matchId, bd.inningsNumber, bd.bowlerId, bd.overNumber
            ) WHERE bowlerId = p.id AND rScored = 0 AND bBowled >= 6
        ), 0) as maidens,
        
        COALESCE((
            SELECT COUNT(*) FROM (
                SELECT bd.matchId, bd.inningsNumber, bd.bowlerId, bd.overNumber, SUM(bd.runsScored) as rScored, COUNT(CASE WHEN bd.isWide = 0 AND bd.isNoBall = 0 THEN 1 END) as bBowled, SUM(bd.isWicket) as wTaken
                FROM ball_deliveries bd
                JOIN matches m ON bd.matchId = m.matchId
                WHERE m.isAbandoned = 0 AND (:isOverall = 1 OR m.dateString = :dateFilter)
                GROUP BY bd.matchId, bd.inningsNumber, bd.bowlerId, bd.overNumber
            ) WHERE bowlerId = p.id AND rScored = 0 AND bBowled >= 6 AND wTaken > 0
        ), 0) as wicketMaidens,
        
        COALESCE((SELECT COUNT(*) FROM ball_deliveries bd JOIN matches m ON bd.matchId = m.matchId WHERE m.isAbandoned = 0 AND bd.wicketType = 'Run Out' AND (bd.runOutDismissedPlayerId = p.id) AND (:isOverall = 1 OR m.dateString = :dateFilter)), 0) as runOuts
        
        FROM players p
    """)
    fun getPlayerStats(isOverall: Boolean, dateFilter: String): Flow<List<PlayerScore>>
}
