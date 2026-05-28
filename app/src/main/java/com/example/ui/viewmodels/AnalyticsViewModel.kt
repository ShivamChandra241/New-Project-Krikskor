package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.dao.PlayerScore
import com.example.data.repository.KrikSkorRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AnalyticsUiState(
    val playerStats: List<PlayerScore> = emptyList(),
    val matches: List<com.example.data.entities.MatchEntity> = emptyList(),
    val isOverallFilter: Boolean = true, // false for "Today"
    val dateFilterStr: String = "",
    val isAdminMode: Boolean = false,
    val selectedCategoryTab: Int = 0,
    val sortColumn: String = "Runs", // Default sort column
    val sortDescending: Boolean = true,
    val isEditPlayersActive: Boolean = false
)

class AnalyticsViewModel(
    private val repository: KrikSkorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        _uiState.value = _uiState.value.copy(dateFilterStr = todayStr)

        fetchStats()
        fetchMatches()
    }

    private fun fetchMatches() {
        viewModelScope.launch {
            repository.matchDao.getAllMatches().collect { matches ->
                _uiState.value = _uiState.value.copy(matches = matches)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun fetchStats() {
        viewModelScope.launch {
            _uiState
                .map { Pair(it.isOverallFilter, it.dateFilterStr) }
                .distinctUntilChanged()
                .flatMapLatest { (isOverall, dateStr) ->
                    repository.analyticsDao.getPlayerStats(isOverall, dateStr)
                }
                .collect { stats ->
                    _uiState.value = _uiState.value.copy(playerStats = stats)
                }
        }
    }

    fun setFilterOverall(isOverall: Boolean) {
        _uiState.value = _uiState.value.copy(isOverallFilter = isOverall)
    }

    fun setCategoryTab(tabIndex: Int) {
        _uiState.value = _uiState.value.copy(selectedCategoryTab = tabIndex)
    }

    fun setSortColumn(column: String) {
        val currentDesc = _uiState.value.sortDescending
        if (_uiState.value.sortColumn == column) {
            _uiState.value = _uiState.value.copy(sortDescending = !currentDesc)
        } else {
            _uiState.value = _uiState.value.copy(sortColumn = column, sortDescending = true)
        }
    }

    fun toggleAdminMode() {
        _uiState.value = _uiState.value.copy(isAdminMode = !_uiState.value.isAdminMode)
    }

    fun toggleEditPlayers() {
        _uiState.value = _uiState.value.copy(isEditPlayersActive = !_uiState.value.isEditPlayersActive)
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

    fun updatePlayerName(playerId: Long, newName: String) {
        viewModelScope.launch {
            val formatted = formatPlayerName(newName)
            repository.playerDao.updatePlayerName(playerId, formatted)
        }
    }

    fun updatePlayerNameOverride(playerId: Long, newName: String) {
        viewModelScope.launch {
            repository.playerDao.updatePlayerNameOverride(playerId, newName)
        }
    }

    fun deleteMatch(matchId: String) {
        viewModelScope.launch {
            repository.ballDeliveryDao.deleteDeliveriesForMatch(matchId)
            repository.matchDao.deleteMatch(matchId)
        }
    }

    companion object {
        fun provideFactory(repository: KrikSkorRepository): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(AnalyticsViewModel::class.java)) {
                    return AnalyticsViewModel(repository) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class")
            }
        }
    }
}
