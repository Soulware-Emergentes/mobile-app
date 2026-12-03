package lat.soulware.sgt.identity.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.R
import lat.soulware.sgt.shared.presentation.components.BrandMark
import lat.soulware.sgt.shared.presentation.components.ContourLines
import lat.soulware.sgt.shared.presentation.components.Notice
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.components.PrimaryButton
import lat.soulware.sgt.shared.presentation.components.StatusBarIcons
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/**
 * Signing in with the institution's single sign-on. The app asks for no email nor password: the
 * person writes them on staff's own page, in a browser tab, and staff sends them back here.
 */
@Composable
internal fun SignInScreen(state: SignInUiState, notice: SignInNotice?, onSignIn: () -> Unit) {
    StatusBarIcons(light = true)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SgtPalette.Navy900)
            .statusBarsPadding()
            .background(SgtPalette.Gray0),
    ) {
        val heroHeight = (maxHeight * 0.32f).coerceIn(208.dp, 320.dp)
        val panelHeight = (maxHeight - heroHeight).coerceAtLeast(0.dp)

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().background(SgtPalette.Navy900)) {
                ContourLines(Modifier.matchParentSize(), colour = SgtPalette.Teal100.copy(alpha = 0.14f))
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .heightIn(min = heroHeight)
                        .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                ) {
                    BrandMark(markSize = 48.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            stringResource(R.string.sign_in_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = SgtPalette.Gray0,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(R.string.sign_in_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SgtPalette.Gray200,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().background(SgtPalette.Navy900)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = panelHeight),
                    color = SgtPalette.Gray0,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ) {
                    Box(Modifier.navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
                        Column(
                            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    stringResource(R.string.sign_in_access_title),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = SgtPalette.Navy900,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Text(
                                    stringResource(R.string.sign_in_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SgtPalette.Gray700,
                                )
                            }

                            if (state.phase == SignInPhase.IDLE) {
                                (state.notice ?: notice)?.let { SignInNoticeView(it) }
                            }
                            PrimaryButton(
                                text = stringResource(
                                    when (state.phase) {
                                        SignInPhase.OPENING, SignInPhase.IN_BROWSER -> R.string.sign_in_opening
                                        SignInPhase.COMPLETING -> R.string.sign_in_completing
                                        SignInPhase.IDLE -> R.string.sign_in_action
                                    },
                                ),
                                onClick = onSignIn,
                                modifier = Modifier.fillMaxWidth(),
                                loading = state.phase != SignInPhase.IDLE,
                            )
                        }
                    }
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
        SignInNotice.SIGN_OUT_UNCONFIRMED -> Notice(
            NoticeTone.WARNING,
            stringResource(R.string.sign_in_sign_out_unconfirmed),
        )
    }
}
