package lat.soulware.sgt.shell.presentation

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import lat.soulware.sgt.identity.presentation.SignInNotice
import lat.soulware.sgt.identity.presentation.SignInScreen
import lat.soulware.sgt.identity.presentation.SplashScreen
import lat.soulware.sgt.identity.presentation.StaffAuthEvent
import lat.soulware.sgt.identity.presentation.StaffAuthViewModel
import lat.soulware.sgt.plots.presentation.register.RegisterPlotScreen
import lat.soulware.sgt.shared.presentation.appContainer
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.delay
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
    val auth: StaffAuthViewModel = viewModel(factory = viewModelFactory {
        initializer { StaffAuthViewModel(container.staff, container.identity, createSavedStateHandle()) }
    })
    val signInState by auth.signIn.collectAsStateWithLifecycle()
    val beneficiaryAuthorization by auth.beneficiaries.collectAsStateWithLifecycle()
    val agent by container.identity.agent.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val browser = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        auth.browserResult(it.data)
    }

    // Android can restore a protected destination before the splash runs in the new process.
    LaunchedEffect(backStackEntry) {
        val destination = backStackEntry?.destination ?: return@LaunchedEffect
        if ((destination.hasRoute<HomeRoute>() || destination.hasRoute<RegisterPlotRoute>()) &&
            container.identity.agent.value == null && container.identity.resolveAgent() is Outcome.Failure
        ) {
            container.recentRegistrations.clear()
            navController.signIn(SignInNotice.SESSION_ENDED)
        }
    }

    LaunchedEffect(auth, navController) {
        auth.events.collect { event ->
            when (event) {
                is StaffAuthEvent.OpenBrowser -> try {
                    browser.launch(event.intent)
                } catch (_: ActivityNotFoundException) {
                    auth.browserUnavailable()
                }
                StaffAuthEvent.SignedIn -> navController.home()
                is StaffAuthEvent.SignedOut -> {
                    container.recentRegistrations.clear()
                    val notice = if (event.staffConfirmed) {
                        SignInNotice.SIGNED_OUT
                    } else {
                        SignInNotice.SIGN_OUT_UNCONFIRMED
                    }
                    navController.signIn(notice)
                }
            }
        }
    }

    // End an idle session too, before the next API call discovers the expired token.
    LaunchedEffect(agent, navController) {
        val active = agent ?: return@LaunchedEffect
        delay((active.sessionSecondsLeft + 1) * 1_000)
        if (container.identity.resolveAgent() == Outcome.Failure(FailureReason.SessionEnded)) {
            container.recentRegistrations.clear()
            navController.signIn(SignInNotice.SESSION_ENDED)
        }
    }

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
            SignInScreen(signInState, entry.toRoute<SignInRoute>().notice, auth::startSignIn)
        }
        composable<HomeRoute> {
            HomeScreen(
                onRegisterPlot = { navController.navigate(RegisterPlotRoute) },
                onSignOut = auth::signOut,
            )
        }
        composable<RegisterPlotRoute> {
            RegisterPlotScreen(
                authorization = beneficiaryAuthorization,
                onAuthorizeBeneficiaries = auth::authorizeBeneficiaries,
                onExit = { navController.popBackStack(HomeRoute, inclusive = false) },
            )
        }
    }
}

private fun NavHostController.home() = navigate(HomeRoute) {
    popUpTo(graph.id) { inclusive = true }
}

private fun NavHostController.signIn(notice: SignInNotice?) = navigate(SignInRoute(notice)) {
    popUpTo(graph.id) { inclusive = true }
}
