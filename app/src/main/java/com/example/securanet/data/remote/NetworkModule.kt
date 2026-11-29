package com.example.securanet.data.remote

import com.example.securanet.BuildConfig
import com.example.securanet.data.local.SessionStore
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Shared JSON configuration — tolerant to fields the app does not model yet. */
val AppJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = true
    isLenient = true
}

/**
 * Adds `Authorization: Bearer <jwt>` when there is a session and always sends
 * `X-Client-Id` (install id) so feature flags / experiment events can be
 * attributed to visitors before login. A 401 on a protected endpoint means the
 * token is no longer valid → [onUnauthorized] clears the session.
 */
class AuthInterceptor(
    private val sessionStore: SessionStore,
    private val onUnauthorized: () -> Unit
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        // OkHttp calls interceptors on its own worker threads, so blocking here is safe;
        // DataStore serves these reads from its in-memory cache after the first load.
        val token = runBlocking { sessionStore.currentToken() }
        val clientId = runBlocking { sessionStore.clientId() }

        val request = original.newBuilder()
            .header("Accept", "application/json")
            .header("X-Client-Id", clientId)
            .apply {
                if (token != null && original.header("Authorization") == null) {
                    header("Authorization", "Bearer $token")
                }
            }
            .build()

        val response = chain.proceed(request)
        if (response.code == 401 && token != null && !request.isAuthEndpoint()) {
            onUnauthorized()
        }
        return response
    }

    private fun Request.isAuthEndpoint(): Boolean {
        val path = url.encodedPath
        return path.endsWith("/auth/login") || path.endsWith("/auth/register")
    }
}

object NetworkModule {

    fun okHttpClient(authInterceptor: AuthInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BODY
                            redactHeader("Authorization")
                        }
                    )
                }
            }
            // Render's free tier can take up to ~1 minute to wake the backend up.
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(70, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    fun retrofit(client: OkHttpClient, json: Json = AppJson): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
}
