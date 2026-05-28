package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.dao.BallDeliveryDao
import com.example.data.dao.MatchDao
import com.example.data.dao.PlayerDao
import com.example.data.entities.BallDeliveryEntity
import com.example.data.entities.MatchEntity
import com.example.data.entities.PlayerEntity

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        PlayerEntity::class,
        MatchEntity::class,
        BallDeliveryEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class KrikSkorDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun matchDao(): MatchDao
    abstract fun ballDeliveryDao(): BallDeliveryDao
    abstract fun analyticsDao(): com.example.data.dao.AnalyticsDao

    companion object {
        @Volatile
        private var INSTANCE: KrikSkorDatabase? = null

        fun getDatabase(context: Context): KrikSkorDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    KrikSkorDatabase::class.java,
                    "krikskor_database"
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
