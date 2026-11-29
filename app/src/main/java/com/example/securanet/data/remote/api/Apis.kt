package com.example.securanet.data.remote.api

import com.example.securanet.data.remote.dto.AccessLevelRequestDto
import com.example.securanet.data.remote.dto.AlertDto
import com.example.securanet.data.remote.dto.CancelAlertRequestDto
import com.example.securanet.data.remote.dto.ChangePasswordRequestDto
import com.example.securanet.data.remote.dto.ContactDto
import com.example.securanet.data.remote.dto.ContactRequestDto
import com.example.securanet.data.remote.dto.CreateAlertRequestDto
import com.example.securanet.data.remote.dto.DeviceDto
import com.example.securanet.data.remote.dto.DeviceStatusRequestDto
import com.example.securanet.data.remote.dto.RegisterDeviceRequestDto
import com.example.securanet.data.remote.dto.UpdateSubscriptionRequestDto
import com.example.securanet.data.remote.dto.UpdateUserRequestDto
import com.example.securanet.data.remote.dto.UserDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** Trusted network — `/api/v1/contacts`. */
interface ContactsApi {
    @GET("contacts")
    suspend fun getContacts(): List<ContactDto>

    @POST("contacts")
    suspend fun create(@Body body: ContactRequestDto): ContactDto

    @PUT("contacts/{id}")
    suspend fun update(@Path("id") id: String, @Body body: ContactRequestDto): ContactDto

    @DELETE("contacts/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>

    @PATCH("contacts/{id}/access-level")
    suspend fun updateAccessLevel(@Path("id") id: String, @Body body: AccessLevelRequestDto): ContactDto
}

/** IoT devices — `/api/v1/devices`. */
interface DevicesApi {
    @GET("devices")
    suspend fun getDevices(): List<DeviceDto>

    @POST("devices")
    suspend fun register(@Body body: RegisterDeviceRequestDto): DeviceDto

    @DELETE("devices/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>

    @PATCH("devices/{id}/status")
    suspend fun updateStatus(@Path("id") id: String, @Body body: DeviceStatusRequestDto): DeviceDto
}

/** SOS alerts — `/api/v1/Alerts`. */
interface AlertsApi {
    @POST("Alerts")
    suspend fun create(@Body body: CreateAlertRequestDto): AlertDto

    @GET("Alerts/active")
    suspend fun getActive(): List<AlertDto>

    @GET("Alerts/history")
    suspend fun getHistory(): List<AlertDto>

    @PUT("Alerts/{id}/cancel")
    suspend fun cancel(@Path("id") id: String, @Body body: CancelAlertRequestDto): AlertDto

    @PUT("Alerts/{id}/resolve")
    suspend fun resolve(@Path("id") id: String, @Body body: com.example.securanet.data.remote.dto.ResolveAlertRequestDto): AlertDto
}

/** In-app notifications — `/api/v1/notifications`. */
interface NotificationsApi {
    @GET("notifications")
    suspend fun getAll(): List<com.example.securanet.data.remote.dto.NotificationDto>

    /** The API answers {"unreadCount": n} (Swagger says a bare integer) — both are accepted. */
    @GET("notifications/unread-count")
    suspend fun unreadCount(): kotlinx.serialization.json.JsonElement

    @PUT("notifications/{id}/read")
    suspend fun markRead(@Path("id") id: String): Response<Unit>

    @PUT("notifications/read-all")
    suspend fun markAllRead(): Response<Unit>

    @DELETE("notifications/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>
}

/** Profile — `/api/v1/users/me`. */
interface UsersApi {
    @PUT("users/me")
    suspend fun update(@Body body: UpdateUserRequestDto): UserDto

    @PUT("users/me/password")
    suspend fun changePassword(@Body body: ChangePasswordRequestDto): Response<Unit>

    @PUT("users/me/subscription")
    suspend fun updateSubscription(@Body body: UpdateSubscriptionRequestDto): UserDto
}
