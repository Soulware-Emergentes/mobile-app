package com.soulware.sgt.shared.infrastructure.http

import com.soulware.sgt.BuildConfig
import com.soulware.sgt.shared.domain.SessionEvents
import com.soulware.sgt.shared.infrastructure.config.AppConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * The one HTTP client the app talks to sgt's BFF with, holding its session cookie. The BFF on the
 * free plan may be waking up, hence the generous timeouts.
 */
class BffClient(config: AppConfig, val cookies: SessionCookieJar, sessionEvents: SessionEvents) {

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookies)
        .addInterceptor(ClientHeadersInterceptor(USER_AGENT))
        .addInterceptor(CsrfInterceptor(cookies))
        .addInterceptor(SessionEndedInterceptor(sessionEvents, cookies))
        .apply {
            if (BuildConfig.DEBUG) {
                // Headers only: the session cookie is redacted and no body, with someone's data, is logged.
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                        redactHeader("Cookie")
                        redactHeader("Set-Cookie")
                    },
                )
            }
        }
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl("${config.bffUrl}/")
        .client(http)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    inline fun <reified T> create(): T = retrofit.create(T::class.java)

    companion object {
        const val USER_AGENT = "SGT-Android/${BuildConfig.VERSION_NAME} (com.soulware.sgt)"
    }
}
