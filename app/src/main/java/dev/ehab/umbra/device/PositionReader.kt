package dev.ehab.umbra.device

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import dev.ehab.umbra.domain.Access
import dev.ehab.umbra.domain.Fix
import dev.ehab.umbra.domain.Position

/** Keep only the reported uncertainty and elapsed time. No coordinates leave this adapter. */
class PositionReader(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val fixes = mutableMapOf<String, Fix>()
    private var listener: LocationListener? = null

    fun read(access: Access, nowMs: Long): Position {
        val enabled = manager?.isLocationEnabled == true
        if (!enabled || access != Access.PRECISE) {
            stop()
            return Position(access, enabled)
        }
        if (listener == null) subscribe()

        // Network and GPS may report at the same time. Prefer the best fresh fix.
        val latest = fixes.values.filter { nowMs - it.timeMs in 0..Fix.MAX_AGE_MS }
            .minByOrNull { it.accuracyMeters }
        return Position(access, enabled, latest, unavailable = listener == null)
    }

    private fun subscribe() {
        val service = manager ?: return
        if (context.checkSelfPermission(ACCESS_FINE_LOCATION) != PERMISSION_GRANTED) return
        val callbacks = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (listener === this) accept(location)
            }

            override fun onProviderDisabled(provider: String) {
                if (listener === this) stop()
            }

            override fun onProviderEnabled(provider: String) = Unit

            @Deprecated("Compatibility with Android 9")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        val providers = buildList {
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
        }
        for (provider in providers) {
            try {
                if (!service.isProviderEnabled(provider)) continue
                service.requestLocationUpdates(provider, 2_000L, 0f, callbacks, Looper.getMainLooper())
                listener = callbacks
                service.getLastKnownLocation(provider)?.let(::accept)
            } catch (_: IllegalArgumentException) {
                // A provider may disappear between querying it and subscribing.
                continue
            } catch (_: SecurityException) {
                stop()
                return
            }
        }
    }

    private fun accept(location: Location) {
        val provider = location.provider ?: return
        val time = location.elapsedRealtimeNanos / 1_000_000L
        if (!location.hasAccuracy() || !location.accuracy.isFinite() || location.accuracy <= 0) return
        if (time >= (fixes[provider]?.timeMs ?: 0)) fixes[provider] = Fix(location.accuracy, time)
    }

    fun stop() {
        listener?.let { manager?.removeUpdates(it) }
        listener = null
        fixes.clear()
    }
}
