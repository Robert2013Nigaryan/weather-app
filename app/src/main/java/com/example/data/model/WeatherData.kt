package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val current: CurrentWeather?,
    val hourly: HourlyWeather?,
    val daily: DailyWeather?
)

@JsonClass(generateAdapter = true)
data class CurrentWeather(
    val time: String,
    @field:Json(name = "temperature_2m") val temperature: Double,
    @field:Json(name = "apparent_temperature") val apparentTemperature: Double,
    @field:Json(name = "relative_humidity_2m") val relativeHumidity: Double,
    val precipitation: Double,
    val rain: Double,
    val showers: Double,
    val snowfall: Double,
    @field:Json(name = "weather_code") val weatherCode: Int,
    @field:Json(name = "wind_speed_10m") val windSpeed: Double,
    @field:Json(name = "wind_direction_10m") val windDirection: Double,
    @field:Json(name = "pressure_msl") val pressure: Double,
    @field:Json(name = "cloud_cover") val cloudCover: Int
)

@JsonClass(generateAdapter = true)
data class HourlyWeather(
    val time: List<String>,
    @field:Json(name = "temperature_2m") val temperatures: List<Double>,
    @field:Json(name = "precipitation_probability") val precipitationProbabilities: List<Int>?,
    @field:Json(name = "weather_code") val weatherCodes: List<Int>?,
    @field:Json(name = "wind_speed_10m") val windSpeeds: List<Double>?,
    @field:Json(name = "relative_humidity_2m") val relativeHumidities: List<Int>?,
    @field:Json(name = "pressure_msl") val pressures: List<Double>?
)

@JsonClass(generateAdapter = true)
data class DailyWeather(
    val time: List<String>,
    @field:Json(name = "weather_code") val weatherCodes: List<Int>,
    @field:Json(name = "temperature_2m_max") val temperaturesMax: List<Double>,
    @field:Json(name = "temperature_2m_min") val temperaturesMin: List<Double>,
    @field:Json(name = "precipitation_probability_max") val precipitationProbabilitiesMax: List<Int>?,
    @field:Json(name = "uv_index_max") val uvIndicesMax: List<Double>?
)
