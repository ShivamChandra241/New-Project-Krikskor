package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.entities.BallDeliveryEntity
import com.example.data.entities.MatchEntity
import com.example.data.entities.PlayerEntity
import com.example.data.entities.formattedName
import com.example.data.repository.KrikSkorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

data class OverSummary(
    val overNumber: Int,
    val runsScored: Int,
    val wicketsFell: Int
)

data class DeliveryCumulative(
    val legalBalls: Int,
    val cumulativeRuns: Int,
    val isWicket: Boolean
)

data class TeamGraphData(
    val manhattanData: List<OverSummary>,
    val wormData: List<DeliveryCumulative>
)

data class Partnership(
    val wicketNumber: Int,
    val playerAName: String,
    val playerBName: String,
    val playerARuns: Int,
    val playerABalls: Int,
    val playerBRuns: Int,
    val playerBBalls: Int,
    val totalRuns: Int
)

data class OverRunRate(
    val overNumber: Int,
    val currentRunRate: Float,
    val requiredRunRate: Float? = null
)

data class AwardWinner(
    val playerId: Long,
    val name: String,
    val mainStat: String,
    val subStat: String
)

data class MatchAwards(
    val bestBatsman: AwardWinner?,
    val bestBowler: AwardWinner?,
    val playerOfTheMatch: AwardWinner?
)

sealed class ScorecardScreenUiState {
    object Loading : ScorecardScreenUiState()
    data class Success(
        val match: MatchEntity,
        val players: List<PlayerEntity>,
        val innings1Deliveries: List<BallDeliveryEntity>,
        val innings2Deliveries: List<BallDeliveryEntity>,
        val team1GraphData: TeamGraphData,
        val team2GraphData: TeamGraphData,
        val awards: MatchAwards?,
        val innings1Partnerships: List<Partnership>,
        val innings2Partnerships: List<Partnership>,
        val innings1RunRates: List<OverRunRate>,
        val innings2RunRates: List<OverRunRate>,
        val potmName: String,
        val bestBatName: String,
        val bestBowlName: String
    ) : ScorecardScreenUiState()
    data class Error(val message: String) : ScorecardScreenUiState()
}

