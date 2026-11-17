package com.willone.willdesign.navigation

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.willone.willdesign.feature.catalog.CatalogRoute
import com.willone.willdesign.feature.detail.DetailRoute
import com.willone.willdesign.feature.viewer.ViewerRoute

private object Routes {
    const val CATALOG = "catalog"
    const val DETAIL = "design/{designId}"
    const val VIEWER = "viewer/{designId}"
    fun detail(id: String) = "design/$id"
    fun viewer(id: String) = "viewer/$id"
}

private const val DURATION = 300

/** Single back stack: Catalog → Detail → Viewer (no bottom navigation in the reference). */
@Composable
fun WillDesignNavHost() {
    val nav = rememberNavController()
    val idArg = listOf(navArgument("designId") { type = NavType.StringType })

    NavHost(
        navController = nav,
        startDestination = Routes.CATALOG,
        enterTransition = { slideIntoContainer(SlideDirection.Start, tween(DURATION)) + fadeIn(tween(DURATION)) },
        exitTransition = { fadeOut(tween(DURATION / 2)) },
        popEnterTransition = { fadeIn(tween(DURATION)) },
        popExitTransition = { slideOutOfContainer(SlideDirection.End, tween(DURATION)) + fadeOut(tween(DURATION)) },
    ) {
        composable(Routes.CATALOG) {
            CatalogRoute(
                onOpenDetail = { nav.navigate(Routes.detail(it)) { launchSingleTop = true } },
                onOpenViewer = { nav.navigate(Routes.viewer(it)) { launchSingleTop = true } },
            )
        }
        composable(
            Routes.DETAIL,
            arguments = idArg,
            // Opened from the "Download Complete" notification.
            deepLinks = listOf(navDeepLink { uriPattern = "willdesign://design/{designId}" }),
        ) {
            DetailRoute(
                onBack = { if (!nav.popBackStack()) nav.navigate(Routes.CATALOG) },
                onViewIn3D = { nav.navigate(Routes.viewer(it)) { launchSingleTop = true } },
            )
        }
        composable(
            Routes.VIEWER,
            arguments = idArg,
            enterTransition = { fadeIn(tween(DURATION)) },
            popExitTransition = { fadeOut(tween(DURATION)) },
        ) {
            ViewerRoute(
                onBack = { nav.popBackStack() },
                onOpenDetail = { id ->
                    nav.navigate(Routes.detail(id)) { popUpTo(Routes.VIEWER) { inclusive = true } }
                },
            )
        }
    }
}
