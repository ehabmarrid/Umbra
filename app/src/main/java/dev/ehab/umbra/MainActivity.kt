package dev.ehab.umbra

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ehab.umbra.device.LocationPermission
import dev.ehab.umbra.domain.VolumeKey
import dev.ehab.umbra.ui.UmbraApp

class MainActivity : ComponentActivity() {
    private val model by viewModels<LockViewModel>()
    private val permission by lazy { LocationPermission(this) }
    private val held = mutableSetOf<Int>()
    private val requestLocation = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result.isNotEmpty()) permission.onResult()
        model.updateAccess(permission.read())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            UmbraApp(
                state = model.state.collectAsStateWithLifecycle().value,
                onCodeChange = model::codeChanged,
                onSubmit = { model.submit(permission.read()) },
                onLock = {
                    model.reset()
                    model.resume(permission.read())
                },
                onCheck = { model.updateAccess(permission.read()) },
                onRequest = { requestLocation.launch(permission.prepareRequest()) },
                onAppSettings = {
                    openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
                },
                onLocationSettings = { openSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        permission.onResume()
        model.resume(permission.read())
    }

    override fun onPause() {
        held.clear()
        model.pause()
        super.onPause()
    }

    override fun onStop() {
        model.reset()
        super.onStop()
    }

    // Consume a complete press, including repeats and key-up, only while solving the sequence.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val key = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> VolumeKey.UP
            KeyEvent.KEYCODE_VOLUME_DOWN -> VolumeKey.DOWN
            else -> return super.onKeyDown(keyCode, event)
        }
        if (event.repeatCount == 0 && model.volume(key)) held += keyCode
        return keyCode in held || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        held.remove(keyCode) || super.onKeyUp(keyCode, event)

    private fun openSettings(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_settings, Toast.LENGTH_LONG).show()
        }
    }
}
