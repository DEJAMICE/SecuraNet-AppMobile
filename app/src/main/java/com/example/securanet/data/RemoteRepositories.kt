package com.example.securanet.data

import com.example.securanet.common.Validators
import com.example.securanet.data.local.SessionStore
import com.example.securanet.data.remote.api.AlertsApi
import com.example.securanet.data.remote.api.ContactsApi
import com.example.securanet.data.remote.api.DevicesApi
import com.example.securanet.data.remote.api.UsersApi
import com.example.securanet.data.remote.apiCall
import com.example.securanet.data.remote.dto.AccessLevelRequestDto
import com.example.securanet.data.remote.dto.CancelAlertRequestDto
import com.example.securanet.data.remote.dto.ChangePasswordRequestDto
import com.example.securanet.data.remote.dto.ContactRequestDto
import com.example.securanet.data.remote.dto.CreateAlertRequestDto
import com.example.securanet.data.remote.dto.DeviceStatusRequestDto
import com.example.securanet.data.remote.dto.RegisterDeviceRequestDto
import com.example.securanet.data.remote.dto.UpdateSubscriptionRequestDto
import com.example.securanet.data.remote.dto.UpdateUserRequestDto
import com.example.securanet.data.remote.dto.toDomain
import com.example.securanet.domain.model.AccessLevel
import com.example.securanet.domain.model.Alert
import com.example.securanet.domain.model.AlertLocation
import com.example.securanet.domain.model.AlertSource
import com.example.securanet.domain.model.Contact
import com.example.securanet.domain.model.ContactInput
import com.example.securanet.domain.model.Device
import com.example.securanet.domain.model.DeviceType
import com.example.securanet.domain.model.DiscoveredDevice
import com.example.securanet.domain.model.ProfileType
import com.example.securanet.domain.model.SubscriptionPlan
import com.example.securanet.domain.model.User
import com.example.securanet.domain.repository.AlertRepository
import com.example.securanet.domain.repository.ContactRepository
import com.example.securanet.domain.repository.DeviceRepository
import com.example.securanet.domain.repository.UserRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import retrofit2.HttpException
import retrofit2.Response

/** Turns a non-2xx [Response] into the same HttpException Retrofit throws for typed calls. */
private fun Response<*>.ensureSuccess() {
    if (!isSuccessful) throw HttpException(this)
}

// ─────────────────────────────────────────────────────────────────────────────
// Contacts
// ─────────────────────────────────────────────────────────────────────────────

class ContactRepositoryImpl(private val api: ContactsApi) : ContactRepository {

    private val cache = MutableStateFlow<List<Contact>>(emptyList())

    override fun getContacts(): Flow<List<Contact>> = cache.asStateFlow()

    override suspend fun refresh(): Result<Unit> =
        apiCall { api.getContacts() }.map { list -> cache.value = list.map { it.toDomain() } }

    override suspend fun addContact(input: ContactInput): Result<Contact> =
        apiCall { api.create(input.toRequest()) }
            .map { it.toDomain() }
            .onSuccess { created -> cache.update { it + created } }

    override suspend fun updateContact(id: String, input: ContactInput): Result<Contact> =
        apiCall { api.update(id, input.toRequest()) }
            .map { it.toDomain() }
            .onSuccess(::replaceInCache)

    override suspend fun deleteContact(id: String): Result<Unit> =
        apiCall { api.delete(id).ensureSuccess() }
            .onSuccess { cache.update { list -> list.filterNot { it.id == id } } }

    override suspend fun setPriority(id: String, isPriority: Boolean): Result<Contact> {
        val level = if (isPriority) AccessLevel.PRIMARY else AccessLevel.SECONDARY
        // Optimistic update so the star reacts immediately; rolled back on failure
        val previous = cache.value
        cache.update { list -> list.map { if (it.id == id) it.copy(accessLevel = level) else it } }
        return apiCall { api.updateAccessLevel(id, AccessLevelRequestDto(level.apiValue)) }
            .map { it.toDomain() }
            .onSuccess(::replaceInCache)
            .onFailure { cache.value = previous }
    }

    override fun clear() {
        cache.value = emptyList()
    }

    private fun replaceInCache(contact: Contact) =
        cache.update { list -> list.map { if (it.id == contact.id) contact else it } }

