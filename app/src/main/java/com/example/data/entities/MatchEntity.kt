package com.example.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey
    val matchId: String,
    val dateString: String,
    val timeString: String,
    val teamAName: String,
    val teamBName: String,
    val teamAPlayerIds: String = "",
    val teamBPlayerIds: String = "",
    val totalOvers: Int,
    val commonPlayerId: Long? = null,
    val currentInnings: Int = 1,
    val isCompleted: Boolean = false,
    val lastManStanding: Boolean = false,
    val hostDeviceToken: String,
    val matchCode: String? = null,
    val adminPenaltyRunsTeamA: Int = 0,
    val adminPenaltyRunsTeamB: Int = 0,
    val tossWinner: String? = null,
    val tossDecision: String? = null,
    val isAbandoned: Boolean = false
)
