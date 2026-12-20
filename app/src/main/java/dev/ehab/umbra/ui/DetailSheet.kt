package dev.ehab.umbra.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ehab.umbra.R
import dev.ehab.umbra.domain.Access
import dev.ehab.umbra.domain.Fix
import dev.ehab.umbra.domain.Position
import dev.ehab.umbra.domain.Signals

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailSheet(
    item: Detail,
    signals: Signals,
    onDismiss: () -> Unit,
    onCheck: () -> Unit,
    onRequest: () -> Unit,
    onAppSettings: () -> Unit,
    onLocationSettings: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Panel,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(item.icon), null, tint = Gold)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(item.title), Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 21.sp)
                IconButton(onClick = onDismiss) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                }
            }
            when {
                item.sensor in signals.missing -> Text(stringResource(R.string.missing_details))
                item == Detail.LOCATION -> LocationControls(
                    signals.position, onCheck, onRequest, onAppSettings, onLocationSettings, onDismiss,
                )
                item == Detail.GUIDE -> {
                    Text(stringResource(R.string.guide_intro))
                    Text(stringResource(R.string.code), color = Gold, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.code_details))
                    Text(stringResource(R.string.guide_time), color = Muted)
                }
                else -> {
                    Text(when (item) {
                        Detail.LIGHT -> stringResource(R.string.light_details, Signals.MAX_LUX)
                        Detail.SHADOW -> stringResource(R.string.shadow_details)
                        Detail.KEYS -> stringResource(R.string.keys_details)
                        Detail.LEVEL -> stringResource(R.string.level_details)
                        else -> error("Missing explanation")
                    })
                    if (item == Detail.KEYS || item == Detail.SHADOW) {
                        Text(stringResource(R.string.guide_time), color = Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationControls(
    position: Position,
    onCheck: () -> Unit,
    onRequest: () -> Unit,
    onAppSettings: () -> Unit,
    onLocationSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var checked by remember(position.access) { mutableStateOf(false) }
    val (label, action) = when (position.access) {
        Access.UNASKED -> R.string.allow to onRequest
        Access.DENIED -> R.string.ask_again to onRequest
        Access.APPROXIMATE -> R.string.request_precision to onRequest
        Access.SETTINGS, Access.APPROXIMATE_SETTINGS -> R.string.app_settings to onAppSettings
        Access.PRECISE -> if (position.enabled) R.string.close to onDismiss
            else R.string.location_services to onLocationSettings
    }
    val explanation = when (position.access) {
        Access.UNASKED -> stringResource(R.string.location_intro)
        Access.DENIED -> stringResource(R.string.location_explain, Fix.MAX_METERS)
        Access.APPROXIMATE -> stringResource(R.string.precision_intro, Fix.MAX_METERS)
        Access.APPROXIMATE_SETTINGS -> stringResource(R.string.location_upgrade)
        Access.SETTINGS -> stringResource(R.string.location_manual)
        Access.PRECISE -> if (position.enabled) {
            stringResource(R.string.location_details, Fix.MAX_AGE_MS / 1000, Fix.MAX_METERS)
        } else stringResource(R.string.location_disabled)
    }
    Text(
        if (position.access == Access.UNASKED) stringResource(R.string.before_request) else locationHint(position),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = Gold, fontWeight = FontWeight.Medium,
    )
    Text(explanation)
    Button(
        onClick = action, shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
    ) { Text(stringResource(label)) }
    OutlinedButton(
        onClick = { onCheck(); checked = true }, shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
    ) { Text(stringResource(if (checked) R.string.check_done else R.string.check_permission)) }
}
