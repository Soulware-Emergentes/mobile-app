package com.soulware.sgt.shared.infrastructure.config

import com.soulware.sgt.BuildConfig

/**
 * The settings this build was made with, from .env (see .env.example). None is a secret: an APK can
 * be unpacked, so the app holds no password, client secret or connection string, and reaches the
 * backend only through sgt's BFF.
 *
 * @property bffUrl     sgt's BFF, which the app signs in through and calls every API through
 * @property mapTilesUrl the raster tiles of the basemap, with `{z}`, `{x}` and `{y}` placeholders
 * @property authScheme the scheme of the deep links staff sends the person back to the app on
 */
data class AppConfig(
    val bffUrl: String,
    val mapTilesUrl: String,
    val authScheme: String,
) {
    companion object {
        fun fromBuild(): AppConfig = AppConfig(
            bffUrl = BuildConfig.BFF_URL,
            mapTilesUrl = BuildConfig.MAP_TILES_URL,
            authScheme = BuildConfig.AUTH_SCHEME,
        )
    }
}
