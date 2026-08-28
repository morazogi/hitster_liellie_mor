package com.hitstar.lielliemor.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hitstar.lielliemor.ui.game.GameScreen
import com.hitstar.lielliemor.ui.scan.ScanScreen

/**
 * Root Navigation host for the Hitstar Liellie & Mor application.
 *
 * Defines two destinations:
 * - [Screen.Scan] — entry point, full-screen QR scanner.
 * - [Screen.Game] — blind-mode game screen, receives `songId` as a nav argument.
 *
 * ## Navigation flow
 * ```
 * ScanScreen ──(songId scanned)──► GameScreen(songId)
 *                ◄──(Re-scan tapped)──────────────────
 * ```
 *
 * The NavController uses a single back-stack. Navigating from Game → Scan uses
 * `popBackStack()` to return to the existing Scan destination rather than pushing
 * a new instance, preserving the camera lifecycle.
 *
 * @param modifier      Applied to the [NavHost].
 * @param navController Defaults to a remembered [NavHostController]. Can be overridden
 *                      in tests to observe navigation state.
 */
@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController    = navController,
        startDestination = Screen.Scan.route,
        modifier         = modifier,
    ) {
        // ── Scan Screen ───────────────────────────────────────────────────────
        composable(route = Screen.Scan.route) {
            ScanScreen(
                onNavigateToGame = { songId ->
                    navController.navigate(Screen.Game.routeFor(songId))
                },
            )
        }

        // ── Game Screen ───────────────────────────────────────────────────────
        composable(
            route     = Screen.Game.route,
            arguments = listOf(
                navArgument(Screen.Game.SONG_ID_ARG) {
                    type = NavType.StringType
                    nullable = false
                },
            ),
        ) {
            GameScreen(
                onReScan = {
                    // Pop back to the Scan screen (reuse existing back-stack entry)
                    navController.popBackStack()
                },
            )
        }
    }
}
