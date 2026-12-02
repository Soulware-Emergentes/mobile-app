package lat.soulware.sgt.shell.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lat.soulware.sgt.R
import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.identity.presentation.openInBrowserTab
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import lat.soulware.sgt.plots.presentation.map.PlotsMapScreen
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.appViewModel
import lat.soulware.sgt.shared.presentation.components.BrandMark
import lat.soulware.sgt.shared.presentation.components.ContourLines
import lat.soulware.sgt.shared.presentation.components.LinkButton
import lat.soulware.sgt.shared.presentation.components.Notice
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.components.SgtCard
import lat.soulware.sgt.shared.presentation.components.StatusBarIcons
import lat.soulware.sgt.shared.presentation.theme.SgtPalette
import java.util.Calendar

private enum class HomeTab { HOME, MAP }

/** The app's home: the field agent's start page, and the map of registered plots. */
@Composable
fun HomeScreen(onRegisterPlot: () -> Unit, onSignedOut: () -> Unit) {
    val context = LocalContext.current
    val viewModel = appViewModel { HomeViewModel(it.identity, it.recentRegistrations) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(HomeTab.HOME) }
    var mapFocus by rememberSaveable { mutableStateOf<String?>(null) }
    StatusBarIcons(light = tab == HomeTab.HOME)

    LaunchedEffect(state.signOut) {
        val done = state.signOut as? SignOut.Done ?: return@LaunchedEffect
        // Ends the single sign-on in staff too, so the next person on this phone signs in as themselves.
        done.endSessionUrl?.let { openInBrowserTab(context, it) }
        onSignedOut()
    }

    Scaffold(
        containerColor = SgtPalette.Gray50,
        bottomBar = {
            NavigationBar(containerColor = SgtPalette.Gray0) {
                listOf(
                    Triple(HomeTab.HOME, Icons.Outlined.Home, R.string.tab_home),
                    Triple(HomeTab.MAP, Icons.Outlined.Map, R.string.tab_map),
                ).forEach { (item, icon, label) ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(stringResource(label)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SgtPalette.Teal600,
                            selectedTextColor = SgtPalette.Teal600,
                            indicatorColor = SgtPalette.Teal50,
                            unselectedIconColor = SgtPalette.Gray500,
                            unselectedTextColor = SgtPalette.Gray500,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(bottom = padding.calculateBottomPadding())) {
            when (tab) {
                HomeTab.HOME -> HomeContent(
                    state = state,
                    onRegisterPlot = onRegisterPlot,
                    onSignOut = viewModel::signOut,
                    onOpenPlot = { plotId ->
                        mapFocus = plotId
                        tab = HomeTab.MAP
                    },
                )
                HomeTab.MAP -> PlotsMapScreen(focusPlotId = mapFocus)
            }
        }
    }
}

@Composable
private fun HomeContent(state: HomeState, onRegisterPlot: () -> Unit, onSignOut: () -> Unit, onOpenPlot: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Header(state.agent, onSignOut)
        Column(
            Modifier
                .offset(y = (-36).dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            RegisterCard(onRegisterPlot)
            if (state.registered.isNotEmpty()) {
                RecentPlots(state.registered, onOpenPlot)
            }
            Steps()
            Notice(NoticeTone.INFO, stringResource(R.string.home_connection_text), title = stringResource(R.string.home_connection_title))
        }
    }
}

@Composable
private fun Header(agent: FieldAgent?, onSignOut: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .background(SgtPalette.Navy900),
    ) {
        ContourLines(Modifier.matchParentSize())
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 60.dp, y = 30.dp)
                .size(150.dp)
                .clip(CircleShape)
                .background(SgtPalette.Navy600.copy(alpha = 0.6f)),
        )
        Column(
            Modifier
                .statusBarsPadding()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 60.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(markSize = 40.dp, showName = false)
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Outlined.AccountCircle, contentDescription = stringResource(R.string.account_menu), tint = SgtPalette.Gray0)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        agent?.let {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Text(it.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.account_session_left, Formats.hoursAndMinutes(it.sessionSecondsLeft)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SgtPalette.Gray600,
                                )
                            }
                            HorizontalDivider()
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.account_sign_out)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onSignOut()
                            },
                        )
                    }
                }
            }
            Text(
                greeting(agent?.firstName ?: stringResource(R.string.home_greeting_anonymous)),
                style = MaterialTheme.typography.headlineMedium,
                color = SgtPalette.Gray0,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.home_subtitle), style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Gray200)
        }
    }
}

@Composable
private fun greeting(name: String): String {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    return stringResource(
        when (hour) {
            in 5..11 -> R.string.home_greeting_morning
            in 12..18 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        },
        name,
    )
}

@Composable
private fun RegisterCard(onRegisterPlot: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SgtPalette.Gray0,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRegisterPlot),
    ) {
        Row {
            Box(
                Modifier
                    .width(5.dp)
                    .height(140.dp)
                    .background(SgtPalette.Teal600),
            )
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.home_new_registration), style = MaterialTheme.typography.labelSmall, color = SgtPalette.Teal600)
                Text(stringResource(R.string.home_register_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.home_register_subtitle), style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Gray600)
                Text(
                    stringResource(R.string.home_register_action),
                    style = MaterialTheme.typography.labelLarge,
                    color = SgtPalette.Teal600,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun Steps() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.home_steps_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        SgtCard {
            listOf(R.string.home_step_1, R.string.home_step_2, R.string.home_step_3, R.string.home_step_4).forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("${index + 1}", style = MaterialTheme.typography.titleSmall, color = SgtPalette.Teal600)
                    Text(stringResource(step), style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Gray900)
                }
            }
        }
    }
}

@Composable
private fun RecentPlots(plots: List<RegisteredPlot>, onOpenPlot: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.home_recent_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        plots.forEach { plot ->
            SgtCard(Modifier.clickable { onOpenPlot(plot.id) }) {
                Text(
                    plot.owner?.let { "${stringResource(Formats.documentTypeName(it.type))} ${it.number}" } ?: plot.ubigeo,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(
                        R.string.home_recent_meta,
                        stringResource(R.string.hectares, Formats.hectares(plot.perimeter.areaHectares)),
                        plot.perimeter.points.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = SgtPalette.Gray600,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.home_recent_badge),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SgtPalette.Teal700,
                        modifier = Modifier
                            .background(SgtPalette.Teal50, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    LinkButton(stringResource(R.string.tab_map), { onOpenPlot(plot.id) })
                }
            }
        }
    }
}
