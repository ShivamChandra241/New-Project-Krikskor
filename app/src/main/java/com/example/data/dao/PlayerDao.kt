package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entities.PlayerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayer(player: PlayerEntity): Long

    @Query("UPDATE players SET overrideBatterRuns = overrideBatterRuns + :batterRuns, overrideBatterBalls = overrideBatterBalls + :batterBalls, overrideBowlerRuns = overrideBowlerRuns + :bowlerRuns, overrideBowlerBalls = overrideBowlerBalls + :bowlerBalls, overrideBowlerWickets = overrideBowlerWickets + :bowlerWickets WHERE id = :playerId")
    suspend fun addPlayerOverrides(playerId: Long, batterRuns: Int, batterBalls: Int, bowlerRuns: Int, bowlerBalls: Int, bowlerWickets: Int)


    @Query("SELECT * FROM players WHERE id = :id")
    suspend fun getPlayerById(id: Long): PlayerEntity?

    @Query("SELECT * FROM players WHERE id = :id")
    fun getPlayerFlow(id: Long): Flow<PlayerEntity?>

    @Query("SELECT * FROM players ORDER BY firstName ASC, lastName ASC")
    fun getAllPlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players ORDER BY firstName ASC, lastName ASC")
    suspend fun getAllPlayersList(): List<PlayerEntity>

    @Query("SELECT COUNT(*) FROM players")
    suspend fun getPlayerCount(): Int

    @Query("UPDATE players SET displayNameOverride = :newName WHERE id = :id")
    suspend fun updatePlayerNameOverride(id: Long, newName: String)

    @Query("UPDATE players SET firstName = :newName, displayNameOverride = :newName WHERE id = :id")
    suspend fun updatePlayerName(id: Long, newName: String)
}
