package com.example.data.remote

import com.example.domain.model.WeatherInfo
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeocodingResponse(
    val results: List<GeocodingResult>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val admin1: String? = null
)

@JsonClass(generateAdapter = true)
data class ForecastResponse(
    val current: CurrentWeatherDto? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
    @Json(name = "temperature_2m") val temperature2m: Double,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int? = null,
    @Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double? = null,
    @Json(name = "weather_code") val weatherCode: Int? = null
)

interface GeocodingApi {
    @GET("v1/search")
    suspend fun searchCity(
        @Query("name") name: String,
        @Query("count") count: Int = 1,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json"
    ): GeocodingResponse
}

interface ForecastApi {
    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m",
        @Query("timezone") timezone: String = "auto"
    ): ForecastResponse
}

class WeatherRepository {
    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val geocodingApi: GeocodingApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://geocoding-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeocodingApi::class.java)
    }

    private val forecastApi: ForecastApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ForecastApi::class.java)
    }

    suspend fun fetchWeatherByCity(city: String): Result<WeatherInfo> {
        return runCatching {
            val geo = geocodingApi.searchCity(city.trim())
            val place = geo.results?.firstOrNull()
                ?: error("Could not find location \"$city\".")
            val forecast = forecastApi.getCurrentWeather(place.latitude, place.longitude)
            val current = forecast.current ?: error("Weather data unavailable right now.")
            val region = listOfNotNull(place.admin1, place.country).joinToString(", ")
            WeatherInfo(
                cityName = place.name,
                regionLabel = region,
                temperatureCelsius = current.temperature2m,
                apparentTempCelsius = current.apparentTemperature ?: current.temperature2m,
                windSpeedKmh = current.windSpeed10m ?: 0.0,
                humidityPercent = current.relativeHumidity2m ?: 0,
                conditionLabel = describeWmoCode(current.weatherCode ?: 0)
            )
        }
    }

    suspend fun fetchWeatherByCoordinates(
        latitude: Double,
        longitude: Double,
        label: String = "Current Location"
    ): Result<WeatherInfo> {
        return runCatching {
            val forecast = forecastApi.getCurrentWeather(latitude, longitude)
            val current = forecast.current ?: error("Weather data unavailable right now.")
            WeatherInfo(
                cityName = label,
                regionLabel = "%.2f, %.2f".format(latitude, longitude),
                temperatureCelsius = current.temperature2m,
                apparentTempCelsius = current.apparentTemperature ?: current.temperature2m,
                windSpeedKmh = current.windSpeed10m ?: 0.0,
                humidityPercent = current.relativeHumidity2m ?: 0,
                conditionLabel = describeWmoCode(current.weatherCode ?: 0)
            )
        }
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Variable Skies"
    }
}
