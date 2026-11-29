package com.example.securanet.common

import android.content.Context
import com.example.securanet.data.AlertRepositoryImpl
import com.example.securanet.data.AuthRepositoryImpl
import com.example.securanet.data.ContactRepositoryImpl
import com.example.securanet.data.DeviceRepositoryImpl
import com.example.securanet.data.UserRepositoryImpl
import com.example.securanet.data.AnalyticsTracker
import com.example.securanet.data.FeatureFlagsRepository
import com.example.securanet.data.NetworkMonitor
import com.example.securanet.data.PreferencesRepository
import com.example.securanet.data.RouteRepository
import com.example.securanet.data.location.LocationRepository
import com.example.securanet.data.location.RoutingService
import com.example.securanet.data.remote.api.ExperimentsApi
import com.example.securanet.data.remote.api.RoutesApi
import com.example.securanet.data.local.SessionStore
import com.example.securanet.data.remote.AppJson
import com.example.securanet.data.remote.AuthInterceptor
import com.example.securanet.data.remote.NetworkModule
import com.example.securanet.data.remote.api.AlertsApi
import com.example.securanet.data.remote.api.AuthApi
import com.example.securanet.data.remote.api.ContactsApi
import com.example.securanet.data.remote.api.DevicesApi
import com.example.securanet.data.remote.api.UsersApi
import com.example.securanet.domain.repository.AlertRepository
import com.example.securanet.domain.repository.AuthRepository
import com.example.securanet.domain.repository.ContactRepository
import com.example.securanet.domain.repository.DeviceRepository
import com.example.securanet.domain.repository.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import retrofit2.Retrofit

/** True while an SOS countdown or alert is in progress (read by EXP-04 to stay silent). */
class EmergencyState {
    val isActive = kotlinx.coroutines.flow.MutableStateFlow(false)
}

/** App-wide session events (e.g. the server rejected the stored token). */
sealed interface SessionEvent {
    data object Expired : SessionEvent
}

interface AppContainer {
    val sessionStore: SessionStore
    val sessionEvents: SharedFlow<SessionEvent>
    val authRepository: AuthRepository
    val userRepository: UserRepository
    val contactRepository: ContactRepository
    val deviceRepository: DeviceRepository
    val alertRepository: AlertRepository
    // TB2 experiments
    val featureFlags: FeatureFlagsRepository
    val preferencesRepository: PreferencesRepository
    val analytics: AnalyticsTracker
    val routeRepository: RouteRepository
    val networkMonitor: NetworkMonitor
    // Maps (Phase 3)
    val locationRepository: LocationRepository
    val routingService: RoutingService
    val reportRepository: com.example.securanet.data.ReportRepository
    val notificationRepository: com.example.securanet.data.NotificationRepository
    val emergencyState: EmergencyState
}

/** Manual dependency injection: one instance per process, built lazily. */
class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext = context.applicationContext
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val sessionStore: SessionStore by lazy { SessionStore(appContext, AppJson) }

    private val _sessionEvents = MutableSharedFlow<SessionEvent>(extraBufferCapacity = 1)
    override val sessionEvents: SharedFlow<SessionEvent> = _sessionEvents.asSharedFlow()

    private val retrofit: Retrofit by lazy {
        val interceptor = AuthInterceptor(sessionStore) {
            applicationScope.launch {
                sessionStore.clearSession()
                _sessionEvents.emit(SessionEvent.Expired)
            }
        }
        NetworkModule.retrofit(NetworkModule.okHttpClient(interceptor))
    }

    override val authRepository: AuthRepository by lazy {
        AuthRepositoryImpl(retrofit.create(AuthApi::class.java), sessionStore)
    }
    override val userRepository: UserRepository by lazy {
        UserRepositoryImpl(retrofit.create(UsersApi::class.java), sessionStore)
    }
    override val contactRepository: ContactRepository by lazy {
        ContactRepositoryImpl(retrofit.create(ContactsApi::class.java))
    }
    override val deviceRepository: DeviceRepository by lazy {
        DeviceRepositoryImpl(retrofit.create(DevicesApi::class.java))
    }
    override val alertRepository: AlertRepository by lazy {
        AlertRepositoryImpl(retrofit.create(AlertsApi::class.java))
    }

    private val experimentsApi: ExperimentsApi by lazy { retrofit.create(ExperimentsApi::class.java) }

    override val featureFlags: FeatureFlagsRepository by lazy { FeatureFlagsRepository(experimentsApi) }
    override val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(experimentsApi, sessionStore) }
    override val analytics: AnalyticsTracker by lazy {
        AnalyticsTracker(experimentsApi, featureFlags, sessionStore, applicationScope)
    }
    override val routeRepository: RouteRepository by lazy { RouteRepository(retrofit.create(RoutesApi::class.java)) }
    override val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(appContext) }
    override val locationRepository: LocationRepository by lazy { LocationRepository(appContext) }
    override val routingService: RoutingService by lazy { RoutingService() }
    override val emergencyState: EmergencyState by lazy { EmergencyState() }
    override val notificationRepository: com.example.securanet.data.NotificationRepository by lazy {
        com.example.securanet.data.NotificationRepository(retrofit.create(com.example.securanet.data.remote.api.NotificationsApi::class.java))
    }
    override val reportRepository: com.example.securanet.data.ReportRepository by lazy {
        com.example.securanet.data.ReportRepository(retrofit.create(com.example.securanet.data.remote.api.ReportsApi::class.java))
    }

    private var previousUserId: String? = null

    init {
        applicationScope.launch {
            sessionStore.session
                .map { it?.user?.id }
                .distinctUntilChanged()
                .collect { userId ->
                    // Another account (or logout) must never see the previous user's cached data.
                    if (previousUserId != null && previousUserId != userId) {
                        contactRepository.clear()
                        deviceRepository.clear()
                        reportRepository.clear()
                        notificationRepository.clear()
                    }
                    previousUserId = userId
                    analytics.resetExposures()
                    // TS01: flags are evaluated per user (Bearer) or per install (X-Client-Id).
                    featureFlags.refresh()
                }
        }
    }
}
