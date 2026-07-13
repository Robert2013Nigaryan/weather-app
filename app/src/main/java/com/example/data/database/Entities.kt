package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_locations")
data class SavedLocation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isFavorite: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "weather_cache")
data class WeatherCache(
    @PrimaryKey val locationKey: String, // "lat_lon" format
    val temp: Double,
    val weatherCode: Int,
    val jsonPayload: String, // Stringified OpenMeteoResponse
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_alerts")
data class AiAlert(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val message: String,
    val level: String, // "INFO", "WARNING", "ALERT"
    val timestamp: Long = System.currentTimeMillis()
)
