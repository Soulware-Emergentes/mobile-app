package com.soulware.sgt.identity.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soulware.sgt.R
import com.soulware.sgt.shared.presentation.appViewModel
import com.soulware.sgt.shared.presentation.components.BrandMark
import com.soulware.sgt.shared.presentation.components.ContourLines
import com.soulware.sgt.shared.presentation.components.PrimaryButton
import com.soulware.sgt.shared.presentation.components.StatusBarIcons
import com.soulware.sgt.shared.presentation.theme.SgtPalette

@Composable
fun SplashScreen(onSignedIn: () -> Unit, onSignedOut: () -> Unit) {
    val viewModel = appViewModel { SplashViewModel(it.identity) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatusBarIcons(light = true)

    LaunchedEffect(state) {
        when (state) {
            SplashState.SignedIn -> onSignedIn()
            SplashState.SignedOut -> onSignedOut()
            else -> Unit
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(SgtPalette.Navy900),
    ) {
        ContourLines(Modifier.fillMaxSize())
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BrandMark(markSize = 48.dp)
            Text(stringResource(R.string.brand_tagline), style = MaterialTheme.typography.bodyLarge, color = SgtPalette.Gray0)
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 48.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state == SplashState.Offline) {
                Text(
                    stringResource(R.string.splash_offline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SgtPalette.Gray0,
                    textAlign = TextAlign.Center,
                )
                PrimaryButton(stringResource(R.string.action_retry), viewModel::retry, Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = SgtPalette.Teal100,
                    trackColor = SgtPalette.Navy700,
                )
                Text(stringResource(R.string.splash_preparing), style = MaterialTheme.typography.bodySmall, color = SgtPalette.Gray200)
            }
        }
    }
}
