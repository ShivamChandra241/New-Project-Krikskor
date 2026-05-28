package com.example.data.sync

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class MatchSnapshot(
    val totalRuns: Int = 0,
    val wickets: Int = 0,
    val oversCompleted: Int = 0,
    val ballsInCurrentOver: Int = 0,
    val strikerName: String = "",
    val strikerRuns: Int = 0,
    val strikerBalls: Int = 0,
    val nonStrikerName: String = "",
    val nonStrikerRuns: Int = 0,
    val nonStrikerBalls: Int = 0,
    val bowlerName: String = "",
    val bowlerOvers: Int = 0,
    val bowlerRuns: Int = 0,
    val bowlerWickets: Int = 0
)

class FirebaseSyncManager {
    // try to get instance, avoid crash if not initialized
    private val database: FirebaseDatabase? by lazy {
        try {
            FirebaseDatabase.getInstance()
        } catch (e: Throwable) {
            e.printStackTrace()
            null
        }
    }

    fun broadcastMatchState(matchCode: String, snapshot: MatchSnapshot) {
        database?.let { db ->
            val matchRef = db.getReference("matches").child(matchCode)
            matchRef.setValue(snapshot)
        }
    }

    fun observeMatchState(matchCode: String): Flow<MatchSnapshot?> = callbackFlow {
        val db = database
        if (db == null) {
            close()
            return@callbackFlow
        }
        
        val matchRef = db.getReference("matches").child(matchCode)
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val matchData = snapshot.getValue(MatchSnapshot::class.java)
                trySend(matchData)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        
        matchRef.addValueEventListener(listener)
        
        awaitClose {
            matchRef.removeEventListener(listener)
        }
    }
}
