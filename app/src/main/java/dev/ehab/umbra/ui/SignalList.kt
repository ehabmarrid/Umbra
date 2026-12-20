package dev.ehab.umbra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ehab.umbra.R
import dev.ehab.umbra.domain.*
import kotlin.math.ceil

internal enum class Detail(val title: Int, val icon: Int, val gate: Gate?, val sensor: SensorKind? = null) {
    LOCATION(R.string.location, R.drawable.ic_location, Gate.LOCATION),
    LIGHT(R.string.light, R.drawable.ic_moon, Gate.LIGHT, SensorKind.LIGHT),
    SHADOW(R.string.shadow, R.drawable.ic_shadow, Gate.SHADOW, SensorKind.PROXIMITY),
    KEYS(R.string.keys, R.drawable.ic_wave, Gate.KEYS),
    LEVEL(R.string.level, R.drawable.ic_level, Gate.LEVEL, SensorKind.ACCELEROMETER),
    GUIDE(R.string.guide_title, R.drawable.ic_help, null),
}

@Composable
internal fun SignalList(signals: Signals, onDetail: (Detail) -> Unit) {
    for (item in Detail.entries) {
        if (item.gate == null) continue
        val ready = item.gate in signals.passed
        val description = stringResource(if (ready) R.string.ready else R.string.pending)
        if (item != Detail.LOCATION) HorizontalDivider(Modifier.padding(start = 52.dp), color = Line)
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { onDetail(item) }
                .semantics { stateDescription = description }
                .heightIn(min = 65.dp).padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(39.dp).background(Panel, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(item.icon), null, Modifier.size(22.dp), tint = if (ready) Mint else Gold)
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(item.title), fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
                Text(
                    signalHint(item, signals), fontSize = 13.sp, lineHeight = 19.sp,
                    color = if (item == Detail.LOCATION && !ready) Gold else Muted,
                )
            }
            Spacer(Modifier.width(6.dp))
            if (item == Detail.KEYS && !ready) Arrows(signals)
            else if (ready) {
                Box(Modifier.size(22.dp).background(Mint, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(15.dp), tint = Night)
                }
            } else if (item == Detail.LOCATION) {
                Icon(painterResource(R.drawable.ic_next), null, Modifier.size(22.dp), tint = Gold)
            } else {
                Box(Modifier.size(21.dp).border(1.5.dp, Muted.copy(alpha = 0.55f), CircleShape))
            }
        }
    }
}

@Composable
private fun Arrows(signals: Signals) {
    // The physical sequence is always read left-to-right, including in Hebrew.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            signals.keys.pattern.forEachIndexed { index, key ->
                val up = key == VolumeKey.UP
                val done = index < signals.keys.progress(signals.nowMs)
                Box(
                    Modifier.size(25.dp).background(if (done) Mint else Line, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(if (up) R.drawable.ic_up else R.drawable.ic_down),
                        stringResource(if (up) R.string.up else R.string.down),
                        Modifier.size(16.dp), tint = if (done) Night else Paper,
                    )
                }
            }
        }
    }
}

@Composable
internal fun locationHint(position: Position): String {
    val fix = position.fix
    return when (position.access) {
        Access.UNASKED -> stringResource(R.string.location_hint)
        Access.DENIED -> stringResource(R.string.location_retry)
        Access.SETTINGS -> stringResource(R.string.location_settings)
        Access.APPROXIMATE, Access.APPROXIMATE_SETTINGS -> stringResource(R.string.location_approximate)
        Access.PRECISE -> when {
            !position.enabled -> stringResource(R.string.location_off)
            position.unavailable -> stringResource(R.string.location_missing)
            fix == null -> stringResource(R.string.location_wait)
            fix.accuracyMeters > Fix.MAX_METERS -> stringResource(
                R.string.location_weak, ceil(fix.accuracyMeters).toInt(), Fix.MAX_METERS,
            )
            else -> stringResource(R.string.location_fix, ceil(fix.accuracyMeters).toInt())
        }
    }
}

@Composable
private fun signalHint(item: Detail, signals: Signals): String = with(signals) {
    if (item.sensor in missing) return stringResource(R.string.missing)
    return when (item) {
        Detail.LOCATION -> locationHint(position)
        Detail.LIGHT -> lux?.let { stringResource(R.string.light_live, ceil(it).toInt(), Signals.MAX_LUX) }
            ?: stringResource(R.string.light_hint, Signals.MAX_LUX)
        Detail.SHADOW -> when {
            shadow.ready(nowMs) -> remaining(shadow.completedMs, nowMs)
            shadow.covered != true -> stringResource(R.string.shadow_hint)
            shadow.startMs == null || nowMs - shadow.startMs > 3_000L -> stringResource(R.string.shadow_clear)
            else -> stringResource(R.string.shadow_covered)
        }
        Detail.KEYS -> if (keys.ready(nowMs)) remaining(keys.completedMs, nowMs) else stringResource(R.string.keys_hint)
        Detail.LEVEL -> stringResource(when (level) {
            Level.STEADY -> R.string.level_ready
            Level.SETTLING -> R.string.level_wait
            else -> R.string.level_hint
        })
        Detail.GUIDE -> error("The guide is not a signal")
    }
}

@Composable
private fun remaining(completedMs: Long?, now: Long): String {
    val left = GESTURE_LIFETIME_MS - (now - requireNotNull(completedMs))
    return stringResource(R.string.remaining, (left + 999) / 1_000)
}