    private fun ContactInput.toRequest() = ContactRequestDto(
        fullName = name.trim(),
        relationship = relationship.trim(),
        phoneNumber = Validators.normalizePhone(phone),
        email = email.trim().ifBlank { null },
        accessLevel = (if (isPriority) AccessLevel.PRIMARY else AccessLevel.SECONDARY).apiValue
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Devices — data lives in the API; the Bluetooth part is still simulated.
// ─────────────────────────────────────────────────────────────────────────────

class DeviceRepositoryImpl(private val api: DevicesApi) : DeviceRepository {

    private val linked = MutableStateFlow<List<Device>>(emptyList())

    /** Linked devices + a placeholder for every type that is not linked yet. */
    override fun getDevices(): Flow<List<Device>> = linked.map { devices ->
        DeviceType.entries.map { type ->
            devices.firstOrNull { it.type == type } ?: Device(
                id = placeholderId(type),
                type = type,
                name = "",
                isLinked = false,
                isConnected = false,
                batteryPercent = 100
            )
        }
    }

    override suspend fun refresh(): Result<Unit> =
        apiCall { api.getDevices() }.map { list -> linked.value = list.map { it.toDomain() } }

    override suspend fun linkDevice(discovered: DiscoveredDevice): Result<Device> =
        apiCall {
            api.register(
                RegisterDeviceRequestDto(
                    name = discovered.name,
                    deviceCode = discovered.deviceCode,
                    deviceType = discovered.type.apiValue,
                    macAddress = discovered.macAddress
                )
            )
        }
            .map { it.toDomain() }
            .onSuccess { device -> linked.update { list -> list.filterNot { it.type == device.type } + device } }

    override suspend fun unlinkDevice(id: String): Result<Unit> =
        apiCall { api.delete(id).ensureSuccess() }
            .onSuccess { linked.update { list -> list.filterNot { it.id == id } } }

    override suspend fun reconnectDevice(id: String): Result<Unit> {
        val device = linked.value.firstOrNull { it.id == id }
            ?: return Result.failure(IllegalStateException("Device not linked"))
        delay(1_500) // simulated Bluetooth handshake
        return apiCall { api.updateStatus(id, DeviceStatusRequestDto(device.batteryPercent, isConnected = true)) }
            .map { updated -> linked.update { list -> list.map { if (it.id == id) updated.toDomain() else it } } }
    }

    override suspend fun testDevice(id: String): Result<Unit> = Result.success(Unit)

    override fun clear() {
        linked.value = emptyList()
    }

    companion object {
        fun placeholderId(type: DeviceType) = "placeholder_${type.name.lowercase()}"
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Alerts
// ─────────────────────────────────────────────────────────────────────────────

class AlertRepositoryImpl(private val api: AlertsApi) : AlertRepository {

    override suspend fun sendSos(source: AlertSource, location: AlertLocation, device: Device?): Result<Alert> =
        apiCall {
            api.create(
                CreateAlertRequestDto(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    locationAddress = location.address,
                    type = "PanicButton",
                    severity = "Critical",
                    deviceId = device?.id,
                    deviceName = device?.name?.ifBlank { null },
                    batteryLevel = device?.batteryPercent ?: 0,
                    notes = when (source) {
                        AlertSource.APP_BUTTON -> "SOS desde la app móvil (mantener 3 s)"
                        AlertSource.PANIC_BUTTON -> "SOS desde el Botón de pánico"
                        AlertSource.SENSOR -> "SOS automático del Sensor inteligente"
                    }
                )
            )
        }.map { it.toDomain() }

    override suspend fun cancel(alertId: String, reason: String): Result<Alert> =
        apiCall { api.cancel(alertId, CancelAlertRequestDto(reason)) }.map { it.toDomain() }

    override suspend fun history(): Result<List<Alert>> =
        apiCall { api.getHistory() }.map { list -> list.map { it.toDomain() } }

    override suspend fun resolve(alertId: String, notes: String): Result<Alert> =
        apiCall { api.resolve(alertId, com.example.securanet.data.remote.dto.ResolveAlertRequestDto(notes)) }.map { it.toDomain() }
}

// ─────────────────────────────────────────────────────────────────────────────
// Users (profile editing) — keeps the cached session user in sync
// ─────────────────────────────────────────────────────────────────────────────

class UserRepositoryImpl(
    private val api: UsersApi,
    private val sessionStore: SessionStore
) : UserRepository {

    override suspend fun updateProfile(fullName: String, phone: String, profileType: ProfileType): Result<User> =
        apiCall {
            api.update(
                UpdateUserRequestDto(
                    fullName = fullName.trim(),
                    phoneNumber = Validators.normalizePhone(phone),
                    profileType = profileType.apiValue
                )
            )
        }.map { it.toDomain() }.onSuccess { sessionStore.updateUser(it) }

    override suspend fun changePassword(current: String, new: String): Result<Unit> =
        apiCall { api.changePassword(ChangePasswordRequestDto(current, new)).ensureSuccess() }

    override suspend fun updatePlan(plan: SubscriptionPlan): Result<User> =
        apiCall { api.updateSubscription(UpdateSubscriptionRequestDto(plan.apiValue)) }
            .map { it.toDomain() }
            .onSuccess { sessionStore.updateUser(it) }
}
