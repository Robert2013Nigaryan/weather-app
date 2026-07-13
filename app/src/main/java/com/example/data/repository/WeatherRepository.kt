package com.example.data.repository

import android.util.Log
import com.example.BuildConfig
import com.example.data.api.GeminiRequest
import com.example.data.api.GeminiContent
import com.example.data.api.GeminiPart
import com.example.data.api.NetworkClient
import com.example.data.database.AiAlert
import com.example.data.database.AiAlertDao
import com.example.data.database.LocationDao
import com.example.data.database.SavedLocation
import com.example.data.database.WeatherCache
import com.example.data.database.WeatherCacheDao
import com.example.data.model.OpenMeteoResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class WeatherRepository(
    private val locationDao: LocationDao,
    private val weatherCacheDao: WeatherCacheDao,
    private val aiAlertDao: AiAlertDao
) {
    val savedLocations: Flow<List<SavedLocation>> = locationDao.getAllLocations()
    val aiAlerts: Flow<List<AiAlert>> = aiAlertDao.getAllAlerts()

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val responseAdapter = moshi.adapter(OpenMeteoResponse::class.java)

    suspend fun getForecast(
        latitude: Double,
        longitude: Double,
        forceRefresh: Boolean = false
    ): Result<OpenMeteoResponse> = withContext(Dispatchers.IO) {
        val cacheKey = "${latitude}_${longitude}"
        if (!forceRefresh) {
            val cached = weatherCacheDao.getCache(cacheKey)
            if (cached != null && (System.currentTimeMillis() - cached.timestamp < 15 * 60 * 1000)) {
                try {
                    val parsed = responseAdapter.fromJson(cached.jsonPayload)
                    if (parsed != null) {
                        return@withContext Result.success(parsed)
                    }
                } catch (e: Exception) {
                    Log.e("WeatherRepository", "Error parsing cache", e)
                }
            }
        }

        try {
            val response = NetworkClient.openMeteoService.getForecast(latitude, longitude)
            val jsonStr = responseAdapter.toJson(response)
            weatherCacheDao.insertCache(
                WeatherCache(
                    locationKey = cacheKey,
                    temp = response.current?.temperature ?: 0.0,
                    weatherCode = response.current?.weatherCode ?: 0,
                    jsonPayload = jsonStr
                )
            )
            Result.success(response)
        } catch (e: Exception) {
            Log.e("WeatherRepository", "Error fetching from Open-Meteo", e)
            // Fallback to cache if offline
            val cached = weatherCacheDao.getCache(cacheKey)
            if (cached != null) {
                try {
                    val parsed = responseAdapter.fromJson(cached.jsonPayload)
                    if (parsed != null) {
                        return@withContext Result.success(parsed)
                    }
                } catch (pe: Exception) {
                    Log.e("WeatherRepository", "Error parsing cache on fallback", pe)
                }
            }
            Result.failure(e)
        }
    }

    suspend fun saveLocation(location: SavedLocation) = withContext(Dispatchers.IO) {
        locationDao.insertLocation(location)
    }

    suspend fun deleteLocation(id: Int) = withContext(Dispatchers.IO) {
        locationDao.deleteLocationById(id)
    }

    suspend fun insertAiAlert(alert: AiAlert) = withContext(Dispatchers.IO) {
        aiAlertDao.insertAlert(alert)
    }

    suspend fun generateAiInsight(
        cityName: String,
        currentTemp: Double,
        weatherCode: Int,
        hourlyTemps: List<Double>,
        hourlyCodes: List<Int>
    ): Result<AiAlert> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY" || apiKey == "GEMINI_API_KEY") {
            // Local fallback insight generator
            val codeDesc = getWeatherDescription(weatherCode)
            val fallbackAlert = AiAlert(
                title = "Анализ локального прогноза для $cityName",
                message = "Текущие условия: $codeDesc, температура: ${currentTemp}°C. Ожидается стабильная погодная ситуация. Подбирайте одежду по погоде.",
                level = if (weatherCode in listOf(51, 53, 55, 61, 63, 65, 80, 81, 82)) "WARNING" else "INFO"
            )
            aiAlertDao.insertAlert(fallbackAlert)
            return@withContext Result.success(fallbackAlert)
        }

        val prompt = """
            Проанализируйте следующие метеорологические данные для $cityName:
            - Текущая температура: $currentTemp°C
            - Код погоды (WMO): $weatherCode
            - Тренд температуры на следующие 6 часов: ${hourlyTemps.take(6).joinToString(", ")}°C
            - Коды WMO на следующие 6 часов: ${hourlyCodes.take(6).joinToString(", ")}

            Предоставьте сверхлокальный прогноз погоды и предупреждения строго в следующем формате:
            Title: [Остроумный заголовок здесь]
            Summary: [1-2 предложения, тренд на сегодня]
            Outfit: [Предлагаемая одежда на сегодня]
            ActivityScore: [Оценка от 1 до 10 для активного отдыха на свежем воздухе]
            Alert: [Подробная рекомендация по безопасности или слово "нет"]

            Важное требование: вы ДОЛЖНЫ вернуть именно эти английские ключи (Title:, Summary:, Outfit:, ActivityScore:, Alert:), но все значения и текстовые описания должны быть полностью на русском языке.
        """.trimIndent()

        try {
            val response = NetworkClient.geminiApiService.generateContent(
                apiKey = apiKey,
                request = GeminiRequest(
                    contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
                    systemInstruction = GeminiContent(parts = listOf(GeminiPart(
                        text = "Вы являетесь профессиональным местным метеорологом. Будьте кратки, точны, структурированы и всегда отвечайте исключительно на русском языке."
                    )))
                )
            )

            val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (text != null) {
                // Parse lines
                var title = "Сводка метеостанции ИИ"
                var summary = ""
                var outfit = ""
                var activityScore = "8"
                var alertMsg = ""

                text.lines().forEach { line ->
                    when {
                        line.startsWith("Title:") -> title = line.removePrefix("Title:").trim()
                        line.startsWith("Summary:") -> summary = line.removePrefix("Summary:").trim()
                        line.startsWith("Outfit:") -> outfit = line.removePrefix("Outfit:").trim()
                        line.startsWith("ActivityScore:") -> activityScore = line.removePrefix("ActivityScore:").trim()
                        line.startsWith("Alert:") -> alertMsg = line.removePrefix("Alert:").trim()
                    }
                }

                val fullMessage = buildString {
                    append(summary)
                    if (outfit.isNotEmpty()) {
                        append("\n\n👗 Рекомендуемая одежда: ").append(outfit)
                    }
                    if (activityScore.isNotEmpty()) {
                        append("\n☀️ Подходит для прогулок: ").append(activityScore).append("/10")
                    }
                    if (alertMsg.isNotEmpty() && !alertMsg.equals("none", ignoreCase = true) && !alertMsg.equals("нет", ignoreCase = true)) {
                        append("\n\n⚠️ Оповещение ИИ: ").append(alertMsg)
                    }
                }

                val level = if (weatherCode in listOf(55, 63, 65, 81, 82, 95, 96, 99)) "ALERT" 
                            else if (weatherCode in listOf(51, 53, 61, 80)) "WARNING" 
                            else "INFO"

                val alert = AiAlert(
                    title = title,
                    message = fullMessage,
                    level = level
                )
                aiAlertDao.insertAlert(alert)
                Result.success(alert)
            } else {
                Result.failure(Exception("Empty AI response"))
            }
        } catch (e: Exception) {
            Log.e("WeatherRepository", "Error running Gemini AI insight", e)
            Result.failure(e)
        }
    }

    suspend fun clearAlertHistory() = withContext(Dispatchers.IO) {
        aiAlertDao.clearAllAlerts()
    }

    fun getWeatherDescription(code: Int): String {
        return when (code) {
            0 -> "Ясно"
            1, 2, 3 -> "Преимущественно ясно / Переменная облачность"
            45, 48 -> "Туман / Изморозь"
            51, 53, 55 -> "Морось (Легкая, Умеренная, Плотная)"
            56, 57 -> "Ледяная морось"
            61, 63, 65 -> "Дождь (Слабый, Умеренный, Сильный)"
            66, 67 -> "Ледяной дождь"
            71, 73, 75 -> "Снегопад"
            77 -> "Снежная крупа"
            80, 81, 82 -> "Ливневый дождь"
            85, 86 -> "Ливневый снегопад"
            95 -> "Гроза"
            96, 99 -> "Гроза с градом"
            else -> "Неизвестный метеостатус"
        }
    }
}
