package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.dao.PlayerScore
import com.example.data.entities.MatchEntity
import com.example.data.repository.KrikSkorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MatchScorecardUiState(
    val matches: List<MatchEntity> = emptyList(),
    val matchStats: Map<String, List<PlayerScore>> = emptyMap() // Map of MatchId to stats
)

class MatchListViewModel(
    private val repository: KrikSkorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MatchScorecardUiState())
    val uiState: StateFlow<MatchScorecardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.matchDao.getAllMatches().collect { matches ->
                _uiState.value = _uiState.value.copy(matches = matches)
                
                // For each match, fetch simple overall stats just for that match
                // We'd need a specific query for this if not available.
                // We will simulate stats per match by grouping if needed, since AnalyticsDao gets all.
            }
        }
    }

    companion object {
        fun provideFactory(repository: KrikSkorRepository): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(MatchListViewModel::class.java)) {
                    return MatchListViewModel(repository) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class")
            }
        }
    }
}
