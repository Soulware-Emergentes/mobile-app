package lat.soulware.sgt.shared.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import lat.soulware.sgt.AppContainer
import lat.soulware.sgt.SgtApplication

/** The composition root, from any screen. */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as SgtApplication).container

/**
 * A screen's view model, built from the composition root's application services, so a screen
 * never reaches an adapter.
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(factory = viewModelFactory { initializer { create(container) } })
}
