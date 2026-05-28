package com.example.data.dao

import androidx.room.*
import com.example.data.entities.BallDeliveryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BallDeliveryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDelivery(delivery: BallDeliveryEntity): Long

    @Query("SELECT * FROM ball_deliveries WHERE matchId = :matchId AND inningsNumber = :inningsNumber AND overNumber = :overNumber ORDER BY deliveryId ASC")
    fun getDeliveriesForOver(matchId: String, inningsNumber: Int, overNumber: Int): Flow<List<BallDeliveryEntity>>

    @Query("SELECT * FROM ball_deliveries WHERE matchId = :matchId AND inningsNumber = :inningsNumber ORDER BY deliveryId ASC")
    fun getDeliveriesForInnings(matchId: String, inningsNumber: Int): Flow<List<BallDeliveryEntity>>

    @Query("""
        SELECT COALESCE(SUM(runsScored + 
            (CASE WHEN isWide = 1 THEN 1 ELSE 0 END) + 
            (CASE WHEN isNoBall = 1 THEN 1 ELSE 0 END)
        ), 0) 
        FROM ball_deliveries 
        WHERE matchId = :matchId AND inningsNumber = :inningsNumber
    """)
    fun getTotalRuns(matchId: String, inningsNumber: Int): Flow<Int>

    @Query("""
        SELECT COALESCE(SUM(runsScored + 
            (CASE WHEN isWide = 1 THEN 1 ELSE 0 END) + 
            (CASE WHEN isNoBall = 1 THEN 1 ELSE 0 END)
        ), 0) 
        FROM ball_deliveries 
        WHERE matchId = :matchId AND inningsNumber = :inningsNumber
    """)
    suspend fun getTotalRunsSync(matchId: String, inningsNumber: Int): Int

    @Query("SELECT COUNT(*) FROM ball_deliveries WHERE matchId = :matchId AND inningsNumber = :inningsNumber AND isWicket = 1")
    fun getTotalWickets(matchId: String, inningsNumber: Int): Flow<Int>

    @Query("SELECT COUNT(*) FROM ball_deliveries WHERE matchId = :matchId AND inningsNumber = :inningsNumber AND isWicket = 1")
    suspend fun getTotalWicketsSync(matchId: String, inningsNumber: Int): Int

    @Query("DELETE FROM ball_deliveries WHERE matchId = :matchId")
    suspend fun deleteDeliveriesForMatch(matchId: String)

    @Query("DELETE FROM ball_deliveries WHERE matchId = :matchId AND inningsNumber = :inningsNumber AND overNumber = :overNumber")
    suspend fun deleteDeliveriesForOver(matchId: String, inningsNumber: Int, overNumber: Int)

    @Query("DELETE FROM ball_deliveries WHERE deliveryId = :deliveryId")
    suspend fun deleteDeliveryById(deliveryId: Long)
}
