package com.xiaoman.campus.data.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class WeatherInfo(
    val city: String = "",
    val temperature: Double = 0.0,
    val apparent: Double = 0.0,
    val humidity: Int = 0,
    val wind: Double = 0.0,
    val code: Int = 0,
    val condition: String = "",
    val emoji: String = "",
    val rainProbability: Int = 0,
    val high: Double = 0.0,
    val low: Double = 0.0,
    val isDay: Boolean = true,
    val updatedAt: Long = 0L
) {
    val temperatureText: String get() = "${temperature.toInt()}°C"
    val rangeText: String get() = if (high == 0.0 && low == 0.0) "" else "${low.toInt()}° / ${high.toInt()}°"
    val umbrellaHint: String?
        get() = when {
            rainProbability >= 60 || code in setOf(61, 63, 65, 80, 81, 82, 95, 96, 99) -> "今天可能会下雨，记得带伞"
            code in setOf(71, 73, 75, 85, 86, 77) -> "今天有雪，路上慢一点"
            rainProbability >= 35 -> "可能有阵雨，带把伞更稳"
            else -> null
        }
}

data class WeatherState(
    val loading: Boolean = false,
    val data: WeatherInfo? = null,
    val error: String? = null
)

data class CityOption(val name: String, val latitude: Double, val longitude: Double)

object Cities {
    val list = listOf(
        CityOption("北京", 39.9042, 116.4074), CityOption("上海", 31.2304, 121.4737),
        CityOption("广州", 23.1291, 113.2644), CityOption("深圳", 22.5431, 114.0579),
        CityOption("杭州", 30.2741, 120.1551), CityOption("南京", 32.0603, 118.7969),
        CityOption("武汉", 30.5928, 114.3055), CityOption("成都", 30.5728, 104.0668),
        CityOption("重庆", 29.5630, 106.5516), CityOption("西安", 34.3416, 108.9398),
        CityOption("天津", 39.0842, 117.2009), CityOption("苏州", 31.2989, 120.5853),
        CityOption("长沙", 28.2282, 112.9388), CityOption("郑州", 34.7466, 113.6254),
        CityOption("青岛", 36.0671, 120.3826), CityOption("大连", 38.9140, 121.6147),
        CityOption("厦门", 24.4798, 118.0894), CityOption("福州", 26.0745, 119.2965),
        CityOption("济南", 36.6512, 117.1201), CityOption("合肥", 31.8206, 117.2272),
        CityOption("昆明", 25.0389, 102.7183), CityOption("南昌", 28.6820, 115.8579),
        CityOption("南宁", 22.8170, 108.3665), CityOption("贵阳", 26.6470, 106.6302),
        CityOption("兰州", 36.0611, 103.8343), CityOption("太原", 37.8706, 112.5489),
        CityOption("石家庄", 38.0428, 114.5149), CityOption("哈尔滨", 45.8038, 126.5350),
        CityOption("长春", 43.8171, 125.3235), CityOption("沈阳", 41.8057, 123.4315),
        CityOption("乌鲁木齐", 43.8256, 87.6168), CityOption("拉萨", 29.6520, 91.1721),
        CityOption("海口", 20.0440, 110.1999), CityOption("三亚", 18.2528, 109.5119),
        CityOption("宁波", 29.8683, 121.5440), CityOption("无锡", 31.4912, 120.3119),
        CityOption("珠海", 22.2707, 113.5767), CityOption("东莞", 23.0207, 113.7518),
        CityOption("佛山", 23.0218, 113.1219), CityOption("常州", 31.8107, 119.9741),
        CityOption("扬州", 32.3942, 119.4129), CityOption("徐州", 34.2044, 117.2858),
        CityOption("烟台", 37.4638, 121.4479), CityOption("洛阳", 34.6197, 112.4540)
    )
}

