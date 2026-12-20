package com.tidalwatch.core

import com.tidalwatch.core.weather.OpenMeteo
import com.tidalwatch.core.weather.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class OpenMeteoTest {
    // Extrait d'une réponse réelle d'Open-Meteo (timeformat=unixtime), raccourci.
    private val forecast = """
        {"latitude":48.38,"longitude":-4.5,"utc_offset_seconds":3600,"timezone":"Europe/Paris",
         "current_units":{"temperature_2m":"°C"},
         "current":{"time":1797757200,"interval":900,"temperature_2m":9.4,"apparent_temperature":6.1,"relative_humidity_2m":87,
           "weather_code":61,"wind_speed_10m":31.5,"wind_direction_10m":245,"wind_gusts_10m":58.3,"precipitation":0.4},
         "hourly":{"time":[1797753600,1797757200,1797760800],"temperature_2m":[9.1,9.4,null],"weather_code":[3,61,80],
           "precipitation":[0.0,0.4,1.2],"wind_speed_10m":[28.0,31.5,33.0]},
         "daily":{"time":[1797721200],"weather_code":[63],"temperature_2m_max":[10.2],"temperature_2m_min":[6.8],
           "precipitation_sum":[7.5],"wind_speed_10m_max":[41.0]}}
    """.trimIndent()

    @Test fun parsesForecast() {
        val r = OpenMeteo.parseForecast(forecast, "Brest", Instant.EPOCH)!!
        assertEquals(9.4, r.current.temperatureC, 1e-9)
        assertEquals(WeatherKind.RAIN, r.current.kind)
        assertEquals(245.0, r.current.windDirectionDeg!!, 1e-9)
        assertEquals("une heure sans température est ignorée", 2, r.hours.size)
        assertEquals(1, r.days.size)
        assertEquals(10.2, r.days[0].maxC, 1e-9)
        assertEquals(listOf(1797757200L), r.nextHours(Instant.ofEpochSecond(1797757300), 5).map { it.time.epochSecond })
    }

    @Test fun parsesMarineAndSearch() {
        val m = OpenMeteo.parseMarine("""{"current":{"time":1797757200,"wave_height":2.36,"wave_direction":270,"wave_period":9.8,"sea_surface_temperature":12.9}}""")!!
        assertEquals(2.36, m.waveHeightM!!, 1e-9)
        assertNull("loin de la mer : rien", OpenMeteo.parseMarine("""{"current":{"time":1,"wave_height":null,"sea_surface_temperature":null}}"""))
        val places = OpenMeteo.parseSearch(
            """{"results":[{"id":1,"name":"Saint-Malo","latitude":48.6493,"longitude":-2.0257,"timezone":"Europe/Paris","country":"France","admin1":"Bretagne"}]}""",
        )
        assertEquals("Saint-Malo, Bretagne, France", places.single().label)
        assertTrue(OpenMeteo.parseSearch("""{"generationtime_ms":0.2}""").isEmpty())
    }

    @Test fun invalidJsonGivesNull() {
        assertNull(OpenMeteo.parseForecast("{\"current\":", "x", Instant.EPOCH))
        assertNull(OpenMeteo.parseForecast("""{"error":true,"reason":"Cannot initialize"}""", "x", Instant.EPOCH))
        assertTrue(OpenMeteo.forecastUrl(48.3, -4.5).contains("models=meteofrance_seamless"))
    }
}
