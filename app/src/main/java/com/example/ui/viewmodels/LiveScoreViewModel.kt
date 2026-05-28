package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.entities.BallDeliveryEntity
import com.example.data.repository.KrikSkorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.example.data.entities.PlayerEntity

data class LiveScoreUiState(
    val totalRuns: Int = 0,
    val wickets: Int = 0,
    val oversCompleted: Int = 0,
    val ballsInCurrentOver: Int = 0,
    val maxOvers: Int = 5,
    val runRate: Float = 0.0f,
    val strikerName: String = "Striker",
    val strikerRuns: Int = 0,
    val strikerBalls: Int = 0,
    val nonStrikerName: String = "Non-Striker",
    val nonStrikerRuns: Int = 0,
    val nonStrikerBalls: Int = 0,
    val bowlerName: String = "Bowler",
    val bowlerOvers: Int = 0,
    val bowlerBalls: Int = 0,
    val bowlerMaidens: Int = 0,
    val bowlerRuns: Int = 0,
    val bowlerWickets: Int = 0,
    val currentOverDeliveries: List<BallDeliveryEntity> = emptyList(),
    val matchId: String,
    val inningsNumber: Int = 1,
    val showOverSummaryDialog: Boolean = false,
    val showBowlerChange: Boolean = false,
    val ghostEditModeActive: Boolean = false,
    val ghostEditDeliveryId: Long? = null,
    val isCommonPlayerBattingNext: Boolean = false, // Simulation flag for mid-over swap
    val isViewerMode: Boolean = false, // Phase 6: Passive Viewer UI State
    
    // Phase 8: Resilience & Analytics
    val showUndoOverEndFailsafe: Boolean = false,
    val erasedGhostDeliveries: List<BallDeliveryEntity> = emptyList(),
    val isFreeHitActive: Boolean = false,
    val showWicketWizard: Boolean = false,
    val showDeadBallWarning: Boolean = false,
    val battingTeamPlayers: List<com.example.data.entities.PlayerEntity> = emptyList(),
    val bowlingTeamPlayers: List<com.example.data.entities.PlayerEntity> = emptyList(),
    val dismissedPlayerIds: Set<Long> = emptySet(),
    val currentStrikerId: Long = 1L,
    val currentNonStrikerId: Long? = 2L, // nullable for LMS
    val currentBowlerId: Long = 3L,
    val match: com.example.data.entities.MatchEntity? = null,
    
    // Phase 10: Admin Tools
    val showAdminTools: Boolean = false,
    val showWithdrawPlayerSearch: Boolean = false,
    val showNextBowlerSearch: Boolean = false,
    val targetRuns: Int? = null,
    val isEditingCompletedOver: Boolean = false,
    val ghostEditTargetIndex: Int? = null,
    val ghostEditOriginalDeliveries: List<BallDeliveryEntity> = emptyList(),
    val ghostEditWarningDialogVisible: Boolean = false,
    val ghostEditLongPressedIndex: Int? = null,
    val inningsDeliveries: List<BallDeliveryEntity> = emptyList(),
    val showInnings2WalkOut: Boolean = false,
    val isWiggleMode: Boolean = false,
    val substitutionRole: String? = null,
    val allPlayers: List<PlayerEntity> = emptyList()
) {
    val matchScore: Int get() = totalRuns
    val matchWickets: Int get() = wickets
}

