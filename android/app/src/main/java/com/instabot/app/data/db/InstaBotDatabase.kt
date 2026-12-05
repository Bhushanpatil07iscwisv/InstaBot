package com.instabot.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.instabot.app.data.model.DailyGoal
import com.instabot.app.data.model.DiagnosticLog
import com.instabot.app.data.model.LedgerEntry
import com.instabot.app.data.model.ReelViewEvent

@Database(
    entities = [
        DailyGoal::class,
        ReelViewEvent::class,
        LedgerEntry::class,
        DiagnosticLog::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class InstaBotDatabase : RoomDatabase() {
    abstract fun dailyGoalDao(): DailyGoalDao
    abstract fun reelEventDao(): ReelEventDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun diagnosticDao(): DiagnosticDao

    companion object {
        @Volatile
        private var INSTANCE: InstaBotDatabase? = null

        fun getInstance(context: Context): InstaBotDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    InstaBotDatabase::class.java,
                    "instabot_db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
