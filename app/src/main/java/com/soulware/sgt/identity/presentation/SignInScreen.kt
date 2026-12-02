package com.soulware.sgt.identity.presentation

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soulware.sgt.R
import com.soulware.sgt.shared.presentation.appViewModel
import com.soulware.sgt.shared.presentation.components.BrandMark
import com.soulware.sgt.shared.presentation.components.ContourLines
import com.soulware.sgt.shared.presentation.components.Notice
import com.soulware.sgt.shared.presentation.components.NoticeTone
import com.soulware.sgt.shared.presentation.components.PrimaryButton
import com.soulware.sgt.shared.presentation.components.StatusBarIcons
import com.soulware.sgt.shared.presentation.theme.SgtPalette

/**
 * Signing in with the institution's single sign-on. The app asks for no email nor password: the
 * person writes them on staff's own page, in a browser tab, and staff sends them back here.
 */
@Composable
fun SignInScreen(notice: SignInNotice?, onSignedIn: () -> Unit) {
    val context = LocalContext.current
    val viewModel = appViewModel { SignInViewModel(it.identity, it.authRedirects, notice) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatusBarIcons(light = true)

    LifecycleResumeEffect(viewModel) {
        viewModel.onResumed()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.browserUrl, state.browserOpened) {
        val url = state.browserUrl ?: return@LaunchedEffect
        if (!state.browserOpened) {
            if (openInBrowserTab(context, url)) viewModel.onBrowserOpened() else viewModel.onNoBrowser()
        }
    }

    LaunchedEffect(state.phase) {
        if (state.phase == SignInPhase.SIGNED_IN) onSignedIn()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(SgtPalette.Navy900),
    ) {
        ContourLines(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                BrandMark(markSize = 40.dp)
                Text(
                    stringResource(R.string.sign_in_hero),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SgtPalette.Gray0,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(SgtPalette.Gray0, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.sign_in_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(R.string.sign_in_subtitle), style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Gray600)

                state.notice?.let { SignInNoticeView(it) }

                Spacer(Modifier.height(4.dp))
                PrimaryButton(
                    text = stringResource(
                        when (state.phase) {
                            SignInPhase.OPENING, SignInPhase.IN_BROWSER -> R.string.sign_in_opening
                            SignInPhase.COMPLETING, SignInPhase.SIGNED_IN -> R.string.sign_in_completing
                            SignInPhase.IDLE -> R.string.sign_in_action
                        },
                    ),
                    onClick = viewModel::signIn,
                    modifier = Modifier.fillMaxWidth(),
                    loading = state.busy,
                )
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = SgtPalette.Gray500, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.sign_in_secure_note), style = MaterialTheme.typography.bodySmall, color = SgtPalette.Gray600)
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(SgtPalette.Teal600, CircleShape),
                    )
                    Text(stringResource(R.string.sign_in_exclusive), style = MaterialTheme.typography.bodySmall, color = SgtPalette.Gray600)
                }
            }
        }
    }
}

@Composable
private fun SignInNoticeView(notice: SignInNotice) {
    when (notice) {
        SignInNotice.NOT_A_FIELD_AGENT -> Notice(
            NoticeTone.ERROR,
            stringResource(R.string.sign_in_not_field_agent),
            title = stringResource(R.string.sign_in_not_field_agent_title),
        )
        SignInNotice.OFFLINE -> Notice(
            NoticeTone.WARNING,
            stringResource(R.string.sign_in_offline),
            title = stringResource(R.string.sign_in_offline_title),
        )
        SignInNotice.FAILED -> Notice(
            NoticeTone.ERROR,
            stringResource(R.string.sign_in_failed),
            title = stringResource(R.string.sign_in_failed_title),
        )
        SignInNotice.CANCELLED -> Notice(NoticeTone.INFO, stringResource(R.string.sign_in_cancelled))
        SignInNotice.NO_BROWSER -> Notice(NoticeTone.ERROR, stringResource(R.string.sign_in_no_browser))
        SignInNotice.SESSION_ENDED -> Notice(NoticeTone.WARNING, stringResource(R.string.sign_in_session_ended))
        SignInNotice.SIGNED_OUT -> Notice(NoticeTone.SUCCESS, stringResource(R.string.sign_in_signed_out))
    }
}

/**
 * Opens `url` in a Custom Tab: the person's own browser, inside the app, which shows the address and
 * its padlock, so they can see they are writing their password on the institution's page.
 *
 * @return whether a browser opened it
 */
fun openInBrowserTab(context: Context, url: String): Boolean = try {
    CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setDefaultColorSchemeParams(
            CustomTabColorSchemeParams.Builder().setToolbarColor(SgtPalette.Navy900.toArgb()).build(),
        )
        .build()
        .launchUrl(context, url.toUri())
    true
} catch (_: ActivityNotFoundException) {
    false
}
