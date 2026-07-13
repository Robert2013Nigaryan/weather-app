package com.example.ui.weather

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.AiAlert
import com.example.data.database.SavedLocation
import com.example.data.model.OpenMeteoResponse
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.CosmicBlue
import com.example.ui.theme.DeepSlateBg
import com.example.ui.theme.GlassCardBg
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.HeavyRainBlue
import com.example.ui.theme.RadarGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

enum class HourlyMetric {
    TEMPERATURE, PRECIPITATION, WIND, HUMIDITY
}

private fun formatTemp(celsius: Double, isImperial: Boolean): String {
    return if (isImperial) {
        "${Math.round(celsius * 9.0 / 5.0 + 32.0)}°F"
    } else {
        "${celsius}°C"
    }
}

private fun formatTempNoUnit(celsius: Double, isImperial: Boolean): String {
    return if (isImperial) {
        "${Math.round(celsius * 9.0 / 5.0 + 32.0)}°"
    } else {
        "${celsius}°"
    }
}

private fun formatWind(kmh: Double, isImperial: Boolean): String {
    return if (isImperial) {
        "${String.format("%.1f", kmh * 0.621371)} mph"
    } else {
        "${kmh} km/h"
    }
}

private fun formatPressure(hpa: Double, isImperial: Boolean): String {
    return if (isImperial) {
        "${String.format("%.2f", hpa * 0.02953)} inHg"
    } else {
        "${hpa} hPa"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedLocations by viewModel.savedLocations.collectAsStateWithLifecycle()
    val alerts by viewModel.aiAlerts.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Radar 3D, 1: Forecast, 2: AI Insights
    var isDrawerOpen by remember { mutableStateOf(false) }
    var searchInput by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(DeepSlateBg),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = uiState.selectedLocation?.name ?: "МетеоПогода",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Сверхлокальный ИИ-прогноз погоды",
                            fontSize = 11.sp,
                            color = GlowCyan,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { isDrawerOpen = true },
                        modifier = Modifier.testTag("drawer_menu_button")
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = "Locations Menu", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleUnits() },
                        modifier = Modifier.testTag("unit_toggle_button")
                    ) {
                        Text(
                            text = if (uiState.isImperial) "°F" else "°C",
                            color = GlowCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    IconButton(
                        onClick = { viewModel.fetchWeatherForSelected(forceRefresh = true) },
                        modifier = Modifier.testTag("refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Forecast", tint = CosmicBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DeepSlateBg.copy(alpha = 0.9f),
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            // Elegant Cosmic Bottom Navigation Tabs
            NavigationBar(
                containerColor = GlassCardBg.copy(alpha = 0.95f),
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.WbSunny, contentDescription = "Погода") },
                    label = { Text("Погода", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = GlowCyan,
                        selectedTextColor = GlowCyan,
                        indicatorColor = GlassCardBg,
                        unselectedIconColor = Color.White.copy(alpha = 0.5f),
                        unselectedTextColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("tab_weather")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.QueryStats, contentDescription = "Графики") },
                    label = { Text("Графики", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CosmicBlue,
                        selectedTextColor = CosmicBlue,
                        indicatorColor = GlassCardBg,
                        unselectedIconColor = Color.White.copy(alpha = 0.5f),
                        unselectedTextColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("tab_metrics")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "Анализ ИИ") },
                    label = { Text("Анализ ИИ", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = BrightAmber,
                        selectedTextColor = BrightAmber,
                        indicatorColor = GlassCardBg,
                        unselectedIconColor = Color.White.copy(alpha = 0.5f),
                        unselectedTextColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("tab_ai_insights")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(DeepSlateBg)
        ) {
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = GlowCyan)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Считывание спутниковой телеметрии...", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    }
                }
            } else if (uiState.error != null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                        border = BorderStroke(1.dp, Color.Red.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = "Error", tint = Color.Red, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Ошибка телеметрии",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = uiState.error ?: "",
                                color = Color.White.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = { viewModel.fetchWeatherForSelected() },
                                colors = ButtonDefaults.buttonColors(containerColor = CosmicBlue)
                            ) {
                                Text("Переподключить сигнал")
                            }
                        }
                    }
                }
            } else {
                // Active Dashboard Content depending on selected tab
                when (selectedTab) {
                    0 -> WeatherDashboardContent(uiState, viewModel)
                    1 -> MetricsModeContent(uiState, viewModel)
                    2 -> AiInsightsModeContent(uiState, alerts, viewModel)
                }
            }

            // --- Custom Slide-in Drawer for Bookmarked Locations / Search ---
            AnimatedVisibility(
                visible = isDrawerOpen,
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable { isDrawerOpen = false }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(0.85f)
                            .background(GlassCardBg)
                            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)))
                            .clickable(enabled = false) {}
                            .padding(24.dp)
                            .navigationBarsPadding()
                            .statusBarsPadding()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "МЕТЕОЦЕНТР",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = GlowCyan
                            )
                            IconButton(onClick = { isDrawerOpen = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Закрыть меню", tint = Color.White)
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Add Location Search Box
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(DeepSlateBg)
                                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp)
                        ) {
                            TextField(
                                value = searchInput,
                                onValueChange = { searchInput = it },
                                placeholder = { Text("Поиск города...", color = Color.White.copy(alpha = 0.4f), fontSize = 14.sp) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("location_search_input"),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                singleLine = true
                            )
                            IconButton(
                                onClick = {
                                    if (searchInput.isNotBlank()) {
                                        viewModel.searchAndAddLocation(searchInput)
                                        searchInput = ""
                                    }
                                },
                                modifier = Modifier.testTag("add_location_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Поиск", tint = GlowCyan)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "РЕКОМЕНДУЕМЫЕ ГОРОДА",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.5f)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Quick selection row for Russian Cities
                        androidx.compose.foundation.lazy.LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val popularCities = listOf(
                                Triple("Москва", 55.7558, 37.6173),
                                Triple("Санкт-Петербург", 59.9343, 30.3351),
                                Triple("Сочи", 43.6028, 39.7342),
                                Triple("Новосибирск", 55.0084, 82.9357),
                                Triple("Екатеринбург", 56.8389, 60.6057)
                            )
                            items(popularCities.size) { index ->
                                val (name, lat, lon) = popularCities[index]
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(DeepSlateBg)
                                        .border(BorderStroke(1.dp, GlowCyan.copy(alpha = 0.3f)), RoundedCornerShape(16.dp))
                                        .clickable {
                                            viewModel.addAndSelectLocation(name, lat, lon)
                                            isDrawerOpen = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = name,
                                        color = GlowCyan,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = "ОТСЛЕЖИВАЕМЫЕ ГОРОДА",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.5f)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(savedLocations) { item ->
                                val isSelected = uiState.selectedLocation?.id == item.id
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) CosmicBlue.copy(alpha = 0.15f) else DeepSlateBg.copy(alpha = 0.5f))
                                        .border(
                                            BorderStroke(
                                                1.dp,
                                                if (isSelected) CosmicBlue.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.05f)
                                            ),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            viewModel.selectLocation(item)
                                            isDrawerOpen = false
                                        }
                                        .padding(14.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Place,
                                        contentDescription = "Локация",
                                        tint = if (isSelected) GlowCyan else Color.White.copy(alpha = 0.4f)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Шир: ${String.format("%.4f", item.latitude)} Долг: ${String.format("%.4f", item.longitude)}",
                                            color = Color.White.copy(alpha = 0.5f),
                                            fontSize = 10.sp
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteLocationById(item.id) },
                                        modifier = Modifier.testTag("delete_location_${item.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Удалить",
                                            tint = Color.Red.copy(alpha = 0.6f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 16.dp))
                        Text(
                            text = "Система работает на базе Open-Meteo и ИИ Gemini.",
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.3f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 0: REAL WEATHER APP HOME DASHBOARD
// ==========================================
fun getWeatherGradient(code: Int): Brush {
    val colors = when (code) {
        0 -> listOf(Color(0xFF2C5364), Color(0xFF203A43), Color(0xFF0F2027)) // Clear/Sunny
        1, 2, 3 -> listOf(Color(0xFF3A6073), Color(0xFF16222F)) // Cloudy
        45, 48 -> listOf(Color(0xFF304352), Color(0xFF86A8E7)) // Fog/Overcast
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67 -> listOf(Color(0xFF1F1C2C), Color(0xFF928DAB)) // Rainy
        71, 73, 75, 77, 85, 86 -> listOf(Color(0xFF2c3e50), Color(0xFF3498db)) // Snowy
        80, 81, 82, 95, 96, 99 -> listOf(Color(0xFF111827), Color(0xFF312E81)) // Thunderstorm
        else -> listOf(Color(0xFF1E293B), Color(0xFF0F172A)) // Default
    }
    return Brush.verticalGradient(colors)
}

@Composable
fun WeatherDashboardContent(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel
) {
    val forecast = uiState.forecast ?: return
    val current = forecast.current ?: return
    val hourly = forecast.hourly ?: return
    val daily = forecast.daily ?: return

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        // 1. Current Weather Overview Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("current_weather_card"),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(getWeatherGradient(current.weatherCode))
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Weather icon
                        Icon(
                            imageVector = getWeatherIcon(current.weatherCode),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .size(72.dp)
                                .shadow(8.dp, CircleShape)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // Description
                        Text(
                            text = viewModel.getWeatherDescription(current.weatherCode).uppercase(),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Large Temperature
                        Text(
                            text = formatTemp(current.temperature, uiState.isImperial),
                            color = Color.White,
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-2).sp
                        )
                        
                        // Apparent Temp
                        Text(
                            text = "Ощущается как: " + formatTemp(current.apparentTemperature, uiState.isImperial),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 2. Hourly Forecast scrolling row
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ПОЧАСОВОЙ ПРОГНОЗ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlowCyan,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    
                    val hourlyTimes = hourly.time.take(12)
                    val hourlyTemps = hourly.temperatures.take(12)
                    val hourlyCodes = hourly.weatherCodes?.take(12) ?: List(12) { current.weatherCode }
                    val hourlyRain = hourly.precipitationProbabilities?.take(12)
                    
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(hourlyTimes.size) { index ->
                            val labelRaw = hourlyTimes[index]
                            val isFirst = index == 0
                            val displayTime = if (isFirst) {
                                "Сейчас"
                            } else {
                                try {
                                    val parts = labelRaw.split("T")
                                    if (parts.size > 1) parts[1] else labelRaw
                                } catch (e: Exception) {
                                    labelRaw
                                }
                            }
                            
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isFirst) CosmicBlue.copy(alpha = 0.2f) else Color.Transparent)
                                    .border(
                                        BorderStroke(1.dp, if (isFirst) CosmicBlue.copy(alpha = 0.3f) else Color.Transparent),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = displayTime,
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp,
                                    fontWeight = if (isFirst) FontWeight.Bold else FontWeight.Normal
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Icon(
                                    imageVector = getWeatherIcon(hourlyCodes[index]),
                                    contentDescription = null,
                                    tint = if (isFirst) GlowCyan else Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = formatTempNoUnit(hourlyTemps[index], uiState.isImperial),
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                
                                val rainChance = hourlyRain?.get(index) ?: 0
                                if (rainChance > 0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.WaterDrop,
                                            contentDescription = null,
                                            tint = HeavyRainBlue,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = "$rainChance%",
                                            color = HeavyRainBlue,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Weekly Forecast Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ПРОГНОЗ НА 7 ДНЕЙ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlowCyan,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    daily.time.forEachIndexed { i, timeStr ->
                        val date = try {
                            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                            parser.parse(timeStr)
                        } catch (e: Exception) {
                            null
                        }
                        val formattedDate = date?.let {
                            SimpleDateFormat("EEE, d MMM", java.util.Locale("ru")).format(it)
                        } ?: timeStr

                        val weatherDesc = viewModel.getWeatherDescription(daily.weatherCodes[i])

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1.5f)) {
                                Text(
                                    text = formattedDate,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = weatherDesc,
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 11.sp
                                )
                            }
                            Icon(
                                imageVector = getWeatherIcon(daily.weatherCodes[i]),
                                contentDescription = null,
                                tint = GlowCyan,
                                modifier = Modifier
                                    .size(24.dp)
                                    .weight(0.5f)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Row(
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Text(
                                    text = formatTempNoUnit(daily.temperaturesMax[i], uiState.isImperial),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = formatTempNoUnit(daily.temperaturesMin[i], uiState.isImperial),
                                    color = Color.White.copy(alpha = 0.4f),
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                        if (i < daily.time.lastIndex) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                        }
                    }
                }
            }
        }

        // 4. Detailed weather indicators
        item {
            Text(
                text = "ПОДРОБНЫЕ ПОКАЗАТЕЛИ",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.5f),
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Air, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ВЕТЕР", fontSize = 9.sp, color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(formatWind(current.windSpeed, uiState.isImperial), fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = RadarGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ВЛАЖНОСТЬ", fontSize = 9.sp, color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("${Math.round(current.relativeHumidity)}%", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = CosmicBlue, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ДАВЛЕНИЕ", fontSize = 9.sp, color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(formatPressure(current.pressure, uiState.isImperial), fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Cloud, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ОБЛАЧНОСТЬ", fontSize = 9.sp, color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("${current.cloudCover}%", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Circular wind dial compass & solar zenith tracker card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "НАПРАВЛЕНИЕ ВЕТРА",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = GlowCyan,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        WindCompassDial(
                            directionAngle = current.windDirection,
                            speed = current.windSpeed,
                            modifier = Modifier.size(80.dp)
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "СОЛНЕЧНЫЙ ЦИКЛ",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrightAmber,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        SolarZenithCurve(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DetailMiniCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GlassCardBg)
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(label, fontSize = 9.sp, color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
            Text(value, fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
        }
    }
}

// ==========================================
// TAB 1: METRICS & MICRO FORECAST CHARTS
// ==========================================
@Composable
fun MetricsModeContent(
    uiState: WeatherUiState,
    viewModel: WeatherViewModel
) {
    val forecast = uiState.forecast ?: return
    val hourly = forecast.hourly ?: return
    val daily = forecast.daily ?: return

    var activeMetric by remember { mutableStateOf(HourlyMetric.TEMPERATURE) }

    // Show dynamic charts drawn on Canvas
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Multi-Metric Selector Tab Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GlassCardBg.copy(alpha = 0.5f))
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)), RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HourlyMetric.values().forEach { metric ->
                    val isSelected = activeMetric == metric
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CosmicBlue.copy(alpha = 0.25f) else Color.Transparent)
                            .border(
                                BorderStroke(1.dp, if (isSelected) CosmicBlue.copy(alpha = 0.4f) else Color.Transparent),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { activeMetric = metric }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (metric) {
                                HourlyMetric.TEMPERATURE -> "Темп"
                                HourlyMetric.PRECIPITATION -> "Осадки %"
                                HourlyMetric.WIND -> "Ветер"
                                HourlyMetric.HUMIDITY -> "Влажность"
                            },
                            color = if (isSelected) GlowCyan else Color.White.copy(alpha = 0.6f),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Selected Trend Canvas Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val chartColor = when (activeMetric) {
                        HourlyMetric.TEMPERATURE -> GlowCyan
                        HourlyMetric.PRECIPITATION -> HeavyRainBlue
                        HourlyMetric.WIND -> BrightAmber
                        HourlyMetric.HUMIDITY -> RadarGreen
                    }
                    val suffix = when (activeMetric) {
                        HourlyMetric.TEMPERATURE -> if (uiState.isImperial) "°F" else "°C"
                        HourlyMetric.PRECIPITATION -> "%"
                        HourlyMetric.WIND -> if (uiState.isImperial) " миль/ч" else " км/ч"
                        HourlyMetric.HUMIDITY -> "%"
                    }
                    val values = when (activeMetric) {
                        HourlyMetric.TEMPERATURE -> hourly.temperatures.take(12).map { 
                             if (uiState.isImperial) (it * 9.0 / 5.0 + 32.0) else it 
                        }
                        HourlyMetric.PRECIPITATION -> hourly.precipitationProbabilities?.take(12)?.map { it.toDouble() } ?: emptyList()
                        HourlyMetric.WIND -> hourly.windSpeeds?.take(12)?.map { 
                             if (uiState.isImperial) (it * 0.621371) else it 
                        } ?: emptyList()
                        HourlyMetric.HUMIDITY -> hourly.relativeHumidities?.take(12)?.map { it.toDouble() } ?: emptyList()
                    }

                    val metricLabel = when (activeMetric) {
                        HourlyMetric.TEMPERATURE -> "ПОЧАСОВАЯ ТЕМПЕРАТУРА (12Ч)"
                        HourlyMetric.PRECIPITATION -> "ВЕРОЯТНОСТЬ ОСАДКОВ (12Ч)"
                        HourlyMetric.WIND -> "СКОРОСТЬ ВЕТРА (12Ч)"
                        HourlyMetric.HUMIDITY -> "ОТНОСИТЕЛЬНАЯ ВЛАЖНОСТЬ (12Ч)"
                    }

                    Text(
                        text = metricLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = chartColor
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    HourlyTempCanvasLineChart(
                        times = hourly.time.take(12),
                        temps = values,
                        color = chartColor,
                        valueSuffix = suffix,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                }
            }
        }

        // Circular Wind Dial & Solar Arc Layout
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Circular Wind Direction Dial
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "НАПРАВЛЕНИЕ ВЕТРА",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = GlowCyan,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        WindCompassDial(
                            directionAngle = forecast.current?.windDirection ?: 0.0,
                            speed = forecast.current?.windSpeed ?: 0.0,
                            modifier = Modifier.size(100.dp)
                        )
                    }
                }

                // Solar Arc Curve (Sunrise/Sunset Tracker)
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "СОЛНЕЧНЫЙ ЦИКЛ",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrightAmber,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        SolarZenithCurve(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                        )
                    }
                }
            }
        }

        // Weekly Matrix Forecast List
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "ПРОГНОЗ НА 7 ДНЕЙ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    daily.time.forEachIndexed { i, timeStr ->
                        val date = try {
                            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                            parser.parse(timeStr)
                        } catch (e: Exception) {
                            null
                        }
                        val formattedDate = date?.let {
                            SimpleDateFormat("EEE, d MMM", java.util.Locale("ru")).format(it)
                        } ?: timeStr

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = formattedDate,
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1.5f)
                            )
                            Icon(
                                imageVector = getWeatherIcon(daily.weatherCodes[i]),
                                contentDescription = null,
                                tint = GlowCyan,
                                modifier = Modifier.size(18.dp).weight(0.5f)
                            )
                            Text(
                                text = formatTempNoUnit(daily.temperaturesMax[i], uiState.isImperial),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.8f)
                            )
                            Text(
                                text = formatTempNoUnit(daily.temperaturesMin[i], uiState.isImperial),
                                color = Color.White.copy(alpha = 0.4f),
                                fontSize = 14.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                        if (i < daily.time.lastIndex) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 2: AI INSIGHTS & ALERT HISTORY
// ==========================================
@Composable
fun AiInsightsModeContent(
    uiState: WeatherUiState,
    alerts: List<AiAlert>,
    viewModel: WeatherViewModel
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Dynamic Threshold Configuration Matrix Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                border = BorderStroke(1.dp, GlowCyan.copy(alpha = 0.15f))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SettingsSuggest, contentDescription = null, tint = GlowCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "КОНТРОЛЛЕР ПОРОГОВ МЕТЕО",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = GlowCyan
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Откалибруйте атмосферные показатели ниже, чтобы автоматически запускать сигналы предупреждений в локальной базе данных.",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Temperature High Threshold Slider
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Предупреждение по температуре", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                            Text(
                                text = if (uiState.isImperial) "${Math.round(uiState.tempHighThreshold * 9f / 5f + 32f)}°F" else "${uiState.tempHighThreshold}°C",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = GlowCyan
                            )
                        }
                        Slider(
                            value = uiState.tempHighThreshold,
                            onValueChange = { viewModel.updateTempThreshold(it) },
                            valueRange = 15f..40f,
                            colors = SliderDefaults.colors(
                                thumbColor = GlowCyan,
                                activeTrackColor = GlowCyan.copy(alpha = 0.5f),
                                inactiveTrackColor = Color.White.copy(alpha = 0.1f)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Wind Speed Threshold Slider
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Лимит скорости ветра", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                            Text(
                                text = if (uiState.isImperial) "${Math.round(uiState.windThreshold * 0.621371f)} миль/ч" else "${uiState.windThreshold} км/ч",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicBlue
                            )
                        }
                        Slider(
                            value = uiState.windThreshold,
                            onValueChange = { viewModel.updateWindThreshold(it) },
                            valueRange = 5f..50f,
                            colors = SliderDefaults.colors(
                                thumbColor = CosmicBlue,
                                activeTrackColor = CosmicBlue.copy(alpha = 0.5f),
                                inactiveTrackColor = Color.White.copy(alpha = 0.1f)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Rain Probability Threshold Slider
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Порог вероятности осадков", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                            Text(
                                text = "${Math.round(uiState.rainThreshold)}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrightAmber
                            )
                        }
                        Slider(
                            value = uiState.rainThreshold,
                            onValueChange = { viewModel.updateRainThreshold(it) },
                            valueRange = 10f..90f,
                            colors = SliderDefaults.colors(
                                thumbColor = BrightAmber,
                                activeTrackColor = BrightAmber.copy(alpha = 0.5f),
                                inactiveTrackColor = Color.White.copy(alpha = 0.1f)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { viewModel.evaluateCustomAlerts() },
                        colors = ButtonDefaults.buttonColors(containerColor = GlowCyan.copy(alpha = 0.1f)),
                        border = BorderStroke(1.dp, GlowCyan.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ПРИНУДИТЕЛЬНЫЙ АНАЛИЗ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        // AI Generative Section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassCardBg),
                border = BorderStroke(1.dp, GlowCyan.copy(alpha = 0.15f))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BrightAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ОТЧЕТ ИИ GEMINI",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BrightAmber
                            )
                        }
                        if (uiState.isGeneratingAiInsight) {
                            CircularProgressIndicator(
                                color = BrightAmber,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    val activeAlert = uiState.latestAiAlert
                    if (activeAlert != null) {
                        Text(
                            text = activeAlert.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = activeAlert.message,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    } else {
                        Text(
                            text = "Ожидание спутникового анализа. Нажмите кнопку обновления в верхнем меню для синтеза данных.",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Historic AI Alerts Block
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ИСТОРИЯ ПРЕДУПРЕЖДЕНИЙ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.5f)
                )
                if (alerts.isNotEmpty()) {
                    Text(
                        text = "Очистить историю",
                        color = CosmicBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { viewModel.clearAlertHistory() }
                    )
                }
            }
        }

        if (alerts.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Статический щит активен. Ранее инцидентов не обнаружено.",
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            items(alerts) { alert ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = when (alert.level) {
                            "ALERT" -> Color(0x22FF3B30)
                            "WARNING" -> Color(0x22FF9500)
                            else -> GlassCardBg
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        when (alert.level) {
                            "ALERT" -> Color(0x44FF3B30)
                            "WARNING" -> Color(0x44FF9500)
                            else -> Color.White.copy(alpha = 0.05f)
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = alert.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when (alert.level) {
                                            "ALERT" -> Color(0xFFFF3B30).copy(alpha = 0.2f)
                                            "WARNING" -> Color(0xFFFF9500).copy(alpha = 0.2f)
                                            else -> Color.White.copy(alpha = 0.1f)
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = when (alert.level) {
                                        "ALERT" -> "ОПАСНОСТЬ"
                                        "WARNING" -> "ПРЕДУПРЕЖДЕНИЕ"
                                        else -> "ИНФО"
                                    },
                                    color = when (alert.level) {
                                        "ALERT" -> Color(0xFFFF453A)
                                        "WARNING" -> Color(0xFFFF9F0A)
                                        else -> Color.White
                                    },
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = alert.message,
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// CUSTOM CANVAS CHART DRAWING HELPERS
// ==========================================

@Composable
fun HourlyTempCanvasLineChart(
    times: List<String>,
    temps: List<Double>,
    color: Color = CosmicBlue,
    valueSuffix: String = "",
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (temps.isEmpty()) return@Canvas

        val maxTemp = temps.maxOrNull() ?: 1.0
        val minTemp = temps.minOrNull() ?: 0.0
        val diff = if (maxTemp == minTemp) 1.0 else (maxTemp - minTemp)

        val paddingX = 50f
        val paddingY = 50f
        val drawingWidth = size.width - 2 * paddingX
        val drawingHeight = size.height - 2 * paddingY

        val stepX = drawingWidth / (temps.size - 1)

        val points = temps.mapIndexed { index, temp ->
            val cx = paddingX + index * stepX
            val cy = paddingY + drawingHeight - ((temp - minTemp) / diff).toFloat() * drawingHeight
            Offset(cx, cy)
        }

        // Draw background grid lines
        for (i in 0..4) {
            val gridY = paddingY + i * (drawingHeight / 4)
            drawLine(
                color = Color.White.copy(alpha = 0.05f),
                start = Offset(paddingX, gridY),
                end = Offset(size.width - paddingX, gridY),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Draw Area Fill Gradient Path
        val fillPath = Path().apply {
            moveTo(points.first().x, size.height - paddingY)
            points.forEach { lineTo(it.x, it.y) }
            lineTo(points.last().x, size.height - paddingY)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.25f), Color.Transparent)
            )
        )

        // Draw Line
        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
        }
        drawPath(
            path = linePath,
            color = color,
            style = Stroke(width = 2.5.dp.toPx())
        )

        // Configure Paint for text drawing
        val textPaint = android.graphics.Paint().apply {
            this.color = android.graphics.Color.WHITE
            this.textSize = 24f
            this.textAlign = android.graphics.Paint.Align.CENTER
            this.typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
        }

        val timePaint = android.graphics.Paint().apply {
            this.color = android.graphics.Color.argb(120, 255, 255, 255)
            this.textSize = 20f
            this.textAlign = android.graphics.Paint.Align.CENTER
        }

        // Draw circles and inline value labels
        drawIntoCanvas { canvas ->
            points.forEachIndexed { i, pt ->
                drawCircle(
                    color = color,
                    radius = 4.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = GlassCardBg,
                    radius = 2.dp.toPx(),
                    center = pt
                )

                // Render value string above the point
                val valStr = "${Math.round(temps[i])}$valueSuffix"
                canvas.nativeCanvas.drawText(
                    valStr,
                    pt.x,
                    pt.y - 12f,
                    textPaint
                )

                // Render time label (e.g., extracting "12:00" or similar from ISO timestamp)
                if (i % 2 == 0) {
                    val labelRaw = times[i]
                    val timeLabel = try {
                        val parts = labelRaw.split("T")
                        if (parts.size > 1) parts[1] else labelRaw
                    } catch (e: Exception) {
                        labelRaw
                    }
                    canvas.nativeCanvas.drawText(
                        timeLabel,
                        pt.x,
                        size.height - 12f,
                        timePaint
                    )
                }
            }
        }
    }
}

@Composable
fun WindCompassDial(
    directionAngle: Double,
    speed: Double,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.width / 2 - 10f

        // Draw Outer Circular Ring
        drawCircle(
            color = Color.White.copy(alpha = 0.1f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        // Draw directional ticks
        val cardinalDirs = listOf("С", "В", "Ю", "З")
        cardinalDirs.forEachIndexed { i, dir ->
            val angle = i * Math.PI / 2
            val tx = center.x + (radius - 12f) * cos(angle - Math.PI / 2).toFloat()
            val ty = center.y + (radius - 12f) * sin(angle - Math.PI / 2).toFloat()
            // Ticks are decorative for simplicity
            drawCircle(
                color = GlowCyan.copy(alpha = 0.6f),
                radius = 2.dp.toPx(),
                center = Offset(tx, ty)
            )
        }

        // Draw arrow reflecting wind angle rotation (Open-Meteo directions have 0 for North, rotating clockwise)
        val arrowRad = Math.toRadians(directionAngle - 90.0)
        val arrowLen = radius - 15f
        val ax = center.x + arrowLen * cos(arrowRad).toFloat()
        val ay = center.y + arrowLen * sin(arrowRad).toFloat()

        drawLine(
            color = GlowCyan,
            start = center,
            end = Offset(ax, ay),
            strokeWidth = 3.dp.toPx()
        )

        drawCircle(
            color = GlowCyan,
            radius = 6.dp.toPx(),
            center = center
        )
    }
}

@Composable
fun SolarZenithCurve(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Draw standard solar parabolic arc dotted path
        val path = Path().apply {
            moveTo(10f, h - 10f)
            quadraticTo(w / 2, -h / 2, w - 10f, h - 10f)
        }

        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.15f),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            )
        )

        // Draw sun along path (simulated at noon/apex)
        drawCircle(
            color = BrightAmber,
            radius = 8.dp.toPx(),
            center = Offset(w / 2, h / 4)
        )

        // Radiating sun rays
        drawCircle(
            color = BrightAmber.copy(alpha = 0.2f),
            radius = 16.dp.toPx(),
            center = Offset(w / 2, h / 4)
        )
    }
}

// Map WMO Weather Codes to Material Icons
fun getWeatherIcon(code: Int): androidx.compose.ui.graphics.vector.ImageVector {
    return when (code) {
        0 -> Icons.Default.WbSunny
        1, 2, 3 -> Icons.Default.CloudQueue
        45, 48 -> Icons.Default.FilterDrama
        51, 53, 55, 56, 57 -> Icons.Default.WaterDrop
        61, 63, 65, 66, 67 -> Icons.Default.WaterDrop
        71, 73, 75, 77 -> Icons.Default.AcUnit
        80, 81, 82 -> Icons.Default.Thunderstorm
        85, 86 -> Icons.Default.AcUnit
        95, 96, 99 -> Icons.Default.Thunderstorm
        else -> Icons.Default.Cloud
    }
}
