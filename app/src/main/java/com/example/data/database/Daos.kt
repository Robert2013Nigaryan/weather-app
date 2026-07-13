package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {
    @Query("SELECT * FROM saved_locations ORDER BY timestamp DESC")
    fun getAllLocations(): Flow<List<SavedLocation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: SavedLocation)

    @Query("DELETE FROM saved_locations WHERE id = :id")
    suspend fun deleteLocationById(id: Int)

    @Query("DELETE FROM saved_locations WHERE latitude = :lat AND longitude = :lon")
    suspend fun deleteLocationByCoordinates(lat: Double, lon: Double)
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE locationKey = :key LIMIT 1")
    suspend fun getCache(key: String): WeatherCache?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCache(cache: WeatherCache)

    @Query("DELETE FROM weather_cache WHERE locationKey = :key")
    suspend fun deleteCache(key: String)
}

@Dao
interface AiAlertDao {
    @Query("SELECT * FROM ai_alerts ORDER BY timestamp DESC")
    fun getAllAlerts(): Flow<List<AiAlert>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AiAlert)

    @Query("DELETE FROM ai_alerts")
    suspend fun clearAllAlerts()
}
