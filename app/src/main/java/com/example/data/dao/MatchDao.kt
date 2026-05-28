package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entities.MatchEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatch(match: MatchEntity)

    @Query("UPDATE matches SET isCompleted = 1 WHERE matchId = :matchId")
    suspend fun endMatch(matchId: String)

    @Query("UPDATE matches SET isCompleted = 1, isAbandoned = 1 WHERE matchId = :matchId")
    suspend fun abandonMatch(matchId: String)

    @Query("SELECT * FROM matches WHERE isCompleted = 0 ORDER BY dateString DESC, timeString DESC LIMIT 1")
    suspend fun getActiveMatch(): MatchEntity?

    @Query("SELECT * FROM matches WHERE matchId = :matchId")
    fun getMatchFlow(matchId: String): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE matchId = :matchId")
    suspend fun getMatchById(matchId: String): MatchEntity?

    @Query("SELECT * FROM matches ORDER BY dateString DESC, timeString DESC LIMIT 1")
    suspend fun getLastMatch(): MatchEntity?

    @Query("DELETE FROM matches WHERE matchId = :matchId")
    suspend fun deleteMatch(matchId: String)

    @Query("SELECT DISTINCT * FROM matches ORDER BY dateString DESC, timeString DESC")
    fun getAllMatches(): Flow<List<MatchEntity>>
}
