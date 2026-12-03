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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lat.soulware.sgt.R
import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import lat.soulware.sgt.plots.presentation.map.PlotsMapScreen
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.appViewModel
import lat.soulware.sgt.shared.presentation.components.BrandMark
import lat.soulware.sgt.shared.presentation.components.SecondaryButton
import lat.soulware.sgt.shared.presentation.components.SgtCard
import lat.soulware.sgt.shared.presentation.components.StatusBarIcons
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

private enum class HomeTab { HOME, MAP }
private val HomeContentWidth = 520.dp

/** The app's home: the field agent's start page, and the map of registered plots. */
@Composable
fun HomeScreen(onRegisterPlot: () -> Unit, onSignOut: () -> Unit) {
    val viewModel = appViewModel { HomeViewModel(it.identity, it.recentRegistrations) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(HomeTab.HOME) }
    var mapFocus by rememberSaveable { mutableStateOf<String?>(null) }
    StatusBarIcons(light = tab == HomeTab.HOME)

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
                    onSignOut = onSignOut,
                    onShowMap = { plotId ->
                        mapFocus = plotId
                        tab = HomeTab.MAP
                    },
                )
                HomeTab.MAP -> PlotsMapScreen(
                    focusPlotId = mapFocus,
                    latestRegisteredId = state.registered.firstOrNull()?.id,
                    onRegisterPlot = onRegisterPlot,
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeState,
    onRegisterPlot: () -> Unit,
    onSignOut: () -> Unit,
    onShowMap: (String?) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(SgtPalette.Navy900)
            .statusBarsPadding()
            .background(SgtPalette.Gray50)
            .verticalScroll(rememberScrollState()),
    ) {
        Header(state.agent, onSignOut)
        Box(
            modifier = Modifier.fillMaxWidth().drawBehind {
                drawRect(SgtPalette.Navy900, size = Size(size.width, size.height * 0.36f))
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            RegisterCard(
                onRegisterPlot = onRegisterPlot,
                modifier = Modifier.widthIn(max = HomeContentWidth).fillMaxWidth().padding(horizontal = 20.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = HomeContentWidth)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            SecondaryButton(stringResource(R.string.home_browse_map), { onShowMap(null) }, Modifier.fillMaxWidth())
            if (state.registered.isNotEmpty()) {
                RecentPlots(state.registered, onShowMap)
            }
            RegistrationGuide()
        }
    }
}

@Composable
private fun Header(agent: FieldAgent?, onSignOut: () -> Unit) {
    var accountOpen by rememberSaveable { mutableStateOf(false) }
    val firstName = agent?.firstName?.takeIf { it.isNotBlank() }
    Box(
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            .background(SgtPalette.Navy900)
            .drawBehind {
                drawCircle(
                    color = SgtPalette.Navy600,
                    radius = 56.dp.toPx(),
                    center = Offset(size.width - 8.dp.toPx(), size.height * 0.6f),
                    style = Stroke(width = 18.dp.toPx()),
                )
            },
    ) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = HomeContentWidth)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(markSize = 36.dp)
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { accountOpen = true },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = SgtPalette.Gray0.copy(alpha = 0.12f),
                        contentColor = SgtPalette.Gray0,
                    ),
                ) {
                    Icon(Icons.Outlined.AccountCircle, contentDescription = stringResource(R.string.account_menu))
                }
            }
            Text(
                if (firstName == null) stringResource(R.string.tab_home) else stringResource(R.string.home_greeting, firstName),
                style = MaterialTheme.typography.headlineMedium,
                color = SgtPalette.Gray0,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
    if (accountOpen) {
        AccountSheet(
            agent = agent,
            onDismiss = { accountOpen = false },
            onSignOut = {
                accountOpen = false
                onSignOut()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountSheet(agent: FieldAgent?, onDismiss: () -> Unit, onSignOut: () -> Unit) {
    val username = agent?.username?.trim().orEmpty()
    val name = agent?.name?.trim().orEmpty().ifBlank { username }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SgtPalette.Gray0,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.account_menu),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
            if (name.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SgtPalette.Gray50, MaterialTheme.shapes.large)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).background(SgtPalette.Teal50, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null, tint = SgtPalette.Teal700)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(name, style = MaterialTheme.typography.titleMedium)
                        if (username.isNotBlank() && !username.equals(name, ignoreCase = true)) {
                            Text(username, style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Gray600)
                        }
                    }
                }
            }
            Button(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SgtPalette.Red50,
                    contentColor = SgtPalette.Red700,
                ),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.account_sign_out))
            }
        }
    }
}

@Composable
private fun RegisterCard(onRegisterPlot: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onRegisterPlot,
        shape = MaterialTheme.shapes.large,
        color = SgtPalette.Gray0,
        contentColor = SgtPalette.Navy900,
        shadowElevation = 5.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .drawBehind { drawRect(SgtPalette.Teal600, size = Size(4.dp.toPx(), size.height)) }
                .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(SgtPalette.Teal50, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.AddLocationAlt, contentDescription = null, tint = SgtPalette.Teal700)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.home_register_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.home_register_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SgtPalette.Gray600,
                )
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = SgtPalette.Teal600)
        }
    }
}

@Composable
private fun RegistrationGuide() {
    val steps = listOf(
        R.string.home_guide_beneficiary,
        R.string.home_guide_file,
        R.string.home_guide_map,
        R.string.home_guide_confirm,
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.home_guide_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        SgtCard {
            steps.forEachIndexed { index, label ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(28.dp).background(SgtPalette.Teal50, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text((index + 1).toString(), style = MaterialTheme.typography.labelMedium, color = SgtPalette.Teal700)
                    }
                    Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun RecentPlots(plots: List<RegisteredPlot>, onOpenPlot: (String) -> Unit) {
    val openLabel = stringResource(R.string.home_recent_open_map)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.home_recent_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        plots.forEach { plot ->
            SgtCard(Modifier.clickable(onClickLabel = openLabel, role = Role.Button) { onOpenPlot(plot.id) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val area = stringResource(R.string.hectares, Formats.hectares(plot.perimeter.areaHectares))
                        val date = Formats.dateTime(plot.registeredAt)
                        Text(
                            plot.owner?.let { "${stringResource(Formats.documentTypeName(it.type))} ${it.number}" }
                                ?: stringResource(R.string.home_recent_district, plot.ubigeo),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            if (date == null) area else stringResource(R.string.home_recent_meta, area, date),
                            style = MaterialTheme.typography.bodySmall,
                            color = SgtPalette.Gray600,
                        )
                    }
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = SgtPalette.Teal600)
                }
            }
        }
    }
}
