package com.example.data.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ball_deliveries",
    indices = [
        Index(value = ["matchId", "inningsNumber"])
    ]
)
data class BallDeliveryEntity(
    @PrimaryKey(autoGenerate = true)
    val deliveryId: Long = 0,
    val matchId: String,
    val inningsNumber: Int,
    val overNumber: Int,
    val ballNumber: Int,
    val bowlerId: Long,
    val strikerId: Long,
    val nonStrikerId: Long?,
    val runsScored: Int,
    val isOneDeclare: Boolean,
    val isNoBall: Boolean,
    val isWide: Boolean,
    val isWicket: Boolean,
    val wicketType: String? = null,
    val runOutDismissedPlayerId: Long? = null,
    val runOutScoredRuns: Int = 0,
    val isFreeHit: Boolean,
    val isSubstituteSwap: Boolean = false,
    val newBatterId: Long? = null,
    val whoFacesNextId: Long? = null,
    val wicketFielderName: String? = null
)
