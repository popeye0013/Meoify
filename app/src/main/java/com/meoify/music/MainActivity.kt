package com.meoify.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.meoify.music.data.backup.BackupScheduler
import com.meoify.music.data.local.SplashPreferences
import com.meoify.music.ui.MeoifyApp

class MainActivity : ComponentActivity() {

    /** music.youtube.com link that opened the app, consumed by the UI once. */
    private var pendingLink by mutableStateOf<String?>(null)

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system draws the splash before DataStore is ready, so pick the
        // starting theme from the synchronous mirror of the dynamic-color flag.
        val dynamicSplash = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SplashPreferences.isDynamicColorEnabled(this)
        setTheme(SplashPreferences.splashTheme(dynamicSplash))
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyHighRefreshRate(true)
        // Android 12+ keeps the splash theme per app; persist it so the next
        // launch uses the same (dynamic or brand) colors.
        SplashPreferences.syncPlatformSplashTheme(this, dynamicSplash)
        pendingLink = intent?.dataString

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val app = application as MeoifyApplication
            val settings by app.container.settings.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.highRefreshRate) {
                applyHighRefreshRate(settings.highRefreshRate)
            }
            Surface(modifier = Modifier.fillMaxSize()) {
                MeoifyApp(
                    container = app.container,
                    initialLink = pendingLink,
                    onLinkConsumed = { pendingLink = null },
                )
            }
        }
    }

    /** Requests the display's fastest compatible mode (e.g. 120Hz+), or restores the default. */
    private fun applyHighRefreshRate(enabled: Boolean) {
        if (!enabled) {
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = 0
                preferredRefreshRate = 0f
            }
            return
        }
        val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
        val current = runCatching { activeDisplay?.mode }.getOrNull()
        val modes = activeDisplay?.supportedModes.orEmpty()
        val bestMode = modes
            .filter { mode ->
                current == null ||
                        (mode.physicalWidth == current.physicalWidth &&
                                mode.physicalHeight == current.physicalHeight)
            }
            .maxByOrNull { it.refreshRate }
            ?: modes.maxByOrNull { it.refreshRate }
        window.attributes = window.attributes.apply {
            if (bestMode != null) {
                preferredDisplayModeId = bestMode.modeId
                preferredRefreshRate = bestMode.refreshRate
            } else {
                preferredRefreshRate = 120f
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as MeoifyApplication
        applyHighRefreshRate(app.container.settings.settings.value.highRefreshRate)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingLink = intent.dataString
    }

    override fun onStart() {
        super.onStart()
        val app = application as MeoifyApplication
        app.container.inForeground = true
        // The controller was released in onStop so a paused service could shut
        // down; reconnect if playback kept running in the background.
        app.container.player.onAppForegrounded()
        lifecycleScope.launch(Dispatchers.IO) {
            BackupScheduler.runAutoBackupIfDue(app)
        }
    }

    override fun onStop() {
        val app = application as MeoifyApplication
        app.container.inForeground = false
        // A paused player must not keep a background service (and its
        // "active app" chip) alive once Meoify leaves the screen.
        app.container.player.onAppBackgrounded()
        super.onStop()
    }
}
