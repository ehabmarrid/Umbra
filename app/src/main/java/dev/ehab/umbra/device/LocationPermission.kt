package dev.ehab.umbra.device

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Activity
import android.content.pm.PackageManager.PERMISSION_GRANTED
import androidx.core.content.edit
import dev.ehab.umbra.domain.Access

class LocationPermission(private val activity: Activity) {
    private val history = activity.getSharedPreferences("permission_ui", Activity.MODE_PRIVATE)
    private var upgrading = false

    fun read(): Access = when {
        granted(ACCESS_FINE_LOCATION) -> Access.PRECISE
        granted(ACCESS_COARSE_LOCATION) && history.getBoolean(UPGRADE_DECLINED, false) ->
            Access.APPROXIMATE_SETTINGS
        granted(ACCESS_COARSE_LOCATION) -> Access.APPROXIMATE
        activity.shouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION) -> Access.DENIED
        history.getBoolean(BLOCKED, false) -> Access.SETTINGS
        else -> Access.UNASKED
    }

    fun prepareRequest(): Array<String> {
        upgrading = granted(ACCESS_COARSE_LOCATION)
        return arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)
    }

    // shouldShowRequestPermissionRationale is also false before the first request.
    // Only mark the settings path after an actual refusal.
    fun onResult() {
        val blocked = !granted(ACCESS_COARSE_LOCATION) && !granted(ACCESS_FINE_LOCATION) &&
            !activity.shouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION)
        history.edit {
            putBoolean(BLOCKED, blocked)
            putBoolean(UPGRADE_DECLINED, upgrading && !granted(ACCESS_FINE_LOCATION))
        }
        upgrading = false
    }

    fun onResume() {
        if (granted(ACCESS_FINE_LOCATION) && history.contains(BLOCKED)) {
            history.edit { clear() }
        }
    }

    private fun granted(permission: String) = activity.checkSelfPermission(permission) == PERMISSION_GRANTED

    companion object {
        private const val BLOCKED = "denied_without_rationale"
        private const val UPGRADE_DECLINED = "upgrade_declined"
    }
}