class WeatherRepository(
    private val context: Context,
    private val settingsStore: SettingsStore
) {
    private val _state = MutableStateFlow(WeatherState())
    val state = _state.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun start(scope: CoroutineScope) {
        scope.launch {
            loadCache()
            val settings = settingsStore.current()
            if (settings.weatherLat != 0.0 && settings.weatherLon != 0.0) {
                refresh(force = false)
            }
            while (true) {
                delay(30 * 60_000L)
                runCatching { refresh(force = true) }
            }
        }
    }

    suspend fun ensureFresh() {
        val s = settingsStore.current()
        if (s.weatherLat == 0.0 || s.weatherLon == 0.0) return
        if (System.currentTimeMillis() - s.weatherCacheAt > 30 * 60_000L) {
            runCatching { refresh(force = true) }
        }
    }

    suspend fun refresh(force: Boolean = false) = withContext(Dispatchers.IO) {
        val settings = settingsStore.current()
        if (settings.weatherLat == 0.0 || settings.weatherLon == 0.0) {
            _state.value = WeatherState(error = "还没设置城市")
            return@withContext
        }
        if (!force && _state.value.data != null && System.currentTimeMillis() - _state.value.data!!.updatedAt < 30 * 60_000L) {
            return@withContext
        }
        _state.value = _state.value.copy(loading = true, error = null)
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=${settings.weatherLat}&longitude=${settings.weatherLon}" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&timezone=auto&forecast_days=1"
            val request = Request.Builder().url(url).header("User-Agent", "Xiaoman/1.0").get().build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("天气接口 HTTP ${response.code}")
                val root = JSONObject(text)
                val current = root.optJSONObject("current") ?: error("天气数据为空")
                val daily = root.optJSONObject("daily")
                val code = current.optInt("weather_code", 0)
                val desc = WeatherCodes.describe(code)
                val info = WeatherInfo(
                    city = settings.weatherCity.ifBlank { "当前位置" },
                    temperature = current.optDouble("temperature_2m", 0.0),
                    apparent = current.optDouble("apparent_temperature", 0.0),
                    humidity = current.optInt("relative_humidity_2m", 0),
                    wind = current.optDouble("wind_speed_10m", 0.0),
                    code = code,
                    condition = desc.first,
                    emoji = desc.second,
                    rainProbability = daily?.optJSONArray("precipitation_probability_max")?.optInt(0, 0) ?: 0,
                    high = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, 0.0) ?: 0.0,
                    low = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, 0.0) ?: 0.0,
                    isDay = current.optInt("is_day", 1) == 1,
                    updatedAt = System.currentTimeMillis()
                )
                settingsStore.edit { p ->
                    p[SK.WEATHER_CACHE] = WeatherInfoCodec.encode(info)
                    p[SK.WEATHER_CACHE_AT] = info.updatedAt
                }
                _state.value = WeatherState(data = info)
                AppLogger.i("Weather", "天气更新：${info.city} ${info.condition} ${info.temperature.toInt()}°C")
            }
        }.onFailure { e ->
            AppLogger.w("Weather", "天气获取失败：${e.message}")
            _state.value = _state.value.copy(loading = false, error = "天气获取失败，稍后再试")
        }
    }

    suspend fun setCity(name: String, latitude: Double, longitude: Double) {
        settingsStore.edit { p ->
            p[SK.WEATHER_CITY] = name
            p[SK.WEATHER_LAT] = latitude
            p[SK.WEATHER_LON] = longitude
        }
        refresh(force = true)
    }

    suspend fun searchCities(query: String): List<CityOption> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext Cities.list.take(12)
        val local = Cities.list.filter { it.name.contains(q, true) }
        val remote = runCatching {
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=" +
                java.net.URLEncoder.encode(q, "UTF-8") + "&count=8&language=zh&format=json"
            val request = Request.Builder().url(url).header("User-Agent", "Xiaoman/1.0").get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val root = JSONObject(response.body?.string().orEmpty())
                val arr = root.optJSONArray("results") ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val name = o.optString("name")
                    val admin = o.optString("admin1")
                    if (name.isBlank()) null else CityOption(
                        name = if (admin.isNotBlank() && admin != name) "$name · $admin" else name,
                        latitude = o.optDouble("latitude"),
                        longitude = o.optDouble("longitude")
                    )
                }
            }
        }.getOrElse {
            AppLogger.w("Weather", "城市搜索失败：${it.message}")
            emptyList()
        }
        (local + remote).distinctBy { "${it.name}|${it.latitude}" }.take(12)
    }

    @SuppressLint("MissingPermission")
    fun lastKnownLocation(): Pair<Double, Double>? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        for (p in providers) {
            val location = runCatching { manager.getLastKnownLocation(p) }.getOrNull()
            if (location != null) return location.latitude to location.longitude
        }
        return null
    }

    private suspend fun loadCache() {
        val s = settingsStore.current()
        if (s.weatherCache.isBlank()) return
        runCatching {
            val info = WeatherInfoCodec.decode(s.weatherCache)
            _state.value = WeatherState(data = info)
        }.onFailure { AppLogger.w("Weather", "天气缓存解析失败") }
    }
}

object WeatherInfoCodec {
    fun encode(info: WeatherInfo): String = JSONObject()
        .put("city", info.city).put("temperature", info.temperature).put("apparent", info.apparent)
        .put("humidity", info.humidity).put("wind", info.wind).put("code", info.code)
        .put("condition", info.condition).put("emoji", info.emoji)
        .put("rainProbability", info.rainProbability).put("high", info.high).put("low", info.low)
        .put("isDay", info.isDay).put("updatedAt", info.updatedAt).toString()

    fun decode(text: String): WeatherInfo {
        val o = JSONObject(text)
        return WeatherInfo(
            city = o.optString("city"), temperature = o.optDouble("temperature"),
            apparent = o.optDouble("apparent"), humidity = o.optInt("humidity"),
            wind = o.optDouble("wind"), code = o.optInt("code"),
            condition = o.optString("condition"), emoji = o.optString("emoji"),
            rainProbability = o.optInt("rainProbability"), high = o.optDouble("high"),
            low = o.optDouble("low"), isDay = o.optBoolean("isDay", true),
            updatedAt = o.optLong("updatedAt")
        )
    }
}

object WeatherCodes {
    fun describe(code: Int): Pair<String, String> = when (code) {
        0 -> "晴" to "☀️"
        1, 2 -> "多云" to "⛅"
        3 -> "阴" to "☁️"
        45, 48 -> "雾" to "🌫️"
        51, 53, 55 -> "毛毛雨" to "🌦️"
        56, 57, 66, 67 -> "冻雨" to "🌧️"
        61, 63, 65 -> "下雨" to "🌧️"
        71, 73, 75 -> "下雪" to "🌨️"
        77 -> "雪粒" to "🌨️"
        80, 81, 82 -> "阵雨" to "🌦️"
        85, 86 -> "阵雪" to "🌨️"
        95 -> "雷雨" to "⛈️"
        96, 99 -> "雷暴冰雹" to "⛈️"
        else -> "天气未知" to "🌤️"
    }
}