class LiveScoreViewModel(
    private val repository: KrikSkorRepository,
    private val initialMatchId: String,
    private val isViewer: Boolean = false
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveScoreUiState(matchId = initialMatchId))
    val uiState: StateFlow<LiveScoreUiState> = _uiState.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val strikerPlayer: StateFlow<PlayerEntity?> = _uiState
        .map { it.currentStrikerId }
        .distinctUntilChanged()
        .flatMapLatest { strikerId ->
            repository.getPlayerFlow(strikerId)
        }
        .stateIn(
            scope = viewModelScope,
            started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val nonStrikerPlayer: StateFlow<PlayerEntity?> = _uiState
        .map { it.currentNonStrikerId }
        .distinctUntilChanged()
        .flatMapLatest { nsId ->
            if (nsId != null) {
                repository.getPlayerFlow(nsId)
            } else {
                flowOf(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val bowlerPlayer: StateFlow<PlayerEntity?> = _uiState
        .map { it.currentBowlerId }
        .distinctUntilChanged()
        .flatMapLatest { bowlerId ->
            repository.getPlayerFlow(bowlerId)
        }
        .stateIn(
            scope = viewModelScope,
            started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val syncManager = com.example.data.sync.FirebaseSyncManager()
    
    val isRecalculating = MutableStateFlow(false)
    val showInningsSummaryDialog = MutableStateFlow(false)

    init {
        _uiState.update { it.copy(isViewerMode = false) }
        observeMatchState()
        viewModelScope.launch {
            repository.playerDao.getAllPlayers().collect { allPlayers ->
                val currentMatch = _uiState.value.match
                if (currentMatch != null) {
                    updateTeams(currentMatch, allPlayers)
                } else {
                    _uiState.update { state ->
                        state.copy(battingTeamPlayers = allPlayers, bowlingTeamPlayers = allPlayers, allPlayers = allPlayers)
                    }
                }
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observeMatchState() {
        viewModelScope.launch {
            repository.matchDao.getMatchFlow(_uiState.value.matchId).collect { match ->
                _uiState.update { state ->
                    val nextInnings = match?.currentInnings ?: state.inningsNumber
                    state.copy(
                        match = match,
                        maxOvers = match?.totalOvers ?: 5,
                        inningsNumber = nextInnings
                    )
                }
                if (match != null) {
                    val allPlayers = repository.getAllPlayersList()
                    updateTeams(match, allPlayers)
                }
            }
        }
        viewModelScope.launch {
            _uiState.map { it.inningsNumber }.distinctUntilChanged().flatMapLatest { inn ->
                repository.getTotalRuns(initialMatchId, inn)
            }.collect { runs ->
                _uiState.update { state -> 
                    val currentStrikerId = state.currentStrikerId
                    val match = state.match
                    val adminRuns = if (match != null) {
                        val teamAIds = match.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                        val teamBIds = match.teamBPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                        val isTeamABattingNow = teamAIds.contains(currentStrikerId) || (!teamBIds.contains(currentStrikerId))
                        if (isTeamABattingNow) match.adminPenaltyRunsTeamA else match.adminPenaltyRunsTeamB
                    } else {
                        0
                    }
                    state.copy(totalRuns = runs + adminRuns)
                }
            }
        }
        viewModelScope.launch {
            _uiState.map { it.inningsNumber }.distinctUntilChanged().flatMapLatest { inn ->
                repository.getTotalWickets(initialMatchId, inn)
            }.collect { wickets ->
                _uiState.update { it.copy(wickets = wickets) }
            }
        }
        viewModelScope.launch {
            _uiState.map { it.inningsNumber }.distinctUntilChanged().flatMapLatest { inn ->
                repository.getDeliveriesForInnings(initialMatchId, inn)
            }.collect { deliveries ->
                val outIds = deliveries.filter { it.isWicket }.map { 
                    it.runOutDismissedPlayerId ?: it.strikerId 
                }.toSet()

                if (deliveries.isEmpty()) {
                    _uiState.update { it.copy(dismissedPlayerIds = outIds, totalRuns = 0, wickets = 0, oversCompleted = 0, ballsInCurrentOver = 0, runRate = 0.0f) }
                    return@collect
                }

                val opener = deliveries.firstOrNull { it.overNumber == 0 && it.ballNumber == 0 } ?: deliveries.first()
                var currentStrikerId = opener.strikerId
                var currentNonStrikerId = opener.nonStrikerId
                var currentBowlerId = opener.bowlerId
                
                val playerRuns = mutableMapOf<Long, Int>()
                val playerBalls = mutableMapOf<Long, Int>()
                
                var ballsInCurrentOver = 0
                var oversCompleted = 0
                
                var reconstructedFreeHit = false
                val actualDeliveries = deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
                
                for (i in actualDeliveries.indices) {
                    val d = actualDeliveries[i]
                    
                    reconstructedFreeHit = if (d.isNoBall) {
                        true
                    } else if (d.isWide) {
                        reconstructedFreeHit
                    } else {
                        false
                    }
                    
                    currentStrikerId = d.strikerId
                    currentNonStrikerId = d.nonStrikerId
                    currentBowlerId = d.bowlerId
                    
                    if (!d.isWide) {
                        playerBalls[d.strikerId] = (playerBalls[d.strikerId] ?: 0) + 1
                    }
                    if (!d.isWide) {
                        playerRuns[d.strikerId] = (playerRuns[d.strikerId] ?: 0) + d.runsScored
                    }
                    
                    if (!d.isWide && !d.isNoBall) {
                        ballsInCurrentOver++
                        if (ballsInCurrentOver >= 6) {
                            ballsInCurrentOver = 0
                            oversCompleted++
                        }
                    }
                    
                    if (d.isWicket) {
                        val outId = d.runOutDismissedPlayerId ?: d.strikerId
                        val survivingBatterId = if (outId == d.strikerId) d.nonStrikerId else d.strikerId
                        val nextStrId = d.whoFacesNextId
                        val newBattId = d.newBatterId
                        
                        if (newBattId != null) {
                            if (nextStrId == survivingBatterId) {
                                currentStrikerId = survivingBatterId ?: currentStrikerId
                                currentNonStrikerId = newBattId
                            } else {
                                currentStrikerId = newBattId
                                currentNonStrikerId = survivingBatterId
                            }
                        } else {
                            currentStrikerId = survivingBatterId ?: currentStrikerId
                            currentNonStrikerId = null
                        }
                    }
                    
                    if (i == actualDeliveries.size - 1) {
                        if (!d.isWicket) {
                            if (d.runsScored % 2 == 1 && !d.isOneDeclare) {
                                val temp = currentStrikerId
                                currentStrikerId = currentNonStrikerId ?: currentStrikerId
                                currentNonStrikerId = temp
                            }
                            if (!d.isWide && !d.isNoBall && ballsInCurrentOver == 0) {
                                val temp = currentStrikerId
                                currentStrikerId = currentNonStrikerId ?: currentStrikerId
                                currentNonStrikerId = temp
                            }
                        }
                    }
                }
                
                val currentStateLoc = _uiState.value
                val nextOverStarts = (oversCompleted > 0 && ballsInCurrentOver == 0 && (actualDeliveries.isEmpty() || actualDeliveries.last().overNumber < oversCompleted))
                val targetBowlerId = if (nextOverStarts) {
                    currentStateLoc.currentBowlerId
                } else {
                    currentBowlerId
                }

                val striker = repository.getPlayerById(currentStrikerId)
                val nonStriker = currentNonStrikerId?.let { repository.getPlayerById(it) }
                val bowler = repository.getPlayerById(targetBowlerId)
                
                _uiState.update { state ->
                    val activeStrikerId = currentStrikerId
                    val activeNonStrikerId = currentNonStrikerId
                    val activeBowlerId = targetBowlerId
                    
                    val sName = striker?.let { formatPlayerName("${it.firstName} ${it.lastName ?: ""}") } ?: "Striker"
                    val nsName = nonStriker?.let { formatPlayerName("${it.firstName} ${it.lastName ?: ""}") } ?: "Non-Striker"
                    val bName = bowler?.let { formatPlayerName("${it.firstName} ${it.lastName ?: ""}") } ?: "Bowler"
                    
                    var activeBowlerRuns = 0
                    var activeBowlerWickets = 0
                    var activeBowlerBalls = 0
                    
                    for (d in actualDeliveries) {
                        if (d.bowlerId == activeBowlerId) {
                            val validRunMultiplier = if (d.isWide || d.isNoBall) 1 else 0
                            activeBowlerRuns += d.runsScored + validRunMultiplier
                            if (d.isWicket) {
                                  activeBowlerWickets++
                            }
                            if (!d.isWide && !d.isNoBall) {
                                  activeBowlerBalls++
                            }
                        }
                    }

                    val totalRunsCalculated = actualDeliveries.sumOf { d -> 
                        d.runsScored + if (d.isWide || d.isNoBall) 1 else 0 
                    }
                    val wicketsCalculated = actualDeliveries.count { d -> d.isWicket }

                    val match = state.match
                    val adminRuns = if (match != null) {
                        val teamAIds = match.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                        val teamBIds = match.teamBPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                        val isTeamABattingNow = teamAIds.contains(activeStrikerId) || (!teamBIds.contains(activeStrikerId))
                        if (isTeamABattingNow) match.adminPenaltyRunsTeamA else match.adminPenaltyRunsTeamB
                    } else {
                        0
                    }
                    val finalTotalRuns = totalRunsCalculated + adminRuns
                    val oversAsFloat = oversCompleted + (ballsInCurrentOver.toFloat() / 6f)
                    val calculatedRunRate = if (oversAsFloat == 0f) 0f else finalTotalRuns.toFloat() / oversAsFloat
                    
                    val hasCurrentOverDeliveries = actualDeliveries.any { it.overNumber == oversCompleted }
                    val computedCurrentOverDeliveries = if (hasCurrentOverDeliveries) {
                        actualDeliveries.filter { it.overNumber == oversCompleted }
                    } else if (oversCompleted > 0) {
                        val lastOverBowlerId = actualDeliveries.lastOrNull()?.bowlerId
                        if (state.currentBowlerId != lastOverBowlerId && state.currentOverDeliveries.isEmpty()) {
                            emptyList()
                        } else {
                            actualDeliveries.filter { it.overNumber == oversCompleted - 1 }
                        }
                    } else {
                        emptyList()
                    }

                    state.copy(
                        totalRuns = finalTotalRuns,
                        wickets = wicketsCalculated,
                        oversCompleted = oversCompleted,
                        ballsInCurrentOver = ballsInCurrentOver,
                        runRate = calculatedRunRate,
                        currentStrikerId = activeStrikerId,
                        currentNonStrikerId = activeNonStrikerId,
                        currentBowlerId = activeBowlerId,
                        strikerName = sName,
                        nonStrikerName = nsName,
                        bowlerName = bName,
                        
                        strikerRuns = playerRuns[activeStrikerId] ?: 0,
                        strikerBalls = playerBalls[activeStrikerId] ?: 0,
                        nonStrikerRuns = activeNonStrikerId?.let { playerRuns[it] ?: 0 } ?: 0,
                        nonStrikerBalls = activeNonStrikerId?.let { playerBalls[it] ?: 0 } ?: 0,
                        
                        bowlerRuns = activeBowlerRuns,
                        bowlerWickets = activeBowlerWickets,
                        bowlerBalls = activeBowlerBalls,
                        
                        dismissedPlayerIds = outIds,
                        inningsDeliveries = deliveries,
                        currentOverDeliveries = computedCurrentOverDeliveries,
                        isFreeHitActive = reconstructedFreeHit
                    )
                }
                val currentMatch = _uiState.value.match
                if (currentMatch != null) {
                    val allPlayers = repository.getAllPlayersList()
                    updateTeams(currentMatch, allPlayers)
                }
            }
        }
        viewModelScope.launch {
            repository.getTotalRuns(initialMatchId, 1).collect { firstInningsRuns ->
                _uiState.update { it.copy(targetRuns = firstInningsRuns + 1) }
            }
        }
    }

    // Phase 4: Mid-Over Swap Logic (Common Player)
    private fun handleBowlerChangeLogic(isWicket: Boolean) {
        val state = _uiState.value
        // Logic: If a wicket falls and incoming batter is Common Player (who was also the current bowler), force 'Bowler Change'
        // For demonstration, we simulate this condition using a flag or random probability, or we can just mock it.
        // In a full implementation, we'd check the match's commonPlayerId == state.bowlerId and == nextBatterId.
        if (isWicket && state.isCommonPlayerBattingNext) {
            _uiState.update { it.copy(showBowlerChange = true) }
        }
    }

    fun dismissOverSummary() {
        _uiState.update { it.copy(showOverSummaryDialog = false) }
    }

    fun dismissBowlerChange() {
        _uiState.update { it.copy(showBowlerChange = false) }
    }

    fun dismissBowlerChangeAndOpenSearch() {
        _uiState.update { it.copy(
            showBowlerChange = false,
            showNextBowlerSearch = true,
            showOverSummaryDialog = false
        ) }
    }
    
    fun toggleCommonPlayerNext() {
        _uiState.update { it.copy(isCommonPlayerBattingNext = !it.isCommonPlayerBattingNext) }
    }

    // Phase 7: Wicket Wizard & Dead Ball Helpers
    fun triggerWicketWizard() {
        val currentState = _uiState.value
        val legalCount = currentState.currentOverDeliveries.count { !it.isWide && !it.isNoBall }
        if (legalCount >= 6) {
            _uiState.update { it.copy(showNextBowlerSearch = true, showOverSummaryDialog = false) }
            return
        }
        _uiState.update { it.copy(showWicketWizard = true) }
    }
    
    fun dismissWicketWizard() {
        _uiState.update { it.copy(showWicketWizard = false) }
    }
    
    fun undoLastDelivery() {
        viewModelScope.launch {
            val currentState = _uiState.value
            val deliveries = currentState.inningsDeliveries
            val actualDeliveries = deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
            val lastDelivery = actualDeliveries.lastOrNull() ?: return@launch
            
            repository.deleteDeliveryById(lastDelivery.deliveryId)
            
            val remainingActual = actualDeliveries.dropLast(1)
            var localFH = false
            for (d in remainingActual) {
                localFH = if (d.isNoBall) {
                    true
                } else if (d.isWide) {
                    localFH
                } else {
                    false
                }
            }
            
            // Also dismiss any open scoring popups/overlays to keep the state clean and unlocked
            _uiState.update { state ->
                state.copy(
                    showOverSummaryDialog = false,
                    showNextBowlerSearch = false,
                    isEditingCompletedOver = false,
                    ghostEditTargetIndex = null,
                    showWicketWizard = false,
                    isCommonPlayerBattingNext = false,
                    showBowlerChange = false,
                    showWithdrawPlayerSearch = false,
                    substitutionRole = null,
                    isWiggleMode = false,
                    isFreeHitActive = localFH
                )
            }
        }
    }
    
    fun triggerDeadBall() {
        _uiState.update { it.copy(showDeadBallWarning = true) }
    }
    
    fun dismissDeadBallWarning() {
        _uiState.update { it.copy(showDeadBallWarning = false) }
    }

    // Phase 8: Resilience & Fast-Forward

    fun reapplyGhostDelivery(delivery: BallDeliveryEntity) {
        // Remove this delivery from erased stack and apply it
        _uiState.update { state ->
            state.copy(
                erasedGhostDeliveries = state.erasedGhostDeliveries.filterNot { it.deliveryId == delivery.deliveryId }
            )
        }
        recordDelivery(
            runs = delivery.runsScored,
            isOneDeclare = delivery.isOneDeclare,
            isWide = delivery.isWide,
            isNoBall = delivery.isNoBall,
            isWicket = delivery.isWicket,
            wicketType = delivery.wicketType,
            whoGotOutId = delivery.runOutDismissedPlayerId ?: if (delivery.isWicket) _uiState.value.currentStrikerId else null
            // Ignoring strike resolver for this rapid fast-forward demo
        )
    }

    // Phase 4: Cascade Edit (Ghosting) Engine - Precise Sequential Rebuild State Machine
    fun onBallLongPressed(index: Int) {
        val state = _uiState.value
        val deliveries = state.currentOverDeliveries
        val targetDelivery = deliveries.getOrNull(index) ?: return
        
        // Block editing past/completed overs
        if (targetDelivery.overNumber < state.oversCompleted) {
            return
        }
        
        if (index >= 0 && index < deliveries.size) {
            _uiState.update {
                it.copy(
                    ghostEditWarningDialogVisible = true,
                    ghostEditLongPressedIndex = index
                )
            }
        }
    }

    fun dismissGhostEditWarning() {
        _uiState.update {
            it.copy(
                ghostEditWarningDialogVisible = false,
                ghostEditLongPressedIndex = null
            )
        }
    }

    fun confirmStartGhostEdit() {
        val index = _uiState.value.ghostEditLongPressedIndex ?: return
        val originalList = _uiState.value.currentOverDeliveries.toList()
        _uiState.update {
            it.copy(
                ghostEditModeActive = true,
                ghostEditTargetIndex = index,
                ghostEditOriginalDeliveries = originalList,
                ghostEditWarningDialogVisible = false,
                ghostEditLongPressedIndex = null
            )
        }
    }

    fun rebuildDeliveryAtTarget(
        runs: Int,
        isWide: Boolean = false,
        isNoBall: Boolean = false,
        isWicket: Boolean = false,
        isOneDeclare: Boolean = false
    ): String? {
        val targetIndex = _uiState.value.ghostEditTargetIndex ?: return "No edit target selected."
        val originalList = _uiState.value.ghostEditOriginalDeliveries
        val originalDelivery = originalList.getOrNull(targetIndex) ?: return "Original ball not found."
        
        val rebuiltDelivery = originalDelivery.copy(
            runsScored = runs,
            isWide = isWide,
            isNoBall = isNoBall,
            isWicket = isWicket,
            isOneDeclare = isOneDeclare
        )
        
        val newList = _uiState.value.currentOverDeliveries.toMutableList()
        if (targetIndex < newList.size) {
            newList[targetIndex] = rebuiltDelivery
        } else {
            newList.add(rebuiltDelivery)
        }

        // Count legal deliveries in the edited list
        val legalCount = newList.count { !it.isWide && !it.isNoBall }
        if (legalCount > 6) {
            return "An over strictly cannot contain more than 6 legal deliveries."
        }
        
        val nextTargetIndex = targetIndex + 1
        val editingDone = nextTargetIndex >= originalList.size
        
        _uiState.update { state ->
            state.copy(
                currentOverDeliveries = newList,
                ghostEditTargetIndex = if (editingDone) null else nextTargetIndex
            )
        }
        return null
    }

    fun keepOriginalScoreForTarget() {
        val targetIndex = _uiState.value.ghostEditTargetIndex ?: return
        val originalList = _uiState.value.ghostEditOriginalDeliveries
        val originalDelivery = originalList.getOrNull(targetIndex) ?: return
        
        val newList = _uiState.value.currentOverDeliveries.toMutableList()
        if (targetIndex < newList.size) {
            newList[targetIndex] = originalDelivery
        } else {
            newList.add(originalDelivery)
        }
        
        val nextTargetIndex = targetIndex + 1
        val editingDone = nextTargetIndex >= originalList.size
        
        _uiState.update { state ->
            state.copy(
                currentOverDeliveries = newList,
                ghostEditTargetIndex = if (editingDone) null else nextTargetIndex
            )
        }
    }

    fun deleteDeliveryAtTarget(): String? {
        val targetIndex = _uiState.value.ghostEditTargetIndex ?: return "No edit target selected."
        val originalList = _uiState.value.ghostEditOriginalDeliveries
        
        val newList = _uiState.value.currentOverDeliveries.toMutableList()
        if (targetIndex >= 0 && targetIndex < newList.size) {
            newList.removeAt(targetIndex)
        } else {
            return "Cannot delete: target out of bounds."
        }
        
        val newOriginalList = originalList.toMutableList()
        if (targetIndex >= 0 && targetIndex < newOriginalList.size) {
            newOriginalList.removeAt(targetIndex)
        }
        
        val editingDone = targetIndex >= newOriginalList.size
        
        _uiState.update { state ->
            state.copy(
                currentOverDeliveries = newList,
                ghostEditOriginalDeliveries = newOriginalList,
                ghostEditTargetIndex = if (editingDone) null else targetIndex
            )
        }
        return null
    }

    fun confirmGhostEdit() {
        _uiState.update { it.copy(ghostEditModeActive = false, ghostEditDeliveryId = null) }
    }

    fun recordDelivery(
        runs: Int,
        isOneDeclare: Boolean = false,
        isWide: Boolean = false,
        isNoBall: Boolean = false,
        isWicket: Boolean = false,
        wicketType: String? = null,
        whoGotOutId: Long? = null,
        newBatterIdx: Int? = null,
        whoFacesNextId: Long? = null, // New Batter or Surviving Batter
        newBatterId: Long? = null,
        wicketFielderName: String? = null
    ) {
        // Safe lock: if current over is already completed (6 legal balls), prevent any inputs and force selecting next bowler!
        val currentStateCheck = _uiState.value
        
        // Robust calculation of legal balls in the current over
        val currentOverDeliveriesList = currentStateCheck.inningsDeliveries.filter { 
            it.overNumber == currentStateCheck.oversCompleted && 
            it.inningsNumber == currentStateCheck.inningsNumber &&
            !(it.overNumber == 0 && it.ballNumber == 0)
        }
        val legalCount = currentOverDeliveriesList.count { !it.isWide && !it.isNoBall }
        
        if (legalCount >= 6) {
            _uiState.update { it.copy(showNextBowlerSearch = true, showOverSummaryDialog = false) }
            return
        }

        // Active bowler consecutive block: if start of a new over (ballsInCurrentOver == 0 && oversCompleted > 0)
        // and they haven't bowled any delivery in this over yet, and the active bowler is the same as the previous completed over's bowler, block and force next bowler select.
        if (currentStateCheck.oversCompleted > 0 && currentStateCheck.ballsInCurrentOver == 0 && currentOverDeliveriesList.isEmpty()) {
            val prevOverNo = currentStateCheck.oversCompleted - 1
            val prevOverBowlerId = currentStateCheck.inningsDeliveries.find { 
                it.overNumber == prevOverNo && 
                it.inningsNumber == currentStateCheck.inningsNumber &&
                !(it.overNumber == 0 && it.ballNumber == 0)
            }?.bowlerId
            
            if (prevOverBowlerId != null && prevOverBowlerId == currentStateCheck.currentBowlerId) {
                _uiState.update { it.copy(showNextBowlerSearch = true, showOverSummaryDialog = false) }
                return
            }
        }

        viewModelScope.launch {
            val currentState = _uiState.value
            val isSubstituteSwap = isWicket && (newBatterId != null) && (newBatterId == currentState.currentBowlerId)
            val delivery = BallDeliveryEntity(
                matchId = currentState.matchId,
                inningsNumber = currentState.inningsNumber,
                overNumber = currentState.oversCompleted,
                ballNumber = currentState.ballsInCurrentOver + 1,
                bowlerId = currentState.currentBowlerId,
                strikerId = currentState.currentStrikerId,
                nonStrikerId = currentState.currentNonStrikerId,
                runsScored = runs,
                isOneDeclare = isOneDeclare,
                isWide = isWide,
                isNoBall = isNoBall,
                isWicket = isWicket,
                wicketType = wicketType,
                runOutDismissedPlayerId = whoGotOutId,
                isFreeHit = currentState.isFreeHitActive,
                isSubstituteSwap = isSubstituteSwap,
                newBatterId = newBatterId,
                whoFacesNextId = whoFacesNextId,
                wicketFielderName = wicketFielderName
            )
            repository.insertDelivery(delivery)

            // Phase 4 Check: Now handled inside the _uiState.update directly
            
            var nextBalls = currentState.ballsInCurrentOver
            var nextOvers = currentState.oversCompleted
            var triggerOverCheckpoint = false
            
            var newOverDeliveries = currentState.currentOverDeliveries.toMutableList()
            newOverDeliveries.add(delivery)
            
            if (!isWide && !isNoBall) {
                nextBalls++
                if (nextBalls >= 6) {
                    // Phase 4: End-of-Over Checkpoint
                    triggerOverCheckpoint = true
                    nextBalls = 0
                    nextOvers++
                }
            }
            
            // We retain currentOverDeliveries so they are visible during edit flow and can be aggregated.
            // They will be cleared inside selectNextBowler when the next over actually starts.
            
            // Phase 7: Free Hit toggling
            val nextFreeHitActive = if (isNoBall) {
                true
            } else if (isWide) {
                currentState.isFreeHitActive
            } else {
                false
            }
            
            val validRunMultiplier = if (isWide || isNoBall) 1 else 0
            val nextTotalRuns = currentState.totalRuns + runs + validRunMultiplier
            val nextWickets = currentState.wickets + if(isWicket) 1 else 0

            val wicketsValue = nextWickets
            val totalPlayersVal = currentState.battingTeamPlayers.size
            val oversBowledVal = nextOvers.toFloat() + (nextBalls.toFloat() / 6f)
            val maxOversVal = currentState.maxOvers
            val currentScoreVal = nextTotalRuns
            val targetScoreVal = currentState.targetRuns ?: 0

            val maxPossibleWickets = if (currentState.match?.lastManStanding == true) {
                totalPlayersVal
            } else {
                totalPlayersVal - 1
            }

            var inningsCompleted = false
            if (currentState.inningsNumber == 1) {
                if (wicketsValue >= maxPossibleWickets || oversBowledVal >= maxOversVal) {
                    inningsCompleted = true
                }
            } else if (currentState.inningsNumber == 2) {
                if (wicketsValue >= maxPossibleWickets || oversBowledVal >= maxOversVal || currentScoreVal >= targetScoreVal) {
                    inningsCompleted = true
                }
            }

            if (inningsCompleted) {
                showInningsSummaryDialog.value = true
                triggerOverCheckpoint = false
            }

            // Strike and State Rotation Calculations
            var nextStrikerId = currentState.currentStrikerId
            var nextNonStrikerId = currentState.currentNonStrikerId
            
            var nextStrikerName = currentState.strikerName
            var nextNonStrikerName = currentState.nonStrikerName
            
            var nextStrikerRuns = currentState.strikerRuns
            var nextStrikerBalls = currentState.strikerBalls
            var nextNonStrikerRuns = currentState.nonStrikerRuns
            var nextNonStrikerBalls = currentState.nonStrikerBalls

            // If it's a valid ball, increment striker balls faced
            if (!isWide) {
                nextStrikerBalls++
            }
            
            // Add runs to striker
            if (!isWide) {
                nextStrikerRuns += runs
            }

            if (isWicket) {
                // Determine who got out and who is new
                val outId = whoGotOutId ?: currentState.currentStrikerId
                
                // Identify the surviving batter
                val survivingBatterId = if (outId == currentState.currentStrikerId) {
                    currentState.currentNonStrikerId
                } else {
                    currentState.currentStrikerId
                }
                
                // Get the surviving batter's details
                val survivingName = if (outId == currentState.currentStrikerId) currentState.nonStrikerName else currentState.strikerName
                val survivingRuns = if (outId == currentState.currentStrikerId) currentState.nonStrikerRuns else currentState.strikerRuns
                val survivingBalls = if (outId == currentState.currentStrikerId) currentState.nonStrikerBalls else currentState.strikerBalls
                
                val newBatter = newBatterId?.let { repository.getPlayerById(it) }
                val newBatterNameFormatted = newBatter?.let { formatPlayerName("${it.firstName} ${it.lastName ?: ""}") } ?: ""
                
                if (whoFacesNextId == survivingBatterId) {
                    // Surviving batter faces next
                    nextStrikerId = survivingBatterId ?: currentState.currentStrikerId
                    nextStrikerName = survivingName
                    nextStrikerRuns = survivingRuns
                    nextStrikerBalls = survivingBalls
                    
                    nextNonStrikerId = newBatterId
                    nextNonStrikerName = if (newBatterId != null) newBatterNameFormatted else ""
                    nextNonStrikerRuns = 0
                    nextNonStrikerBalls = 0
                } else {
                    // New batter faces next
                    nextStrikerId = whoFacesNextId ?: currentState.currentStrikerId
                    nextStrikerName = newBatterNameFormatted
                    nextStrikerRuns = 0
                    nextStrikerBalls = 0
                    
                    nextNonStrikerId = survivingBatterId
                    nextNonStrikerName = survivingBatterId?.let { survivingName } ?: ""
                    nextNonStrikerRuns = survivingBatterId?.let { survivingRuns } ?: 0
                    nextNonStrikerBalls = survivingBatterId?.let { survivingBalls } ?: 0
                }
            } else {
                // Normal strike rotation: odd run swaps striker and non-striker
                if (runs % 2 == 1 && !isOneDeclare) {
                    if (nextNonStrikerId != null) {
                        val tempId = nextStrikerId
                        nextStrikerId = nextNonStrikerId
                        nextNonStrikerId = tempId
                        
                        val tempName = nextStrikerName
                        nextStrikerName = nextNonStrikerName
                        nextNonStrikerName = tempName
                        
                        val tempRuns = nextStrikerRuns
                        nextStrikerRuns = nextNonStrikerRuns
                        nextNonStrikerRuns = tempRuns
                        
                        val tempBalls = nextStrikerBalls
                        nextStrikerBalls = nextNonStrikerBalls
                        nextNonStrikerBalls = tempBalls
                    }
                }
            }

            _uiState.update { state -> 
                state.copy(
                    oversCompleted = nextOvers,
                    ballsInCurrentOver = nextBalls,
                    currentOverDeliveries = newOverDeliveries,
                    currentStrikerId = nextStrikerId,
                    currentNonStrikerId = nextNonStrikerId,
                    strikerName = nextStrikerName,
                    nonStrikerName = nextNonStrikerName,
                    strikerRuns = nextStrikerRuns,
                    strikerBalls = nextStrikerBalls,
                    nonStrikerRuns = nextNonStrikerRuns,
                    nonStrikerBalls = nextNonStrikerBalls,
                    
                    bowlerRuns = state.bowlerRuns + runs + validRunMultiplier,
                    bowlerWickets = state.bowlerWickets + if(isWicket) 1 else 0,
                    bowlerBalls = state.bowlerBalls + if (!isWide && !isNoBall) 1 else 0,
                    runRate = if (nextOvers == 0 && nextBalls == 0) 0f else (state.totalRuns + runs + validRunMultiplier).toFloat() / (nextOvers + nextBalls / 6f),
                    showOverSummaryDialog = if (inningsCompleted) false else triggerOverCheckpoint,
                    showUndoOverEndFailsafe = false,
                    isFreeHitActive = nextFreeHitActive,
                    showWicketWizard = false, // Ensure modal is closed
                    showNextBowlerSearch = state.showNextBowlerSearch || (!inningsCompleted && !triggerOverCheckpoint && isWicket && newBatterId == state.currentBowlerId),
                    isCommonPlayerBattingNext = (isWicket && newBatterId == state.currentBowlerId)
                )
            }

            viewModelScope.launch {
                val match = _uiState.value.match
                if (match != null) {
                    val allPlayers = repository.getAllPlayersList()
                    updateTeams(match, allPlayers)
                }
            }
        }
    }

    fun proceedInningsTransition(onCompleteInnings2: () -> Unit) {
        val currentState = uiState.value
        showInningsSummaryDialog.value = false
        if (currentState.inningsNumber == 1) {
            _uiState.update { 
                it.copy(
                    showInnings2WalkOut = true
                ) 
            }
        } else {
            viewModelScope.launch {
                repository.endMatch(currentState.matchId)
                onCompleteInnings2()
            }
        }
    }

    fun completeInnings2WalkOut(strikerId: Long, nonStrikerId: Long, bowlerId: Long) {
        viewModelScope.launch {
            val currentState = _uiState.value
            val match = repository.getMatchById(currentState.matchId)
            if (match != null) {
                repository.insertMatch(match.copy(currentInnings = 2))
                
                val openingDelivery = com.example.data.entities.BallDeliveryEntity(
                    matchId = currentState.matchId,
                    inningsNumber = 2,
                    overNumber = 0,
                    ballNumber = 0,
                    strikerId = strikerId,
                    nonStrikerId = nonStrikerId,
                    bowlerId = bowlerId,
                    runsScored = 0,
                    isWide = false,
                    isNoBall = false,
                    isWicket = false,
                    isOneDeclare = false,
                    isFreeHit = false
                )
                repository.insertDelivery(openingDelivery)
                
                val striker = repository.getPlayerById(strikerId)
                val nonStriker = repository.getPlayerById(nonStrikerId)
                val bowler = repository.getPlayerById(bowlerId)
                
                val strikerName = striker?.let { formatPlayerName("${it.firstName} ${it.lastName ?: ""}") } ?: "Striker"
                val nonStrikerName = nonStriker?.let { formatPlayerName("${it.firstName} ${it.lastName ?: ""}") } ?: "Non-Striker"
                val bowlerName = bowler?.let { formatPlayerName("${it.firstName} ${it.lastName ?: ""}") } ?: "Bowler"
                
                _uiState.update { 
                    it.copy(
                        inningsNumber = 2, 
                        totalRuns = 0, 
                        wickets = 0, 
                        oversCompleted = 0, 
                        ballsInCurrentOver = 0,
                        currentOverDeliveries = emptyList(),
                        showInnings2WalkOut = false,
                        currentStrikerId = strikerId,
                        currentNonStrikerId = nonStrikerId,
                        currentBowlerId = bowlerId,
                        strikerName = strikerName,
                        nonStrikerName = nonStrikerName,
                        bowlerName = bowlerName,
                        strikerRuns = 0,
                        strikerBalls = 0,
                        nonStrikerRuns = 0,
                        nonStrikerBalls = 0,
                        bowlerRuns = 0,
                        bowlerWickets = 0,
                        bowlerBalls = 0,
                        dismissedPlayerIds = emptySet()
                    ) 
                }
            }
        }
    }

    fun cancelInnings2WalkOut() {
        _uiState.update { it.copy(showInnings2WalkOut = false) }
        showInningsSummaryDialog.value = true
    }

    fun openInnings2WalkOut() {
        _uiState.update { it.copy(showInnings2WalkOut = true) }
    }

    fun swapStrike() {
        _uiState.update { state ->
            val tempId = state.currentStrikerId
            val tempName = state.strikerName
            val tempRuns = state.strikerRuns
            val tempBalls = state.strikerBalls
            
            val nextStrikerId = state.currentNonStrikerId ?: state.currentStrikerId
            val nextStrikerName = state.nonStrikerName
            val nextStrikerRuns = state.nonStrikerRuns
            val nextStrikerBalls = state.nonStrikerBalls
            
            state.copy(
                currentStrikerId = nextStrikerId,
                strikerName = nextStrikerName,
                strikerRuns = nextStrikerRuns,
                strikerBalls = nextStrikerBalls,
                
                currentNonStrikerId = tempId,
                nonStrikerName = tempName,
                nonStrikerRuns = tempRuns,
                nonStrikerBalls = tempBalls
            )
        }
    }

    fun declareInnings() {
        viewModelScope.launch {
            val currentState = _uiState.value
            val match = repository.getMatchById(currentState.matchId)
            if (match != null) {
                if (match.currentInnings == 1) {
                    repository.insertMatch(match.copy(currentInnings = 2))
                    _uiState.update { it.copy(inningsNumber = 2, currentOverDeliveries = emptyList(), oversCompleted = 0, ballsInCurrentOver = 0) }
                } else {
                    repository.endMatch(currentState.matchId)
                }
            }
        }
    }

    fun abandonMatch() {
        viewModelScope.launch {
            val currentState = _uiState.value
            repository.abandonMatch(currentState.matchId)
        }
    }

    fun setEditingCompletedOver(value: Boolean) {
        _uiState.update { state ->
            val deliveries = state.currentOverDeliveries
            state.copy(
                isEditingCompletedOver = value,
                ghostEditModeActive = value,
                ghostEditTargetIndex = if (value && deliveries.isNotEmpty()) 0 else null,
                ghostEditOriginalDeliveries = if (value) deliveries.toList() else emptyList()
            )
        }
    }

    fun proceedNextOver() {
        val currentState = _uiState.value
        val deliveries = currentState.currentOverDeliveries
        val overNum = currentState.oversCompleted - 1
        val matchId = currentState.matchId
        val inningsNum = currentState.inningsNumber

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            isRecalculating.value = true
            if (currentState.ghostEditModeActive || currentState.isEditingCompletedOver) {
                repository.deleteDeliveriesForOver(matchId, inningsNum, overNum)
            }
            deliveries.forEachIndexed { i, delivery ->
                val sequentialDelivery = delivery.copy(
                    ballNumber = i + 1,
                    overNumber = overNum
                )
                repository.insertDelivery(sequentialDelivery)
            }
            isRecalculating.value = false
        }

        _uiState.update {
            it.copy(
                isEditingCompletedOver = false,
                ghostEditModeActive = false,
                ghostEditTargetIndex = null,
                ghostEditOriginalDeliveries = emptyList()
            )
        }
        openNextBowlerSearch()
    }

    fun openNextBowlerSearch() {
        _uiState.update { it.copy(showNextBowlerSearch = true, showOverSummaryDialog = false) }
    }

    fun dismissNextBowlerSearch() {
        _uiState.update { it.copy(showNextBowlerSearch = false) }
    }

    fun selectNextBowler(bowlerId: Long, bowlerName: String): String? {
        val state = _uiState.value
        val isMidOverSwap = state.ballsInCurrentOver > 0
        
        if (!isMidOverSwap && bowlerId == state.currentBowlerId) {
            return "A bowler cannot bowl consecutive overs."
        }
        
        // Find if this bowler bowled the previous completed over using inningsDeliveries
        val prevOverNo = state.oversCompleted - 1
        if (prevOverNo >= 0) {
            val prevOverBowlerId = state.inningsDeliveries.find { 
                it.overNumber == prevOverNo && 
                !(it.overNumber == 0 && it.ballNumber == 0)
            }?.bowlerId
            if (prevOverBowlerId == bowlerId) {
                return "A bowler cannot bowl consecutive overs."
            }
        }

        // Accrue bowler's existing historical stats in this innings
        val actualDeliveries = state.inningsDeliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
        var prevBowlerRuns = 0
        var prevBowlerWickets = 0
        var prevBowlerBalls = 0
        
        for (d in actualDeliveries) {
            if (d.bowlerId == bowlerId) {
                val validRunMultiplier = if (d.isWide || d.isNoBall) 1 else 0
                prevBowlerRuns += d.runsScored + validRunMultiplier
                if (d.isWicket) {
                    prevBowlerWickets++
                }
                if (!d.isWide && !d.isNoBall) {
                    prevBowlerBalls++
                }
            }
        }

        val formatted = formatPlayerName(bowlerName)
        _uiState.update { s ->
            s.copy(
                currentBowlerId = bowlerId,
                bowlerName = formatted,
                bowlerBalls = prevBowlerBalls,
                bowlerRuns = prevBowlerRuns,
                bowlerWickets = prevBowlerWickets,
                showNextBowlerSearch = false,
                currentOverDeliveries = if (isMidOverSwap) s.currentOverDeliveries else emptyList()
            )
        }
        return null
    }

    // Phase 10: Admin Expansion
    fun toggleAdminTools() {
        _uiState.update { it.copy(showAdminTools = !it.showAdminTools) }
    }
    
    fun updateTotalOvers(increment: Int) {
        val currentMatch = _uiState.value.match ?: return
        val newOvers = currentMatch.totalOvers + increment
        if (newOvers >= _uiState.value.oversCompleted) {
            viewModelScope.launch {
                val updated = currentMatch.copy(totalOvers = newOvers)
                repository.matchDao.insertMatch(updated)
            }
        }
    }
    
    private fun formatPlayerName(fullName: String): String {
        val trimmed = fullName.trim()
        if (trimmed.contains(".") || trimmed.isEmpty()) {
            return trimmed
        }
        val parts = trimmed.split("\\s+".toRegex())
        return if (parts.size == 1) {
            parts[0].lowercase().replaceFirstChar { it.uppercase() }
        } else {
            val first = parts.first().lowercase().replaceFirstChar { it.uppercase() }
            val last = parts.last().lowercase().replaceFirstChar { it.uppercase() }
            val lastInitial = last.firstOrNull()?.uppercase() ?: ""
            "$lastInitial. $first"
        }
    }
    
    fun midMatchAddPlayer(name: String, teamId: String, onComplete: (com.example.data.entities.PlayerEntity) -> Unit = {}) {
        viewModelScope.launch {
            val formatted = formatPlayerName(name)
            val newPlayer = com.example.data.entities.PlayerEntity(firstName = formatted, lastName = null)
            val id = repository.insertPlayer(newPlayer)
            val savedPlayer = newPlayer.copy(id = id)
            
            val match = _uiState.value.match ?: return@launch
            var aIds = match.teamAPlayerIds.split(",").filter { it.isNotEmpty() }
            var bIds = match.teamBPlayerIds.split(",").filter { it.isNotEmpty() }
            
            if (teamId == "A") aIds = aIds + id.toString() else bIds = bIds + id.toString()
            
            val updated = match.copy(
                teamAPlayerIds = aIds.joinToString(","),
                teamBPlayerIds = bIds.joinToString(","),
                commonPlayerId = match.commonPlayerId
            )
            repository.matchDao.insertMatch(updated)
            
            onComplete(savedPlayer)
        }
    }
    
    fun openWithdrawPlayer() {
        _uiState.update { it.copy(showWithdrawPlayerSearch = true, showAdminTools = false) }
    }

    fun substituteActivePlayer(role: String, newPlayerId: Long, newPlayerName: String) {
        _uiState.update { state ->
            val formatted = formatPlayerName(newPlayerName)
            when (role) {
                "striker" -> {
                    state.copy(
                        currentStrikerId = newPlayerId,
                        strikerName = formatted,
                        substitutionRole = null
                    )
                }
                "non_striker" -> {
                    state.copy(
                        currentNonStrikerId = newPlayerId,
                        nonStrikerName = formatted,
                        substitutionRole = null
                    )
                }
                "bowler" -> {
                    state.copy(
                        currentBowlerId = newPlayerId,
                        bowlerName = formatted,
                        substitutionRole = null
                    )
                }
                else -> state
            }
        }
    }
    
    fun confirmWithdrawPlayer(newBatterId: Long, newBatterName: String) {
        _uiState.update { state -> 
            state.copy(
                showWithdrawPlayerSearch = false,
                currentStrikerId = newBatterId,
                strikerName = newBatterName,
                strikerRuns = 0,
                strikerBalls = 0
            ) 
        }
    }
    
    fun dismissWithdrawPlayer() {
        _uiState.update { it.copy(showWithdrawPlayerSearch = false) }
    }

    private fun updateTeams(match: com.example.data.entities.MatchEntity?, allPlayers: List<PlayerEntity>) {
        if (match == null) return
        
        // Find if Team A is batting first
        val currentStrikerId = _uiState.value.currentStrikerId
        val teamAIds = match.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
        val teamBIds = match.teamBPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
        val commonId = match.commonPlayerId
        val inningsNumber = _uiState.value.inningsNumber
        
        val teamABattedFirst = if (!match.tossWinner.isNullOrBlank() && !match.tossDecision.isNullOrBlank()) {
            if (match.tossWinner == match.teamAName) {
                match.tossDecision.equals("Bat", ignoreCase = true)
            } else {
                match.tossDecision.equals("Bowl", ignoreCase = true)
            }
        } else {
            val deliveries = _uiState.value.inningsDeliveries
            val firstBall = deliveries.find { it.inningsNumber == 1 && it.overNumber == 0 && it.ballNumber == 0 }
                ?: deliveries.find { it.inningsNumber == 1 }
            val firstId = firstBall?.strikerId ?: currentStrikerId
            teamAIds.contains(firstId) || !teamBIds.contains(firstId)
        }
        
        val isTeamABattingNow = if (inningsNumber == 1) {
            teamABattedFirst
        } else {
            !teamABattedFirst
        }
        
        val battingIds = if (isTeamABattingNow) teamAIds else teamBIds
        val bowlingIds = if (isTeamABattingNow) teamBIds else teamAIds
        
        val battingPlayers = allPlayers.filter { battingIds.contains(it.id) }.toMutableList()
        val bowlingPlayers = allPlayers.filter { bowlingIds.contains(it.id) }.toMutableList()
        
        // COMMON PLAYER RULE:
        // "when generating the list of eligible Bowlers for the 1-letter search, the Common Player must ALWAYS be included in the fielding team's roster, regardless of which team is currently bowling."
        if (commonId != null) {
            val commonPlayer = allPlayers.find { it.id == commonId }
            if (commonPlayer != null) {
                if (!bowlingPlayers.any { it.id == commonId }) bowlingPlayers.add(commonPlayer)
                if (!battingPlayers.any { it.id == commonId }) battingPlayers.add(commonPlayer)
            }
        }
        
        _uiState.update { state ->
            state.copy(
                battingTeamPlayers = battingPlayers,
                bowlingTeamPlayers = bowlingPlayers,
                allPlayers = allPlayers
            )
        }
    }

    companion object {
        fun provideFactory(repository: KrikSkorRepository, matchId: String, isViewer: Boolean = false): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(LiveScoreViewModel::class.java)) {
                    return LiveScoreViewModel(repository, matchId, isViewer) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class")
            }
        }
    }
}