class MatchScorecardViewModel(
    private val matchId: String,
    private val repository: KrikSkorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ScorecardScreenUiState>(ScorecardScreenUiState.Loading)
    val uiState: StateFlow<ScorecardScreenUiState> = _uiState.asStateFlow()

    init {
        loadScorecard()
    }

    fun loadScorecard() {
        _uiState.value = ScorecardScreenUiState.Loading
        viewModelScope.launch {
            try {
                val match = repository.getMatchById(matchId)
                if (match == null) {
                    _uiState.value = ScorecardScreenUiState.Error("Match not found.")
                    return@launch
                }

                val players = repository.getAllPlayersList()
                
                // Let's load deliveries for both innings reactively using combine to avoid deadlock-like nested collections
                combine(
                    repository.ballDeliveryDao.getDeliveriesForInnings(matchId, 1),
                    repository.ballDeliveryDao.getDeliveriesForInnings(matchId, 2)
                ) { list1, list2 ->
                    Pair(list1, list2)
                }.collect { (list1, list2) ->
                    val calculatedAwards = if (match.isAbandoned) {
                        null
                    } else {
                        calculateAwards(match, players, list1, list2)
                    }
                    
                    val playerMap = players.associateBy { it.id }
                    val i1Partnerships = calculatePartnerships(list1, playerMap)
                    val i2Partnerships = calculatePartnerships(list2, playerMap)

                    val i1Runs = list1.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
                        .sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
                    val targetRunsForInn2 = i1Runs + 1

                    val i1Rates = calculateRunRates(list1, null, match.totalOvers)
                    val i2Rates = calculateRunRates(list2, targetRunsForInn2, match.totalOvers)

                    _uiState.value = ScorecardScreenUiState.Success(
                        match = match,
                        players = players,
                        innings1Deliveries = list1,
                        innings2Deliveries = list2,
                        team1GraphData = aggregateGraphData(list1),
                        team2GraphData = aggregateGraphData(list2),
                        awards = calculatedAwards,
                        innings1Partnerships = i1Partnerships,
                        innings2Partnerships = i2Partnerships,
                        innings1RunRates = i1Rates,
                        innings2RunRates = i2Rates,
                        potmName = calculatedAwards?.playerOfTheMatch?.name ?: "N/A",
                        bestBatName = calculatedAwards?.bestBatsman?.name ?: "N/A",
                        bestBowlName = calculatedAwards?.bestBowler?.name ?: "N/A"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = ScorecardScreenUiState.Error(e.localizedMessage ?: "Failed to load scorecard.")
            }
        }
    }

    private fun calculateAwards(
        match: MatchEntity,
        players: List<PlayerEntity>,
        i1Deliveries: List<BallDeliveryEntity>,
        i2Deliveries: List<BallDeliveryEntity>
    ): MatchAwards {
        val playerMap = players.associateBy { it.id }
        val allDeliveries = (i1Deliveries + i2Deliveries).filterNot { it.overNumber == 0 && it.ballNumber == 0 }

        // 1. Batsman Stats compiled
        val batsmanRunsMap = mutableMapOf<Long, Int>()
        val batsmanBallsMap = mutableMapOf<Long, Int>()

        allDeliveries.forEach { d ->
            val bId = d.strikerId
            if (!d.isWide) {
                batsmanRunsMap[bId] = (batsmanRunsMap[bId] ?: 0) + d.runsScored
                batsmanBallsMap[bId] = (batsmanBallsMap[bId] ?: 0) + 1
            }
        }

        var bestBatsmanWinner: AwardWinner? = null
        var bestBatsmanScore = -1
        var bestBatsmanSR = 0.0

        batsmanRunsMap.forEach { (bId, runs) ->
            val balls = batsmanBallsMap[bId] ?: 0
            if (balls > 0) {
                val sr = (runs.toDouble() / balls) * 100.0
                if (runs > bestBatsmanScore || (runs == bestBatsmanScore && sr > bestBatsmanSR)) {
                    bestBatsmanWinner = AwardWinner(
                        playerId = bId,
                        name = playerMap[bId]?.formattedName ?: "Player #$bId",
                        mainStat = "$runs Runs",
                        subStat = "SR: ${String.format("%.1f", sr)}"
                    )
                    bestBatsmanScore = runs
                    bestBatsmanSR = sr
                }
            }
        }

        // 2. Bowler Stats compiled
        val bowlerWicketsMap = mutableMapOf<Long, Int>()
        val bowlerBallsMap = mutableMapOf<Long, Int>()
        val bowlerRunsConcededMap = mutableMapOf<Long, Int>()

        allDeliveries.forEach { d ->
            val bId = d.bowlerId
            if (!d.isWide && !d.isNoBall) {
                bowlerBallsMap[bId] = (bowlerBallsMap[bId] ?: 0) + 1
            }
            val runsConceded = d.runsScored + (if (d.isWide || d.isNoBall) 1 else 0)
            bowlerRunsConcededMap[bId] = (bowlerRunsConcededMap[bId] ?: 0) + runsConceded
            if (d.isWicket && d.wicketType != "Run Out") {
                bowlerWicketsMap[bId] = (bowlerWicketsMap[bId] ?: 0) + 1
            }
        }

        var bestBowlerWinner: AwardWinner? = null
        var bestBowlerWickets = -1
        var bestBowlerER = 9999.0

        bowlerWicketsMap.forEach { (bId, wickets) ->
            val balls = bowlerBallsMap[bId] ?: 0
            val runs = bowlerRunsConcededMap[bId] ?: 0
            if (balls > 0) {
                val er = (runs.toDouble() / (balls / 6.0))
                if (wickets > bestBowlerWickets || (wickets == bestBowlerWickets && er < bestBowlerER)) {
                    bestBowlerWinner = AwardWinner(
                        playerId = bId,
                        name = playerMap[bId]?.formattedName ?: "Player #$bId",
                        mainStat = "$wickets Wkts",
                        subStat = "Econ: ${String.format("%.2f", er)}"
                    )
                    bestBowlerWickets = wickets
                    bestBowlerER = er
                }
            }
        }

        // 3. Player of the Match Calculation
        val teamAIdsStr = match.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
        val teamBIdsStr = match.teamBPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()

        val firstInningsStrikerId = i1Deliveries.firstOrNull { it.overNumber != 0 || it.ballNumber != 0 }?.strikerId
            ?: i1Deliveries.firstOrNull()?.strikerId
        val isTeamABattedFirst = if (firstInningsStrikerId != null) teamAIdsStr.contains(firstInningsStrikerId) else true

        val inn1Runs = i1Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }.sumOf { it.runsScored + if (it.isWide || it.isNoBall) 1 else 0 }
        val inn2Runs = i2Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }.sumOf { it.runsScored + if (it.isWide || it.isNoBall) 1 else 0 }

        val tAScore = (if (isTeamABattedFirst) inn1Runs else inn2Runs) + match.adminPenaltyRunsTeamA
        val tBScore = (if (isTeamABattedFirst) inn2Runs else inn1Runs) + match.adminPenaltyRunsTeamB

        val winningTeamPlayerIds = if (tAScore > tBScore) {
            teamAIdsStr
        } else if (tBScore > tAScore) {
            teamBIdsStr
        } else {
            teamAIdsStr + teamBIdsStr
        }

        var potmWinner: AwardWinner? = null
        var maxImpactScore = -1.0

        val matchPlayerIds = teamAIdsStr + teamBIdsStr

        matchPlayerIds.forEach { pId ->
            val runs = batsmanRunsMap[pId] ?: 0
            val wickets = bowlerWicketsMap[pId] ?: 0
            val dots = allDeliveries.count { d -> d.bowlerId == pId && !d.isWide && !d.isNoBall && d.runsScored == 0 }

            val impact = (runs * 1.0) + (wickets * 25.0) + (dots * 2.0)
            val isEligible = winningTeamPlayerIds.isEmpty() || winningTeamPlayerIds.contains(pId)

            if (isEligible && (impact > maxImpactScore)) {
                potmWinner = AwardWinner(
                    playerId = pId,
                    name = playerMap[pId]?.formattedName ?: "Player #$pId",
                    mainStat = "${String.format("%.1f", impact)} Pts",
                    subStat = "R: $runs | W: $wickets | D: $dots"
                )
                maxImpactScore = impact
            }
        }

        if (potmWinner == null) {
            matchPlayerIds.forEach { pId ->
                val runs = batsmanRunsMap[pId] ?: 0
                val wickets = bowlerWicketsMap[pId] ?: 0
                val dots = allDeliveries.count { d -> d.bowlerId == pId && !d.isWide && !d.isNoBall && d.runsScored == 0 }
                val impact = (runs * 1.0) + (wickets * 25.0) + (dots * 2.0)
                if (impact > maxImpactScore) {
                    potmWinner = AwardWinner(
                        playerId = pId,
                        name = playerMap[pId]?.formattedName ?: "Player #$pId",
                        mainStat = "${String.format("%.1f", impact)} Pts",
                        subStat = "R: $runs | W: $wickets | D: $dots"
                    )
                    maxImpactScore = impact
                }
            }
        }

        return MatchAwards(bestBatsmanWinner, bestBowlerWinner, potmWinner)
    }

    private fun aggregateGraphData(deliveries: List<BallDeliveryEntity>): TeamGraphData {
        val actualDeliveries = deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
        
        val manhattan = mutableListOf<OverSummary>()
        val grouped = actualDeliveries.groupBy { it.overNumber }
        val maxOver = grouped.keys.maxOrNull() ?: 0
        for (i in 1..maxOver) {
            val overBalls = grouped[i] ?: emptyList()
            val runs = overBalls.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
            val wickets = overBalls.count { it.isWicket }
            manhattan.add(OverSummary(i, runs, wickets))
        }

        val worm = mutableListOf<DeliveryCumulative>()
        var cumulativeRuns = 0
        var legalBalls = 0
        worm.add(DeliveryCumulative(0, 0, false))

        actualDeliveries.forEach { d ->
            cumulativeRuns += d.runsScored + (if (d.isWide || d.isNoBall) 1 else 0)
            if (!d.isWide && !d.isNoBall) {
                legalBalls++
                worm.add(DeliveryCumulative(legalBalls, cumulativeRuns, d.isWicket))
            } else if (d.isWicket) {
                worm.add(DeliveryCumulative(legalBalls, cumulativeRuns, true))
            }
        }
        
        return TeamGraphData(manhattan, worm)
    }

    private fun calculatePartnerships(
        deliveries: List<BallDeliveryEntity>,
        playerMap: Map<Long, PlayerEntity>
    ): List<Partnership> {
        val list = mutableListOf<Partnership>()
        val actual = deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
        if (actual.isEmpty()) return list

        var currentWicket = 1
        var currentSet = emptySet<Long>()
        var pARuns = 0
        var pBRuns = 0
        var pABalls = 0
        var pBBalls = 0
        var pExtras = 0
        var pAId: Long? = null
        var pBId: Long? = null

        actual.forEach { d ->
            val pairSet = buildSet {
                add(d.strikerId)
                d.nonStrikerId?.let { add(it) }
            }

            if (currentSet.isEmpty()) {
                currentSet = pairSet
                pAId = d.strikerId
                pBId = d.nonStrikerId
            } else if (currentSet != pairSet) {
                val nameA = playerMap[pAId]?.formattedName ?: "Batter #$pAId"
                val nameB = playerMap[pBId]?.formattedName ?: (if (pBId != null) "Batter #$pBId" else "None")
                list.add(Partnership(
                    wicketNumber = currentWicket,
                    playerAName = nameA,
                    playerBName = nameB,
                    playerARuns = pARuns,
                    playerABalls = pABalls,
                    playerBRuns = pBRuns,
                    playerBBalls = pBBalls,
                    totalRuns = pARuns + pBRuns + pExtras
                ))
                currentWicket++
                currentSet = pairSet
                pAId = d.strikerId
                pBId = d.nonStrikerId
                pARuns = 0
                pBRuns = 0
                pABalls = 0
                pBBalls = 0
                pExtras = 0
            }

            val runs = d.runsScored
            if (d.strikerId == pAId) {
                pARuns += runs
            } else if (d.strikerId == pBId) {
                pBRuns += runs
            } else {
                pARuns += runs
            }

            if (!d.isWide) {
                if (d.strikerId == pAId) {
                    pABalls++
                } else if (d.strikerId == pBId) {
                    pBBalls++
                } else {
                    pABalls++
                }
            }

            if (d.isWide || d.isNoBall) {
                pExtras += 1
            }
        }

        if (currentSet.isNotEmpty()) {
            val nameA = playerMap[pAId]?.formattedName ?: "Batter #$pAId"
            val nameB = playerMap[pBId]?.formattedName ?: (if (pBId != null) "Batter #$pBId" else "None")
            list.add(Partnership(
                wicketNumber = currentWicket,
                playerAName = nameA,
                playerBName = nameB,
                playerARuns = pARuns,
                playerABalls = pABalls,
                playerBRuns = pBRuns,
                playerBBalls = pBBalls,
                totalRuns = pARuns + pBRuns + pExtras
            ))
        }

        return list
    }

    private fun calculateRunRates(
        deliveries: List<BallDeliveryEntity>,
        targetRuns: Int?,
        maxOvers: Int
    ): List<OverRunRate> {
        val rates = mutableListOf<OverRunRate>()
        val actual = deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
        if (actual.isEmpty()) return rates

        val grouped = actual.groupBy { it.overNumber }
        val lastOver = grouped.keys.maxOrNull() ?: 0
        
        var totalRuns = 0
        for (o in 1..lastOver) {
            val overDeliveries = grouped[o] ?: emptyList()
            val runsInOver = overDeliveries.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
            totalRuns += runsInOver
            
            val crr = if (o > 0) totalRuns.toFloat() / o.toFloat() else 0f
            
            val rrr = if (targetRuns != null) {
                val remainingRuns = targetRuns - totalRuns
                val remainingOvers = maxOvers - o
                if (remainingOvers > 0) {
                    remainingRuns.toFloat() / remainingOvers.toFloat()
                } else {
                    0f
                }
            } else {
                null
            }
            
            rates.add(OverRunRate(o, crr, rrr))
        }
        return rates
    }

    companion object {
        fun provideFactory(
            matchId: String,
            repository: KrikSkorRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(MatchScorecardViewModel::class.java)) {
                    return MatchScorecardViewModel(matchId, repository) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class")
            }
        }
    }
}
