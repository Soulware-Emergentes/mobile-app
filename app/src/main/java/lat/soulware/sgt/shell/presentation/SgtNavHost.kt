package lat.soulware.sgt.shell.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import lat.soulware.sgt.identity.presentation.SignInNotice
import lat.soulware.sgt.identity.presentation.SignInScreen
import lat.soulware.sgt.identity.presentation.SplashScreen
import lat.soulware.sgt.plots.presentation.register.RegisterPlotScreen
import lat.soulware.sgt.shared.presentation.appContainer
import kotlinx.serialization.Serializable

@Serializable
private data object SplashRoute

/** @property notice why the person is asked to sign in, if anything happened first */
@Serializable
private data class SignInRoute(val notice: SignInNotice? = null)

@Serializable
private data object HomeRoute

@Serializable
private data object RegisterPlotRoute

/** The app's screens, and how one leads to the next. */
@Composable
fun SgtNavHost(navController: NavHostController = rememberNavController()) {
    val container = appContainer()

    // Wherever the person is, once the backend says the session ended, they sign in again.
    LaunchedEffect(navController) {
        container.sessionEvents.sessionEnded.collect {
            container.identity.forget()
            container.recentRegistrations.clear()
            navController.signIn(SignInNotice.SESSION_ENDED)
        }
    }

    NavHost(navController, startDestination = SplashRoute) {
        composable<SplashRoute> {
            SplashScreen(
                onSignedIn = { navController.home() },
                onSignedOut = { navController.signIn(null) },
            )
        }
        composable<SignInRoute> { entry ->
            SignInScreen(notice = entry.toRoute<SignInRoute>().notice, onSignedIn = { navController.home() })
        }
        composable<HomeRoute> {
            HomeScreen(
                onRegisterPlot = { navController.navigate(RegisterPlotRoute) },
                onSignedOut = { navController.signIn(SignInNotice.SIGNED_OUT) },
            )
        }
        composable<RegisterPlotRoute> {
            RegisterPlotScreen(onExit = { navController.popBackStack(HomeRoute, inclusive = false) })
        }
    }
}

private fun NavHostController.home() = navigate(HomeRoute) {
    popUpTo(graph.id) { inclusive = true }
}

private fun NavHostController.signIn(notice: SignInNotice?) = navigate(SignInRoute(notice)) {
    popUpTo(graph.id) { inclusive = true }
}
