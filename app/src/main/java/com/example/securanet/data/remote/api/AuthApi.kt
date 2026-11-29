package com.example.securanet.data.remote.api

import com.example.securanet.data.remote.dto.AuthResponseDto
import com.example.securanet.data.remote.dto.LoginRequestDto
import com.example.securanet.data.remote.dto.RegisterRequestDto
import com.example.securanet.data.remote.dto.UserDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** Auth endpoints (`/api/v1/auth/...`) and `/api/v1/users/me`. Paths are relative to BuildConfig.API_BASE_URL. */
interface AuthApi {

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): AuthResponseDto

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequestDto): AuthResponseDto

    @GET("users/me")
    suspend fun me(): UserDto
}
