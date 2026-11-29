package com.example.securanet.data.remote.api

import com.example.securanet.data.remote.dto.ReportDto
import com.example.securanet.data.remote.dto.StartTrackingRequestDto
import com.example.securanet.data.remote.dto.TrackExperimentEventDto
import com.example.securanet.data.remote.dto.TrackingRouteDto
import com.example.securanet.data.remote.dto.UpdatePreferencesRequestDto
import com.example.securanet.data.remote.dto.UserDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

/** Feature flags, experiment events and experiment preferences (TS01, TS02, US17, US26). */
interface ExperimentsApi {
    /** `{ "exp01_configurable_countdown": true, ... }` — works with Bearer token or X-Client-Id. */
    @GET("features")
    suspend fun getFeatures(): Map<String, Boolean>

    @POST("experiments/events")
    suspend fun trackEvent(@Body body: TrackExperimentEventDto): Response<Unit>

    @PATCH("users/me/preferences")
    suspend fun updatePreferences(@Body body: UpdatePreferencesRequestDto): UserDto
}

/** Safe-route tracking sessions and community reports (used by EXP-02). */
interface RoutesApi {
    @POST("Tracking/start")
    suspend fun startTracking(@Body body: StartTrackingRequestDto): TrackingRouteDto

    @POST("Tracking/points")
    suspend fun addPoint(@Body body: com.example.securanet.data.remote.dto.TrackingPointRequestDto): retrofit2.Response<Unit>

    @POST("Tracking/{routeId}/stop")
    suspend fun stopTracking(@Path("routeId") routeId: String): TrackingRouteDto

    @GET("reports")
    suspend fun getReports(): List<ReportDto>
}

/** Community reports — `/api/v1/reports`. */
interface ReportsApi {
    @retrofit2.http.GET("reports")
    suspend fun getReports(): List<ReportDto>

    @retrofit2.http.GET("reports/my")
    suspend fun getMyReports(): List<ReportDto>

    @retrofit2.http.POST("reports")
    suspend fun create(@retrofit2.http.Body body: com.example.securanet.data.remote.dto.CreateReportRequestDto): ReportDto

    @retrofit2.http.POST("reports/{id}/validate")
    suspend fun validate(@retrofit2.http.Path("id") id: String): ReportDto

    @retrofit2.http.POST("reports/{id}/refute")
    suspend fun refute(@retrofit2.http.Path("id") id: String): ReportDto

    @retrofit2.http.DELETE("reports/{id}")
    suspend fun delete(@retrofit2.http.Path("id") id: String): retrofit2.Response<Unit>
}
