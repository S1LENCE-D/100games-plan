package com.playbox.app.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.playbox.app.AppContainer
import com.playbox.app.ui.screens.diagnostics.DiagnosticsRouteScreen
import com.playbox.app.ui.screens.donation.DonationRouteScreen
import com.playbox.app.ui.screens.gamedetail.GameDetailRouteScreen
import com.playbox.app.ui.screens.home.HomeRouteScreen
import com.playbox.app.ui.screens.nearby.NearbyRouteScreen
import com.playbox.app.ui.screens.settings.SettingsRouteScreen
import com.playbox.app.games.GameHostScreen
import com.playbox.app.ui.components.AppTopBarHeight
import com.playbox.app.ui.screens.settings.BackgroundImageStore
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.theme.LocalAppDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Bitmap

@Composable
fun HundredGamesApp(
    container: AppContainer,
    backgroundImagePath: String = "",
) {
    val navController = rememberNavController()
    var backdrop by remember(backgroundImagePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(backgroundImagePath) {
        backdrop = if (backgroundImagePath.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { BackgroundImageStore.decodeFile(backgroundImagePath) }
        }
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
    ) {
        AppBackdrop(bitmap = backdrop)
        backdrop?.let { image ->
            TopBarBlur(
                bitmap = image,
                rootWidth = maxWidth,
                rootHeight = maxHeight,
            )
        }
        HundredGamesNavHost(
            container = container,
            navController = navController,
        )
    }
}

@Composable
private fun AppBackdrop(bitmap: Bitmap?) {
    bitmap?.let { image ->
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
        )
        val scrimAlpha = if (LocalAppDarkTheme.current) 0.56f else 0.74f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha)),
        )
    }
}

/**
 * 顶栏毛玻璃：在根层绘制一份全屏背景的模糊副本，只露出顶栏区域。
 * 顶栏本身保持透明；模糊层位于 NavHost 下方，因此不会模糊标题和按钮。
 */
@Composable
private fun TopBarBlur(
    bitmap: Bitmap,
    rootWidth: Dp,
    rootHeight: Dp,
) {
    val statusBarHeight = with(LocalDensity.current) {
        WindowInsets.statusBars.getTop(this).toDp()
    }
    val regionHeight = statusBarHeight + AppTopBarHeight
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(regionHeight)
            .clipToBounds(),
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .requiredSize(rootWidth, rootHeight)
                .blur(
                    radius = 24.dp,
                    edgeTreatment = BlurredEdgeTreatment.Unbounded,
                ),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
        )
        val scrimAlpha = if (LocalAppDarkTheme.current) 0.46f else 0.34f
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = scrimAlpha)),
        )
    }
}

@Composable
private fun HundredGamesNavHost(
    container: AppContainer,
    navController: NavHostController,
) {
    val navigateBackOrHome: () -> Unit = {
        if (!navController.popBackStack()) {
            navController.navigate(HomeRoute) {
                launchSingleTop = true
            }
        }
    }

    val navigateToLobby: () -> Unit = {
        if (!navController.popBackStack(HomeRoute, inclusive = false)) {
            navController.navigate(HomeRoute) {
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
            slideInHorizontally(
                animationSpec = tween(
                    durationMillis = AppMotion.NAV,
                    easing = AppMotion.standardEasing,
                ),
                initialOffsetX = { fullWidth -> fullWidth / 10 },
            ) + fadeIn(animationSpec = tween(
                    durationMillis = AppMotion.NAV,
                    easing = AppMotion.standardEasing,
                ))
        },
        exitTransition = {
            slideOutHorizontally(
                animationSpec = tween(
                    durationMillis = AppMotion.NAV,
                    easing = AppMotion.standardEasing,
                ),
                targetOffsetX = { fullWidth -> -fullWidth / 14 },
            ) + fadeOut(animationSpec = tween(
                    durationMillis = AppMotion.NAV,
                    easing = AppMotion.standardEasing,
                ))
        },
        popEnterTransition = {
            slideInHorizontally(
                animationSpec = tween(
                    durationMillis = AppMotion.NAV,
                    easing = AppMotion.standardEasing,
                ),
                initialOffsetX = { fullWidth -> -fullWidth / 5 },
            ) + fadeIn(animationSpec = tween(
                    durationMillis = AppMotion.NAV,
                    easing = AppMotion.standardEasing,
                ))
        },
        popExitTransition = {
            slideOutHorizontally(
                animationSpec = tween(
                    durationMillis = AppMotion.NAV,
                    easing = AppMotion.standardEasing,
                ),
                targetOffsetX = { fullWidth -> fullWidth / 8 },
            ) + fadeOut(animationSpec = tween(
                    durationMillis = AppMotion.NAV,
                    easing = AppMotion.standardEasing,
                ))
        },
    ) {
        composable<HomeRoute> {
            HomeRouteScreen(
                container = container,
                onOpenSettings = {
                    navController.navigate(SettingsRoute) {
                        launchSingleTop = true
                    }
                },
                onOpenGame = { gameId ->
                    navController.navigate(GameDetailRoute(gameId = gameId.slug)) {
                        launchSingleTop = true
                    }
                },
                onOpenNearby = {
                    navController.navigate(NearbyRoute) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<NearbyRoute> {
            NearbyRouteScreen(
                container = container,
                onBack = navigateBackOrHome,
            )
        }

        composable<SettingsRoute> {
            SettingsRouteScreen(
                container = container,
                onBack = navigateBackOrHome,
                onOpenDiagnostics = {
                    navController.navigate(DiagnosticsRoute) {
                        launchSingleTop = true
                    }
                },
                onOpenDonation = {
                    navController.navigate(DonationRoute) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<DonationRoute> {
            DonationRouteScreen(onBack = navigateBackOrHome)
        }

        composable<DiagnosticsRoute> {
            DiagnosticsRouteScreen(onBack = navigateBackOrHome)
        }

        composable<GameDetailRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<GameDetailRoute>()
            GameDetailRouteScreen(
                container = container,
                gameSlug = route.gameId,
                onBack = navigateBackOrHome,
                onStartGame = { gameId ->
                    navController.navigate(GameRoute(gameId = gameId.slug)) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<GameRoute>(
            enterTransition = { fadeIn(animationSpec = tween(AppMotion.FAST)) },
            exitTransition = { fadeOut(animationSpec = tween(AppMotion.INSTANT)) },
            popEnterTransition = {
                fadeIn(animationSpec = tween(AppMotion.SCREEN_FADE)) +
                    scaleIn(
                        animationSpec = tween(AppMotion.NAV, easing = AppMotion.standardEasing),
                        initialScale = 0.96f,
                    )
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(AppMotion.ENTER)) +
                    scaleOut(
                        animationSpec = tween(AppMotion.NORMAL, easing = AppMotion.standardEasing),
                        targetScale = 0.98f,
                    )
            },
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<GameRoute>()
            GameHostScreen(
                container = container,
                gameSlug = route.gameId,
                onExit = navigateToLobby,
                onSupport = {
                    navigateToLobby()
                    navController.navigate(DonationRoute) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}
