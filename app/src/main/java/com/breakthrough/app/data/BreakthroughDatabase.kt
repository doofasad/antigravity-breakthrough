package com.breakthrough.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        VipContactEntity::class,
        UrgentKeywordEntity::class,
        FocusScheduleEntity::class,
        BreakthroughLogEntity::class,
        DigestItemEntity::class,
        RecentCallAttemptEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BreakthroughDatabase : RoomDatabase() {
    abstract fun dao(): BreakthroughDao

    companion object {
        @Volatile
        private var INSTANCE: BreakthroughDatabase? = null

        fun getInstance(context: Context): BreakthroughDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): BreakthroughDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                BreakthroughDatabase::class.java,
                "breakthrough.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val dao = getInstance(context).dao()
                            listOf("OTP", "emergency", "urgent", "verification").forEach { kw ->
                                dao.insertKeyword(UrgentKeywordEntity(keyword = kw, enabled = true))
                            }
                        }
                    }
                })
                .build()
        }
    }
}
