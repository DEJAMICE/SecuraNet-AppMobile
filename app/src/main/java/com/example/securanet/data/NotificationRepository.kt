package com.example.securanet.data

import com.example.securanet.data.remote.api.NotificationsApi
import com.example.securanet.data.remote.apiCall
import com.example.securanet.domain.model.AppNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import retrofit2.HttpException
import retrofit2.Response

/** In-app notifications + unread badge (`/api/v1/notifications`). */
class NotificationRepository(private val api: NotificationsApi) {

    private val _items = MutableStateFlow<List<AppNotification>>(emptyList())
    val items: StateFlow<List<AppNotification>> = _items.asStateFlow()

    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread.asStateFlow()

    suspend fun refresh(): Result<Unit> =
        apiCall { api.getAll() }.map { list ->
            _items.value = list.map {
                AppNotification(
                    id = it.id,
                    title = it.title.orEmpty(),
                    message = it.message.orEmpty(),
                    type = it.type.orEmpty(),
                    isRead = it.isRead,
                    createdAt = it.createdAt.orEmpty()
                )
            }.sortedByDescending { it.createdAt }
            _unread.value = _items.value.count { !it.isRead }
        }

    suspend fun refreshUnreadCount(): Result<Int> =
        apiCall { api.unreadCount() }
            .map { json ->
                val value = when (json) {
                    is JsonObject -> (json["unreadCount"] ?: json["count"] ?: json.values.firstOrNull())
                    else -> json
                }
                (value as? JsonPrimitive)?.intOrNull ?: 0
            }
            .onSuccess { _unread.value = it }

    suspend fun markRead(id: String): Result<Unit> {
        if (_items.value.firstOrNull { it.id == id }?.isRead == true) return Result.success(Unit)
        return apiCall { api.markRead(id).ensureOk() }.onSuccess {
            _items.update { list -> list.map { if (it.id == id) it.copy(isRead = true) else it } }
            _unread.update { (it - 1).coerceAtLeast(0) }
        }
    }

    suspend fun markAllRead(): Result<Unit> =
        apiCall { api.markAllRead().ensureOk() }.onSuccess {
            _items.update { list -> list.map { it.copy(isRead = true) } }
            _unread.value = 0
        }

    suspend fun delete(id: String): Result<Unit> =
        apiCall { api.delete(id).ensureOk() }.onSuccess {
            _items.update { list -> list.filterNot { it.id == id } }
            _unread.value = _items.value.count { !it.isRead }
        }

    fun clear() {
        _items.value = emptyList()
        _unread.value = 0
    }

    private fun Response<*>.ensureOk() {
        if (!isSuccessful) throw HttpException(this)
    }
}
