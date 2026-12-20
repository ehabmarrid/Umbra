package dev.ehab.umbra.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ehab.umbra.LockState
import dev.ehab.umbra.R
import dev.ehab.umbra.domain.Gate
import dev.ehab.umbra.domain.Signals

internal val Night = Color(0xFF0C101B)
internal val Panel = Color(0xFF161D2B)
internal val Gold = Color(0xFFFFCA85)
internal val Paper = Color(0xFFF5F6FA)
internal val Muted = Color(0xFFACB6CA)
internal val Mint = Color(0xFF79DFC3)
internal val Line = Color(0xFF293142)
private val Colors = darkColorScheme(
    primary = Gold, onPrimary = Night, background = Night, onBackground = Paper,
    surface = Panel, onSurface = Paper, onSurfaceVariant = Muted, outline = Line,
)

@Composable
fun UmbraApp(
    state: LockState,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onLock: () -> Unit,
    onCheck: () -> Unit,
    onRequest: () -> Unit,
    onAppSettings: () -> Unit,
    onLocationSettings: () -> Unit,
) {
    MaterialTheme(colorScheme = Colors) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            var detail by remember { mutableStateOf<Detail?>(null) }
            val focus = LocalFocusManager.current
            Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
                if (state.unlocked) {
                    BackHandler(onBack = onLock)
                    Observatory(onLock)
                } else {
                    LockScreen(
                        state = state,
                        onCodeChange = onCodeChange,
                        onSubmit = { focus.clearFocus(); onSubmit() },
                        onDetail = { focus.clearFocus(); detail = it },
                    )
                }
            }
            detail?.let { selected ->
                DetailSheet(
                    selected, state.signals,
                    onDismiss = { detail = null },
                    onCheck = onCheck,
                    onRequest = onRequest,
                    onAppSettings = onAppSettings,
                    onLocationSettings = onLocationSettings,
                )
            }
        }
    }
}

@Composable
private fun LockScreen(
    state: LockState,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDetail: (Detail) -> Unit,
) {
    val signals = state.signals
    Column(
        Modifier.widthIn(max = 540.dp).fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding(),
    ) {
        Sky { onDetail(Detail.GUIDE) }
        Column(Modifier.padding(horizontal = 24.dp)) {
            Progress(signals.passed.size)
            Spacer(Modifier.height(10.dp))
            SignalList(signals, onDetail)
            Spacer(Modifier.height(20.dp))
            CodeField(signals, onCodeChange, onSubmit)
            if (state.attempted && !signals.canUnlock) {
                Text(
                    stringResource(if (Gate.CODE in signals.passed) R.string.incomplete else R.string.wrong),
                    modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error, fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton(R.string.unlock, R.drawable.ic_unlock, onSubmit)
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun Sky(onHelp: (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().aspectRatio(1.87f)) {
        Image(
            painterResource(R.drawable.valley), null, Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Night.copy(alpha = 0.35f), 0.35f to Color.Transparent,
            0.78f to Color.Transparent, 1f to Night,
        )))
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.eclipse), null, Modifier.size(38.dp))
            Text("UMBRA", color = Paper, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 4.sp)
            Spacer(Modifier.weight(1f))
            if (onHelp != null) {
                IconButton(onClick = onHelp) {
                    Icon(painterResource(R.drawable.ic_help), stringResource(R.string.guide_title), tint = Paper)
                }
            }
        }
    }
}

@Composable
private fun Progress(count: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.title), Modifier.weight(1f), fontSize = 28.sp,
            lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp,
        )
        Text(
            stringResource(R.string.count, count, Gate.entries.size), color = Gold,
            fontWeight = FontWeight.Medium, fontSize = 13.sp,
        )
    }
    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(Gate.entries.size) { index ->
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                .background(if (index < count) Gold else Line))
        }
    }
}

@Composable
private fun CodeField(signals: Signals, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.code), Modifier.weight(1f), fontWeight = FontWeight.Medium)
        Text(
            signals.battery?.let { stringResource(R.string.battery, it) } ?: stringResource(R.string.battery_missing),
            fontSize = 13.sp, color = Muted,
        )
    }
    Spacer(Modifier.height(9.dp))
    OutlinedTextField(
        value = signals.code,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = TextStyle(fontSize = 20.sp, letterSpacing = 4.sp, textDirection = TextDirection.Ltr),
        shape = RoundedCornerShape(15.dp),
        placeholder = { Text(stringResource(R.string.code_hint), fontSize = 15.sp, color = Muted) },
        leadingIcon = {
            val match = Gate.CODE in signals.passed
            Icon(
                painterResource(if (match) R.drawable.ic_check else R.drawable.ic_lock),
                stringResource(if (match) R.string.ready else R.string.code),
                tint = if (match) Mint else Muted, modifier = Modifier.size(21.dp),
            )
        },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    painterResource(if (visible) R.drawable.ic_hidden else R.drawable.ic_shadow),
                    stringResource(if (visible) R.string.hide else R.string.show), tint = Muted,
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color(0xFF384256),
            unfocusedContainerColor = Panel, focusedContainerColor = Panel,
        ),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
    )
}

@Composable
private fun PrimaryButton(label: Int, icon: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(21.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(label), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Observatory(onLock: () -> Unit) {
    Column(
        Modifier.widthIn(max = 540.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Sky()
        Spacer(Modifier.height(56.dp))
        Box(
            Modifier.size(84.dp).background(Mint.copy(alpha = 0.12f), RoundedCornerShape(42.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_unlock), null, Modifier.size(38.dp), tint = Mint) }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.success), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.success_caption), color = Muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(46.dp))
            PrimaryButton(R.string.lock_again, R.drawable.ic_lock, onLock)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.session), color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}
