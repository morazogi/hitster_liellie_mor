package com.hitstar.lielliemor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.hitstar.lielliemor.ui.navigation.AppNavigation
import com.hitstar.lielliemor.ui.theme.HitstarTheme

/**
 * Single Activity host for the Hitstar Liellie & Mor app.
 *
 * ## Responsibilities
 * 1. Sets up edge-to-edge display.
 * 2. Applies [HitstarTheme] as the root Material 3 dark theme.
 * 3. Hosts the [AppNavigation] NavHost (Scan → Game flow).
 * 4. Manages the [SpotifyRemoteController] connection lifecycle:
 *    - [onStart]: `connect(this)` — establishes Spotify IPC binding, shows auth if needed.
 *    - [onStop]: `disconnect()` — releases IPC binding when the app goes to background.
 *    - [onDestroy]: `release()` — cancels the coroutine scope permanently (only on finish).
 *
 * ## Why lifecycle here?
 * [SpotifyRemoteController.connect] requires an Activity context for the Spotify auth overlay.
 * Binding in [onStart] / [onStop] mirrors the Activity lifecycle exactly, reconnecting
 * automatically when the user returns from the Spotify auth screen.
 */
class MainActivity : ComponentActivity() {

    /** App-scoped controller sourced from [HitstarApp] singleton. */
    private val spotifyController by lazy {
        (application as HitstarApp).spotifyController
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HitstarTheme {
                AppNavigation()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Initiate Spotify App Remote IPC binding.
        // If the user hasn't authorized the app yet, Spotify will show an auth overlay.
        spotifyController.connect(this)
    }

    override fun onStop() {
        super.onStop()
        // Release the Spotify IPC binding when the app is backgrounded.
        // The controller will reconnect automatically in the next onStart().
        spotifyController.disconnect()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Cancel the controller's CoroutineScope only when the Activity is truly finishing.
        // On configuration changes (rotation) isFinishing = false, so release() is skipped,
        // allowing the controller to survive across rotations in the ViewModel scope.
        if (isFinishing) {
            spotifyController.release()
        }
    }
}
