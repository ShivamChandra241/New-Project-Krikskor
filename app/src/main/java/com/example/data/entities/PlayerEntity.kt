package com.example.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val firstName: String,
    val lastName: String? = null,
    val displayNameOverride: String? = null,
    val overrideBatterRuns: Int = 0,
    val overrideBatterBalls: Int = 0,
    val overrideBowlerRuns: Int = 0,
    val overrideBowlerBalls: Int = 0,
    val overrideBowlerWickets: Int = 0,
    val isCommon: Boolean = false
)

val PlayerEntity.formattedName: String
    get() {
        val base = "${firstName} ${lastName ?: ""}".trim()
        val parts = base.split("\\s+".toRegex())
        val formatted = if (base.contains(".") || base.isEmpty()) {
            base
        } else if (parts.size == 1) {
            parts[0].lowercase().replaceFirstChar { it.uppercase() }
        } else {
            val first = parts.first().lowercase().replaceFirstChar { it.uppercase() }
            val last = parts.last().lowercase().replaceFirstChar { it.uppercase() }
            val lastInitial = last.firstOrNull()?.uppercase() ?: ""
            "$lastInitial. $first"
        }
        return if (isCommon) "$formatted (C)" else formatted
    }

val PlayerEntity.unformattedFullName: String
    get() {
        val base = "${firstName} ${lastName ?: ""}".trim()
        return if (isCommon) "$base (C)" else base
    }
