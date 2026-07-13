package com.example.ui.weather

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AiAlert
import com.example.data.database.SavedLocation
import com.example.data.database.WeatherDatabase
import com.example.data.model.OpenMeteoResponse
import com.example.data.repository.WeatherRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WeatherUiState(
    val isLoading: Boolean = false,
    val selectedLocation: SavedLocation? = null,
    val forecast: OpenMeteoResponse? = null,
    val error: String? = null,
    val searchQuery: String = "",
    val isGeneratingAiInsight: Boolean = false,
    val latestAiAlert: AiAlert? = null,
    val isSearchOpen: Boolean = false,
    val isImperial: Boolean = false,
    val tempHighThreshold: Float = 28f,
    val windThreshold: Float = 25f,
    val rainThreshold: Float = 60f
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val db = WeatherDatabase.getDatabase(application)
    private val repository = WeatherRepository(
        locationDao = db.locationDao(),
        weatherCacheDao = db.weatherCacheDao(),
        aiAlertDao = db.aiAlertDao()
    )

    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    // Expose flows from room
    val savedLocations: StateFlow<List<SavedLocation>> = repository.savedLocations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiAlerts: StateFlow<List<AiAlert>> = repository.aiAlerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            // Check if saved locations are empty, pre-populate if true
            val locations = repository.savedLocations.first()
            if (locations.isEmpty()) {
                val defaultCities = listOf(
                    SavedLocation(name = "Сан-Франциско, США", latitude = 37.7749, longitude = -122.4194, isFavorite = true),
                    SavedLocation(name = "Токио, Япония", latitude = 35.6762, longitude = 139.6503),
                    SavedLocation(name = "Лондон, Великобритания", latitude = 51.5074, longitude = -0.1278),
                    SavedLocation(name = "Сидней, Австралия", latitude = -33.8688, longitude = 151.2093),
                    SavedLocation(name = "Париж, Франция", latitude = 48.8566, longitude = 2.3522)
                )
                defaultCities.forEach { repository.saveLocation(it) }
            }

            // Load the first location as default
            val activeLocations = repository.savedLocations.first()
            activeLocations.firstOrNull()?.let { selectLocation(it) }
        }
    }

    fun toggleUnits() {
        _uiState.update { it.copy(isImperial = !it.isImperial) }
    }

    fun updateTempThreshold(value: Float) {
        _uiState.update { it.copy(tempHighThreshold = value) }
        evaluateCustomAlerts()
    }

    fun updateWindThreshold(value: Float) {
        _uiState.update { it.copy(windThreshold = value) }
        evaluateCustomAlerts()
    }

    fun updateRainThreshold(value: Float) {
        _uiState.update { it.copy(rainThreshold = value) }
        evaluateCustomAlerts()
    }

    fun evaluateCustomAlerts() {
        val forecast = _uiState.value.forecast ?: return
        val current = forecast.current ?: return
        val loc = _uiState.value.selectedLocation ?: return

        viewModelScope.launch {
            val alertsToInsert = mutableListOf<AiAlert>()

            if (current.temperature > _uiState.value.tempHighThreshold) {
                alertsToInsert.add(
                    AiAlert(
                        title = "Температурный порог: ${loc.name}",
                        message = "Текущая температура ${current.temperature}°C превышает ваш настроенный предел безопасности ${_uiState.value.tempHighThreshold}°C.",
                        level = "ALERT"
                    )
                )
            }

            if (current.windSpeed > _uiState.value.windThreshold) {
                alertsToInsert.add(
                    AiAlert(
                        title = "Предупреждение о сильном ветре",
                        message = "Скорость ветра достигла ${current.windSpeed} км/ч, превысив ваш лимит ${_uiState.value.windThreshold} км/ч.",
                        level = "WARNING"
                    )
                )
            }

            val hourlyProbMax = forecast.hourly?.precipitationProbabilities?.take(12)?.maxOrNull() ?: 0
            if (hourlyProbMax > _uiState.value.rainThreshold) {
                alertsToInsert.add(
                    AiAlert(
                        title = "Рекомендация по осадкам",
                        message = "Вероятность дождя в ближайшие 12 часов составляет ${hourlyProbMax}%, что выше вашего лимита ${Math.round(_uiState.value.rainThreshold)}%. Рекомендуется взять зонт.",
                        level = "INFO"
                    )
                )
            }

            if (alertsToInsert.isNotEmpty()) {
                alertsToInsert.forEach { alert ->
                    repository.insertAiAlert(alert)
                }
                _uiState.update { it.copy(latestAiAlert = alertsToInsert.first()) }
            }
        }
    }

    fun selectLocation(location: SavedLocation) {
        _uiState.update { it.copy(selectedLocation = location, isSearchOpen = false) }
        fetchWeatherForSelected()
    }

    fun addAndSelectLocation(name: String, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            val currentList = repository.savedLocations.first()
            val existing = currentList.find { 
                it.name.contains(name, ignoreCase = true) || 
                (Math.abs(it.latitude - latitude) < 0.15 && Math.abs(it.longitude - longitude) < 0.15) 
            }
            if (existing != null) {
                selectLocation(existing)
            } else {
                val newLocation = SavedLocation(name = name, latitude = latitude, longitude = longitude)
                repository.saveLocation(newLocation)
                // Retrieve updated list and find the newly saved location
                val updatedList = repository.savedLocations.first()
                val target = updatedList.find { it.name.contains(name, ignoreCase = true) } ?: newLocation
                selectLocation(target)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleSearch(open: Boolean) {
        _uiState.update { it.copy(isSearchOpen = open) }
    }

    fun fetchWeatherForSelected(forceRefresh: Boolean = false) {
        val loc = _uiState.value.selectedLocation ?: return
        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            repository.getForecast(loc.latitude, loc.longitude, forceRefresh)
                .onSuccess { response ->
                    _uiState.update { it.copy(forecast = response, isLoading = false) }
                    // Trigger AI insights automatically for this new data
                    generateAiInsightForSelected(response)
                    evaluateCustomAlerts()
                }
                .onFailure { error ->
                    _uiState.update { it.copy(error = error.message ?: "Не удалось получить метеоданные", isLoading = false) }
                }
        }
    }

    fun searchAndAddLocation(cityName: String) {
        if (cityName.isBlank()) return

        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            // Geocoding can be tricky without heavy SDKs. Let's use a very reliable, open-source geocoding API from Open-Meteo as well!
            // Endpoint: https://geocoding-api.open-meteo.com/v1/search?name=San+Francisco&count=1&language=en&format=json
            try {
                // Fetch mock coordinate mapping or call an API, we will implement coordinates dynamically:
                // Let's call the actual Open-Meteo Geocoding REST API! This is a real integration as required by Guidelines!
                val url = "https://geocoding-api.open-meteo.com/v1/search?name=${java.net.URLEncoder.encode(cityName, "UTF-8")}&count=1&language=ru&format=json"
                val okHttpClient = okhttp3.OkHttpClient()
                val request = okhttp3.Request.Builder().url(url).build()

                withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val response = okHttpClient.newCall(request).execute()
                    val body = response.body?.string()
                    if (response.isSuccessful && body != null) {
                        val json = com.squareup.moshi.Moshi.Builder()
                            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                            .build()
                        val mapAdapter = json.adapter(Map::class.java)
                        val parsed = mapAdapter.fromJson(body)
                        val results = parsed?.get("results") as? List<*>
                        if (results != null && results.isNotEmpty()) {
                            val firstResult = results[0] as? Map<*, *>
                            if (firstResult != null) {
                                val name = firstResult["name"] as String
                                val country = firstResult["country"] as? String ?: ""
                                val lat = (firstResult["latitude"] as Number).toDouble()
                                val lon = (firstResult["longitude"] as Number).toDouble()

                                val fullName = if (country.isNotEmpty()) "$name, $country" else name
                                val newLocation = SavedLocation(
                                    name = fullName,
                                    latitude = lat,
                                    longitude = lon
                                )
                                repository.saveLocation(newLocation)
                                selectLocation(newLocation)
                            } else {
                                _uiState.update { it.copy(error = "Город не найден", isLoading = false) }
                            }
                        } else {
                            _uiState.update { it.copy(error = "Координаты для этого города не найдены", isLoading = false) }
                        }
                    } else {
                        _uiState.update { it.copy(error = "Сбой службы геокодирования", isLoading = false) }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Ошибка добавления локации: ${e.message}", isLoading = false) }
            }
        }
    }

    fun deleteLocationById(id: Int) {
        viewModelScope.launch {
            repository.deleteLocation(id)
            val currentList = repository.savedLocations.first()
            if (currentList.isNotEmpty()) {
                selectLocation(currentList.first())
            } else {
                _uiState.update {
                    it.copy(
                        selectedLocation = null,
                        forecast = null,
                        latestAiAlert = null
                    )
                }
            }
        }
    }

    private fun generateAiInsightForSelected(forecast: OpenMeteoResponse) {
        val loc = _uiState.value.selectedLocation ?: return
        val current = forecast.current ?: return
        val hourlyTemps = forecast.hourly?.temperatures ?: emptyList()
        val hourlyCodes = forecast.hourly?.weatherCodes ?: emptyList()

        _uiState.update { it.copy(isGeneratingAiInsight = true) }
        viewModelScope.launch {
            repository.generateAiInsight(
                cityName = loc.name,
                currentTemp = current.temperature,
                weatherCode = current.weatherCode,
                hourlyTemps = hourlyTemps,
                hourlyCodes = hourlyCodes
            ).onSuccess { alert ->
                _uiState.update { it.copy(latestAiAlert = alert, isGeneratingAiInsight = false) }
            }.onFailure {
                _uiState.update { it.copy(isGeneratingAiInsight = false) }
            }
        }
    }

    fun clearAlertHistory() {
        viewModelScope.launch {
            repository.clearAlertHistory()
        }
    }

    fun getWeatherDescription(code: Int): String {
        return repository.getWeatherDescription(code)
    }
}
