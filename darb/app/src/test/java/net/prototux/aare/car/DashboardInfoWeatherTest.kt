package net.prototux.aare.car

import app.darb.car.ui.cockpit.skyWord
import net.prototux.aare.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What Open-Meteo's answer comes to on the car's screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class DashboardInfoWeatherTest {
    private fun answer(now: String, daily: String = "") = """{"latitude":24.7,"longitude":46.7,"utc_offset_seconds":10800,
        "current_units":{"temperature_2m":"°C"},"current":{"time":"2026-12-30T18:00","interval":900,$now}$daily}"""

    @Test fun `the temperatures are rounded, not cut off`() {
        val w = DashboardInfo.readWeather(answer(""""temperature_2m":18.5,"weather_code":2,"is_day":0""",
            ""","daily":{"time":["2026-12-30"],"temperature_2m_max":[24.4],"temperature_2m_min":[-0.6]}"""), "°")
        assertEquals(Weather(19, "°", 2, day = false, high = 24, low = -1), w)
    }

    @Test fun `without the day's highest and lowest there are none`() {
        assertEquals(Weather(-3, "°F", 71, day = true), DashboardInfo.readWeather(answer(""""temperature_2m":-3.2,"weather_code":71"""), "°F"))
        assertEquals(null, DashboardInfo.readWeather(answer(""""temperature_2m":1,"weather_code":0""", ""","daily":{"temperature_2m_max":[null],"temperature_2m_min":[]}"""), "°").high)
        assertThrows(org.json.JSONException::class.java) { DashboardInfo.readWeather("""{"error":true,"reason":"too many"}""", "°") }
    }

    /** Every code the service has (its documentation's table of WMO 4677). */
    @Test fun `the sky is called what it is`() {
        val sky = mapOf(
            R.string.darb_sky_clear to listOf(0), R.string.darb_sky_mostly_clear to listOf(1), R.string.darb_sky_partly_cloudy to listOf(2), R.string.darb_sky_cloudy to listOf(3),
            R.string.darb_sky_fog to listOf(45, 48), R.string.darb_sky_drizzle to listOf(51, 53, 55, 56, 57), R.string.darb_sky_rain to listOf(61, 63, 65, 66, 67),
            R.string.darb_sky_snow to listOf(71, 73, 75, 77, 85, 86), R.string.darb_sky_showers to listOf(80, 81, 82), R.string.darb_sky_storm to listOf(95, 96, 99),
        )
        assertEquals(28, sky.values.sumOf { it.size })
        for ((word, codes) in sky) for (code in codes) assertEquals("$code", word, skyWord(Weather(20, "°", code, true)))
    }
}
