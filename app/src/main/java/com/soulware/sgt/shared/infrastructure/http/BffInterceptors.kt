package com.soulware.sgt.shared.infrastructure.http

import com.soulware.sgt.shared.domain.SessionEvents
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Echoes the BFF's CSRF token on every request that changes something, as the BFF requires of any
 * client holding its session cookie.
 */
class CsrfInterceptor(private val cookies: SessionCookieJar) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val changesSomething = request.method !in SAFE_METHODS
        val token = if (changesSomething) cookies.valueFor(request.url, CSRF_COOKIE) else null

        return chain.proceed(
            if (token != null) request.newBuilder().header(CSRF_HEADER, token).build() else request,
        )
    }

    private companion object {
        val SAFE_METHODS = setOf("GET", "HEAD", "OPTIONS")
        const val CSRF_COOKIE = "XSRF-TOKEN"
        const val CSRF_HEADER = "X-XSRF-TOKEN"
    }
}

/** Says who is calling and which language to answer in. */
class ClientHeadersInterceptor(private val userAgent: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(
        chain.request().newBuilder()
            .header("User-Agent", userAgent)
            .header("Accept-Language", "es-PE,es;q=0.9")
            .build(),
    )
}

/**
 * Tells the app the login has ended when an API answers 401: the BFF does once the login has lasted
 * its maximum or staff will no longer renew it. The login's own endpoints are left out, since they
 * answer on their own terms.
 */
class SessionEndedInterceptor(
    private val sessionEvents: SessionEvents,
    private val cookies: SessionCookieJar,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code == 401 && chain.request().url.encodedPath.startsWith("/api/")) {
            cookies.clear()
            sessionEvents.reportEnded()
        }
        return response
    }
}
