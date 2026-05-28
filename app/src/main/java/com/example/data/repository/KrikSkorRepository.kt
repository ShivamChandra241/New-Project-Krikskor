package com.example.data.repository

import com.example.data.dao.BallDeliveryDao
import com.example.data.dao.MatchDao
import com.example.data.dao.PlayerDao
import com.example.data.entities.BallDeliveryEntity
import com.example.data.entities.MatchEntity
import com.example.data.entities.PlayerEntity
import com.example.data.sync.SyncPipeline
import kotlinx.coroutines.flow.Flow

class KrikSkorRepository(
    val playerDao: PlayerDao,
    val matchDao: MatchDao,
    val ballDeliveryDao: BallDeliveryDao,
    val analyticsDao: com.example.data.dao.AnalyticsDao
) {
    // Player operations
    suspend fun insertPlayer(player: PlayerEntity): Long = playerDao.insertPlayer(player)
    suspend fun getPlayerById(id: Long): PlayerEntity? = playerDao.getPlayerById(id)
    fun getPlayerFlow(id: Long): Flow<PlayerEntity?> = playerDao.getPlayerFlow(id)
    val allPlayers: Flow<List<PlayerEntity>> = playerDao.getAllPlayers()
    suspend fun getAllPlayersList(): List<PlayerEntity> = playerDao.getAllPlayersList()

    // Match operations
    suspend fun insertMatch(match: MatchEntity) = matchDao.insertMatch(match)
    suspend fun endMatch(matchId: String) = matchDao.endMatch(matchId)
    suspend fun abandonMatch(matchId: String) = matchDao.abandonMatch(matchId)
    suspend fun getActiveMatch(): MatchEntity? = matchDao.getActiveMatch()
    fun getMatchFlow(matchId: String): Flow<MatchEntity?> = matchDao.getMatchFlow(matchId)
    suspend fun getMatchById(matchId: String): MatchEntity? = matchDao.getMatchById(matchId)

    // Ball Delivery operations
    suspend fun insertDelivery(delivery: BallDeliveryEntity): Long = ballDeliveryDao.insertDelivery(delivery)
    fun getDeliveriesForOver(matchId: String, inningsNumber: Int, overNumber: Int): Flow<List<BallDeliveryEntity>> =
        ballDeliveryDao.getDeliveriesForOver(matchId, inningsNumber, overNumber)
    fun getDeliveriesForInnings(matchId: String, inningsNumber: Int): Flow<List<BallDeliveryEntity>> =
        ballDeliveryDao.getDeliveriesForInnings(matchId, inningsNumber)

    // Math Engine reactive states
    fun getTotalRuns(matchId: String, inningsNumber: Int): Flow<Int> = ballDeliveryDao.getTotalRuns(matchId, inningsNumber)
    fun getTotalWickets(matchId: String, inningsNumber: Int): Flow<Int> = ballDeliveryDao.getTotalWickets(matchId, inningsNumber)

    // Math Engine sync methods
    suspend fun getTotalRunsSync(matchId: String, inningsNumber: Int): Int = ballDeliveryDao.getTotalRunsSync(matchId, inningsNumber)
    suspend fun getTotalWicketsSync(matchId: String, inningsNumber: Int): Int = ballDeliveryDao.getTotalWicketsSync(matchId, inningsNumber)
    suspend fun deleteDeliveriesForOver(matchId: String, inningsNumber: Int, overNumber: Int) =
        ballDeliveryDao.deleteDeliveriesForOver(matchId, inningsNumber, overNumber)

    suspend fun deleteDeliveryById(deliveryId: Long) =
        ballDeliveryDao.deleteDeliveryById(deliveryId)

    // Zero-Cost Firebase Sync Pipeline
    suspend fun syncMatch(matchId: String, matchDataJson: String, baseUrl: String? = null): Boolean {
        return if (baseUrl != null) {
            SyncPipeline.syncMatchToFirebase(matchId, matchDataJson, baseUrl)
        } else {
            SyncPipeline.syncMatchToFirebase(matchId, matchDataJson)
        }
    }
}
