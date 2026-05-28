package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.entities.PlayerEntity
import com.example.data.repository.KrikSkorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MatchSetupUiState(
    val teamAName: String = "Team A",
    val teamAPlayers: List<PlayerEntity> = emptyList(),
    val teamBName: String = "Team B",
    val teamBPlayers: List<PlayerEntity> = emptyList(),
    val availablePlayers: List<PlayerEntity> = emptyList(),
    
    val selectedOvers: String = "5",
    val customOvers: String = "",
    val showCustomOvers: Boolean = false,
    
    val showWalkOutSequence: Boolean = false,
    val teamBattingFirst: String? = null,
    val tossWinner: String? = null,
    val tossDecision: String? = null,
    
    val isLastManStanding: Boolean = false,
    
    val striker: PlayerEntity? = null,
    val nonStriker: PlayerEntity? = null,
    val bowler: PlayerEntity? = null
)

class MatchSetupViewModel(private val repository: KrikSkorRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(MatchSetupUiState())
    val uiState: StateFlow<MatchSetupUiState> = _uiState.asStateFlow()

    val commonPlayerId = MutableStateFlow<Long?>(null)

    fun setCommonPlayer(playerId: Long) {
        if (commonPlayerId.value == playerId) {
            commonPlayerId.value = null
        } else {
            commonPlayerId.value = playerId
        }
    }

    init {
        checkAndPopulateDefaultPlayers()
        viewModelScope.launch {
            repository.playerDao.getAllPlayers().collect { players ->
                // Make players available for quick search
                _uiState.value = _uiState.value.copy(availablePlayers = players)
            }
        }
    }

    fun checkAndPopulateDefaultPlayers() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val count = repository.playerDao.getPlayerCount()
            if (count == 0) {
                val defaultPlayers = listOf(
                    "Shivam Chandra",
                    "Rudra Khambe",
                    "Pranav Sanas",
                    "Karan RAJPUT",
                    "Adarsh Jhon",
                    "Siddhanta",
                    "ARJUN Rajput"
                )
                for (name in defaultPlayers) {
                    val formatted = formatPlayerName(name)
                    repository.playerDao.insertPlayer(PlayerEntity(firstName = formatted, lastName = null))
                }
            }
        }
    }
    
    fun updateTeamAName(name: String) { _uiState.value = _uiState.value.copy(teamAName = name) }
    fun updateTeamBName(name: String) { _uiState.value = _uiState.value.copy(teamBName = name) }
    
    fun configureLastMatchTeams(onNoMatchFound: () -> Unit = {}) {
        viewModelScope.launch {
            val lastMatch = repository.matchDao.getLastMatch()
            if (lastMatch != null) {
                val teamAIds = lastMatch.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }
                val teamBIds = lastMatch.teamBPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }

                val playersA = teamAIds.mapNotNull { id -> repository.getPlayerById(id) }
                val playersB = teamBIds.mapNotNull { id -> repository.getPlayerById(id) }

                _uiState.value = _uiState.value.copy(
                    teamAName = lastMatch.teamAName,
                    teamBName = lastMatch.teamBName,
                    teamAPlayers = playersA,
                    teamBPlayers = playersB
                )
            } else {
                onNoMatchFound()
            }
        }
    }
    
    fun addPlayerToTeamA(player: PlayerEntity) {
        val current = _uiState.value.teamAPlayers.toMutableList()
        if (!current.contains(player)) { current.add(player); _uiState.value = _uiState.value.copy(teamAPlayers = current) }
    }
    fun addPlayerToTeamB(player: PlayerEntity) {
        val current = _uiState.value.teamBPlayers.toMutableList()
        if (!current.contains(player)) { current.add(player); _uiState.value = _uiState.value.copy(teamBPlayers = current) }
    }
    fun removePlayerFromTeamA(player: PlayerEntity) {
        val current = _uiState.value.teamAPlayers.toMutableList()
        current.remove(player); _uiState.value = _uiState.value.copy(teamAPlayers = current)
    }
    fun removePlayerFromTeamB(player: PlayerEntity) {
        val current = _uiState.value.teamBPlayers.toMutableList()
        current.remove(player); _uiState.value = _uiState.value.copy(teamBPlayers = current)
    }
    
    fun movePlayerUpA(index: Int) {
        val list = _uiState.value.teamAPlayers.toMutableList()
        if (index > 0) {
            val temp = list[index]; list[index] = list[index - 1]; list[index - 1] = temp
            _uiState.value = _uiState.value.copy(teamAPlayers = list)
        }
    }
    fun movePlayerDownA(index: Int) {
        val list = _uiState.value.teamAPlayers.toMutableList()
        if (index < list.size - 1) {
            val temp = list[index]; list[index] = list[index + 1]; list[index + 1] = temp
            _uiState.value = _uiState.value.copy(teamAPlayers = list)
        }
    }
    fun swapToTeamBA(player: PlayerEntity) {
        removePlayerFromTeamA(player)
        addPlayerToTeamB(player)
    }
    
    fun movePlayerUpB(index: Int) {
        val list = _uiState.value.teamBPlayers.toMutableList()
        if (index > 0) {
            val temp = list[index]; list[index] = list[index - 1]; list[index - 1] = temp
            _uiState.value = _uiState.value.copy(teamBPlayers = list)
        }
    }
    fun movePlayerDownB(index: Int) {
        val list = _uiState.value.teamBPlayers.toMutableList()
        if (index < list.size - 1) {
            val temp = list[index]; list[index] = list[index + 1]; list[index + 1] = temp
            _uiState.value = _uiState.value.copy(teamBPlayers = list)
        }
    }
    fun swapToTeamAB(player: PlayerEntity) {
        removePlayerFromTeamB(player)
        addPlayerToTeamA(player)
    }

    fun setOvers(overs: String, isCustom: Boolean) {
        if (isCustom) {
            _uiState.value = _uiState.value.copy(showCustomOvers = true, customOvers = overs, selectedOvers = "Custom")
        } else {
            _uiState.value = _uiState.value.copy(showCustomOvers = false, selectedOvers = overs, customOvers = "")
        }
    }
    
    fun setTossResult(battingTeamName: String) {
        _uiState.value = _uiState.value.copy(teamBattingFirst = battingTeamName, showWalkOutSequence = true)
    }

    fun setTossDetails(tossWinner: String, tossDecision: String, battingTeamName: String) {
        _uiState.value = _uiState.value.copy(
            tossWinner = tossWinner,
            tossDecision = tossDecision,
            teamBattingFirst = battingTeamName,
            showWalkOutSequence = true
        )
    }
    
    fun toggleLastManStanding(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(isLastManStanding = enabled)
    }
    
    fun cancelWalkOut() {
        _uiState.value = _uiState.value.copy(showWalkOutSequence = false, striker = null, nonStriker = null, bowler = null)
    }
    
    fun createMatch(striker: PlayerEntity, nonStriker: PlayerEntity, bowler: PlayerEntity, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val matchId = "match_${System.currentTimeMillis()}"
            val totalOvers = if (_uiState.value.selectedOvers == "Custom") _uiState.value.customOvers.toIntOrNull() ?: 5 else _uiState.value.selectedOvers.toIntOrNull() ?: 5
            
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
            val timeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
            
            val teamAIds = _uiState.value.teamAPlayers.map { it.id }
            val teamBIds = _uiState.value.teamBPlayers.map { it.id }
            
            val commonId = commonPlayerId.value

            val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
            val matchCode = (1..3).map { chars.random() }.joinToString("")
                
            // Update players' isCommon field in Room DB
            val allIds = teamAIds + teamBIds
            for (pId in allIds) {
                val p = repository.getPlayerById(pId)
                if (p != null) {
                    val deservesCommon = (commonId != null && pId == commonId)
                    if (p.isCommon != deservesCommon) {
                        repository.insertPlayer(p.copy(isCommon = deservesCommon))
                    }
                }
            }
                
            val match = com.example.data.entities.MatchEntity(
                matchId = matchId,
                teamAName = _uiState.value.teamAName,
                teamBName = _uiState.value.teamBName,
                teamAPlayerIds = teamAIds.joinToString(","),
                teamBPlayerIds = teamBIds.joinToString(","),
                totalOvers = totalOvers,
                commonPlayerId = commonId,
                dateString = todayStr,
                timeString = timeStr,
                isCompleted = false,
                lastManStanding = _uiState.value.isLastManStanding,
                hostDeviceToken = "dummy_token", // Hardcoded for single device mode right now
                matchCode = matchCode,
                tossWinner = _uiState.value.tossWinner,
                tossDecision = _uiState.value.tossDecision
            )
            repository.insertMatch(match)
            
            // Insert a dummy 0th ball to set the opening players for LiveScoreViewModel to pick up
            val openingDelivery = com.example.data.entities.BallDeliveryEntity(
                matchId = matchId,
                inningsNumber = 1,
                overNumber = 0,
                ballNumber = 0, // Placeholder
                strikerId = striker.id,
                nonStrikerId = nonStriker.id,
                bowlerId = bowler.id,
                runsScored = 0,
                isWide = false,
                isNoBall = false,
                isWicket = false,
                isOneDeclare = false,
                isFreeHit = false
            )
            repository.ballDeliveryDao.insertDelivery(openingDelivery)
            
            onComplete(matchId)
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

    fun quickAddPlayer(name: String, team: String) {
        viewModelScope.launch {
            val formatted = formatPlayerName(name)
            val newPlayer = PlayerEntity(firstName = formatted, lastName = null)
            val id = repository.insertPlayer(newPlayer)
            val p = newPlayer.copy(id = id)
            if (team == "A") addPlayerToTeamA(p) else addPlayerToTeamB(p)
        }
    }
    
    fun quickAddPlayerAndReturn(name: String, onAdded: (PlayerEntity) -> Unit) {
        viewModelScope.launch {
            val formatted = formatPlayerName(name)
            val newPlayer = PlayerEntity(firstName = formatted, lastName = null)
            val id = repository.insertPlayer(newPlayer)
            val p = newPlayer.copy(id = id)
            onAdded(p)
        }
    }

    companion object {
        fun provideFactory(repository: KrikSkorRepository): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(MatchSetupViewModel::class.java)) {
                    return MatchSetupViewModel(repository) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class")
            }
        }
    }
}
