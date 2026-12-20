package dev.ehab.umbra

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ehab.umbra.device.DeviceSensors
import dev.ehab.umbra.device.PositionReader
import dev.ehab.umbra.domain.Access
import dev.ehab.umbra.domain.KeySequence
import dev.ehab.umbra.domain.Signals
import dev.ehab.umbra.domain.VolumeKey
import java.time.LocalTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LockState(
    val signals: Signals = Signals(keys = KeySequence.random()),
    val attempted: Boolean = false,
    val unlocked: Boolean = false,
)

class LockViewModel(app: Application) : AndroidViewModel(app) {
    private val sensors = DeviceSensors(app)
    private val location = PositionReader(app)
    private val mutableState = MutableStateFlow(LockState())
    val state = mutableState.asStateFlow()

    private var sampling: Job? = null
    private var access = Access.UNASKED
    private var battery: Int? = null

    fun resume(permission: Access) {
        access = permission
        if (sampling != null || state.value.unlocked) return
        sensors.start()
        sampling = viewModelScope.launch {
            var ticks = 0
            while (isActive) {
                if (ticks++ % 5 == 0) battery = sensors.batteryPercent()
                refresh()
                delay(200)
            }
        }
    }

    fun pause() {
        sampling?.cancel()
        sampling = null
        location.stop()
        sensors.stop()
    }

    fun reset() {
        pause()
        mutableState.value = LockState()
    }

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        val previous = state.value
        val signals = previous.signals.copy(
            position = location.read(access, now),
            missing = sensors.missing,
            shadow = sensors.shadow,
            level = sensors.level(now),
            lux = sensors.lux,
            hour = LocalTime.now().hour,
            battery = battery,
            nowMs = now,
        )
        mutableState.value = previous.copy(signals = signals)
    }

    fun updateAccess(permission: Access) {
        access = permission
        if (sampling != null) refresh()
    }

    fun codeChanged(value: String) {
        if (value.length > 5 || value.any { it !in '0'..'9' }) return
        val previous = state.value
        mutableState.value = previous.copy(signals = previous.signals.copy(code = value), attempted = false)
    }

    fun volume(key: VolumeKey): Boolean {
        val now = SystemClock.elapsedRealtime()
        val previous = state.value
        val signals = previous.signals
        if (sampling == null || signals.keys.ready(now)) return false
        val next = signals.keys.press(key, now)
        mutableState.value = previous.copy(signals = signals.copy(keys = next, nowMs = now))
        return true
    }

    fun submit(permission: Access) {
        if (sampling == null) return
        // Re-read volatile inputs at the moment of admission, even between UI ticks.
        access = permission
        battery = sensors.batteryPercent()
        refresh()
        if (state.value.signals.canUnlock) {
            pause()
            mutableState.value = LockState(unlocked = true)
        } else {
            mutableState.value = state.value.copy(attempted = true)
        }
    }

    override fun onCleared() = pause()
}
