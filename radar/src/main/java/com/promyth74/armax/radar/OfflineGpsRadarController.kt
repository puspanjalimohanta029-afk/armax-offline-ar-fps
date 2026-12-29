package com.promyth74.armax.radar

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager

enum class GpsRadarMode(val label: String) {
    GPS_LOCKED("GPS RADAR"),
    INDOOR_COMPASS_ONLY("COMPASS ONLY"),
}

data class GpsRadarFix(
    val mode: GpsRadarMode = GpsRadarMode.INDOOR_COMPASS_ONLY,
    val lat: Double? = null,
    val lng: Double? = null,
    val accuracyMeters: Float? = null,
)

/**
 * 100% offline LocationManager GPS controller (zero Google Play Services needed).
 * Automatically falls back to INDOOR_COMPASS_ONLY when GPS is disabled or no fix exists indoors.
 */
class OfflineGpsRadarController(
    context: Context,
    private val onFix: (GpsRadarFix) -> Unit,
) : LocationListener {

    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    @SuppressLint("MissingPermission")
    fun start() {
        val lm = locationManager ?: run {
            onFix(GpsRadarFix(GpsRadarMode.INDOOR_COMPASS_ONLY))
            return
        }
        val started = runCatching {
            val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (last != null) {
                onFix(GpsRadarFix(GpsRadarMode.GPS_LOCKED, last.latitude, last.longitude, last.accuracy))
            } else {
                onFix(GpsRadarFix(GpsRadarMode.INDOOR_COMPASS_ONLY))
            }
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1200L, 1.0f, this)
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2500L, 2.0f, this)
            }
            true
        }.getOrDefault(false)

        if (!started) {
            onFix(GpsRadarFix(GpsRadarMode.INDOOR_COMPASS_ONLY))
        }
    }

    fun stop() {
        runCatching { locationManager?.removeUpdates(this) }
    }

    override fun onLocationChanged(location: Location) {
        onFix(
            GpsRadarFix(
                mode = GpsRadarMode.GPS_LOCKED,
                lat = location.latitude,
                lng = location.longitude,
                accuracyMeters = location.accuracy,
            ),
        )
    }

    override fun onProviderDisabled(provider: String) {
        onFix(GpsRadarFix(GpsRadarMode.INDOOR_COMPASS_ONLY))
    }
}
