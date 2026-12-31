package net.prototux.aare.car

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Which place the prayer times and the weather are for: the one the phone is at now, not the one it was at before a journey. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class DashboardInfoPlaceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val places = app.getSystemService(LocationManager::class.java)

    private fun at(latitude: Double, longitude: Double, from: String = LocationManager.NETWORK_PROVIDER) = Location(from).apply {
        this.latitude = latitude; this.longitude = longitude; accuracy = 50f
        time = System.currentTimeMillis(); elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    private val riyadh = at(24.71, 46.68)

    @Test fun `an old place is looked up again soon, a new one after five minutes`() {
        assertEquals(15_000L, DashboardInfo.nextLook(null))
        assertEquals(15_000L, DashboardInfo.nextLook(2 * 3_600_000L))
        assertEquals(5 * 60_000L, DashboardInfo.nextLook(0))
        assertEquals(5 * 60_000L, DashboardInfo.nextLook(9 * 60_000L))
    }

    @Test fun `the weather of another town isn't kept`() {
        assertFalse(DashboardInfo.elsewhere(null, riyadh))
        assertFalse("across the town", DashboardInfo.elsewhere(riyadh, at(24.85, 46.80)))
        assertTrue("in Jeddah", DashboardInfo.elsewhere(riyadh, at(21.54, 39.17)))
    }

    @Test fun `the phone is asked where it is, once at a time`() {
        val phone = shadowOf(places)
        phone.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        phone.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        DashboardInfo.askPhone(app)
        assertEquals("not without leave", 0, asking())
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        DashboardInfo.askPhone(app)
        DashboardInfo.askPhone(app)
        assertEquals("each way once", 2, asking())
        phone.simulateLocation(at(21.54, 39.17)); phone.simulateLocation(at(21.54, 39.17, LocationManager.GPS_PROVIDER))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("both have answered", 0, asking())
        assertEquals(21.54, DashboardInfo.phoneLocation(app)!!.latitude, .001)
        // Sooner than that it would answer at once with the place it has just found.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        DashboardInfo.askPhone(app)
        assertEquals("it can be asked again", 2, asking())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        assertEquals("it gives up in time", 0, asking())
    }

    private fun asking() = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).sumOf { shadowOf(places).getLocationRequests(it).size }
}
