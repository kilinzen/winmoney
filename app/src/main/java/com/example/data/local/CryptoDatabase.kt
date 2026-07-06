package com.example.data.local

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tracked_coins")
data class TrackedCoin(
    @PrimaryKey val symbol: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "signal_logs")
data class SignalLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    val signalType: String, // VOLUME_SURGE, RSI_OVERSOLD, RSI_OVERBOUGHT, VOLATILITY, PRICE_ALERT
    val direction: String, // LONG, SHORT, NEUTRAL, WARN
    val description: String,
    val price: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

@Entity(tableName = "custom_alerts")
data class CustomAlert(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    val alertType: String, // PRICE_ABOVE, PRICE_BELOW, CHANGE_EXCEED
    val targetValue: Double,
    val isTriggered: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface TrackedCoinDao {
    @Query("SELECT * FROM tracked_coins ORDER BY addedAt DESC")
    fun getAllTrackedCoins(): Flow<List<TrackedCoin>>

    @Query("SELECT * FROM tracked_coins ORDER BY addedAt DESC")
    suspend fun getTrackedCoinsList(): List<TrackedCoin>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracked(coin: TrackedCoin)

    @Delete
    suspend fun deleteTracked(coin: TrackedCoin)

    @Query("SELECT EXISTS(SELECT 1 FROM tracked_coins WHERE symbol = :symbol)")
    suspend fun isTracked(symbol: String): Boolean
}

@Dao
interface SignalLogDao {
    @Query("SELECT * FROM signal_logs ORDER BY timestamp DESC LIMIT 100")
    fun getAllLogs(): Flow<List<SignalLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SignalLog)

    @Query("DELETE FROM signal_logs")
    suspend fun clearAllLogs()

    @Query("UPDATE signal_logs SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: Int)
}

@Dao
interface CustomAlertDao {
    @Query("SELECT * FROM custom_alerts ORDER BY createdAt DESC")
    fun getAllAlerts(): Flow<List<CustomAlert>>

    @Query("SELECT * FROM custom_alerts WHERE isTriggered = 0")
    suspend fun getActiveAlerts(): List<CustomAlert>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: CustomAlert)

    @Delete
    suspend fun deleteAlert(alert: CustomAlert)

    @Query("UPDATE custom_alerts SET isTriggered = 1 WHERE id = :id")
    suspend fun markAsTriggered(id: Int)
}

@Database(
    entities = [TrackedCoin::class, SignalLog::class, CustomAlert::class],
    version = 1,
    exportSchema = false
)
abstract class CryptoDatabase : RoomDatabase() {
    abstract fun trackedCoinDao(): TrackedCoinDao
    abstract fun signalLogDao(): SignalLogDao
    abstract fun customAlertDao(): CustomAlertDao

    companion object {
        @Volatile
        private var INSTANCE: CryptoDatabase? = null

        fun getDatabase(context: Context): CryptoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CryptoDatabase::class.java,
                    "crypto_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
