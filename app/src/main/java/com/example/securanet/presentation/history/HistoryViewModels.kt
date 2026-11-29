package com.example.securanet.presentation.history

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.R
import com.example.securanet.data.NotificationRepository
import com.example.securanet.domain.model.Alert
import com.example.securanet.domain.model.AlertStatus
import com.example.securanet.domain.model.AppNotification
import com.example.securanet.domain.model.toAppError
import com.example.securanet.domain.repository.AlertRepository
import com.example.securanet.presentation.common.errorMessageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────────────────────────────────────
// Alert history (IA 4.2.1: reverse chronological, filters by status)
// ─────────────────────────────────────────────────────────────────────────────

enum class AlertFilter { ALL, ACTIVE, RESOLVED, CANCELLED }

enum class ResolutionKind(val apiNote: String) {
    REAL("Emergencia real atendida"),
    FALSE_ALARM("Falsa alarma")
}

data class AlertHistoryState(
    val all: List<Alert> = emptyList(),
    val filter: AlertFilter = AlertFilter.ALL,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    @StringRes val loadError: Int? = null,
    /** Active alert the user is closing. */
    val resolving: Alert? = null,
    val isSaving: Boolean = false,
    @StringRes val message: Int? = null
) {
    val visible: List<Alert>
        get() = when (filter) {
            AlertFilter.ALL -> all
            AlertFilter.ACTIVE -> all.filter { it.status == AlertStatus.ACTIVE }
            AlertFilter.RESOLVED -> all.filter { it.status == AlertStatus.RESOLVED }
            AlertFilter.CANCELLED -> all.filter { it.status == AlertStatus.CANCELLED }
        }
}

class AlertHistoryViewModel(private val alertRepository: AlertRepository) : ViewModel() {

    private val _state = MutableStateFlow(AlertHistoryState())
    val state: StateFlow<AlertHistoryState> = _state.asStateFlow()

    init {
        load(pull = false)
    }

    fun refresh() = load(pull = true)

    private fun load(pull: Boolean) {
        viewModelScope.launch {
            _state.update { if (pull) it.copy(isRefreshing = true) else it.copy(isLoading = true, loadError = null) }
            alertRepository.history()
                .onSuccess { list ->
                    _state.update {
                        it.copy(all = list.sortedByDescending { a -> a.createdAt }, isLoading = false, isRefreshing = false, loadError = null)
                    }
                }
                .onFailure { e ->
                    val msg = e.toAppError().errorMessageRes()
                    _state.update {
                        it.copy(
                            isLoading = false, isRefreshing = false,
                            loadError = if (it.all.isEmpty()) msg else null,
                            message = if (it.all.isNotEmpty()) msg else null
                        )
                    }
                }
        }
    }

    fun setFilter(filter: AlertFilter) = _state.update { it.copy(filter = filter) }

    fun startResolve(alert: Alert) = _state.update { it.copy(resolving = alert) }
    fun dismissResolve() = _state.update { if (it.isSaving) it else it.copy(resolving = null) }

    /** PUT /Alerts/{id}/resolve — the API records alert_resolved (real / false_alarm). */
    fun resolve(kind: ResolutionKind) {
        val alert = _state.value.resolving ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true) }
            alertRepository.resolve(alert.id, kind.apiNote)
                .onSuccess { updated ->
                    _state.update { s ->
                        s.copy(
                            all = s.all.map { if (it.id == updated.id) updated else it },
                            resolving = null,
                            isSaving = false,
                            message = R.string.alert_resolved_message
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(isSaving = false, message = e.toAppError().errorMessageRes()) } }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}

// ─────────────────────────────────────────────────────────────────────────────
// Notifications
// ─────────────────────────────────────────────────────────────────────────────

data class NotificationsState(
    val items: List<AppNotification> = emptyList(),
    val unread: Int = 0,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    @StringRes val loadError: Int? = null,
    @StringRes val message: Int? = null
)

class NotificationsViewModel(private val repository: NotificationRepository) : ViewModel() {

    private val _state = MutableStateFlow(NotificationsState())
    val state: StateFlow<NotificationsState> = _state.asStateFlow()

    init {
        viewModelScope.launch { repository.items.collect { list -> _state.update { it.copy(items = list) } } }
        viewModelScope.launch { repository.unread.collect { n -> _state.update { it.copy(unread = n) } } }
        load(pull = false)
    }

    fun refresh() = load(pull = true)

    private fun load(pull: Boolean) {
        viewModelScope.launch {
            _state.update { if (pull) it.copy(isRefreshing = true) else it.copy(isLoading = it.items.isEmpty(), loadError = null) }
            repository.refresh()
                .onSuccess { _state.update { it.copy(isLoading = false, isRefreshing = false, loadError = null) } }
                .onFailure { e ->
                    val msg = e.toAppError().errorMessageRes()
                    _state.update {
                        it.copy(
                            isLoading = false, isRefreshing = false,
                            loadError = if (it.items.isEmpty()) msg else null,
                            message = if (it.items.isNotEmpty()) msg else null
                        )
                    }
                }
        }
    }

    fun open(item: AppNotification) {
        viewModelScope.launch { repository.markRead(item.id) }
    }

    fun markAllRead() {
        viewModelScope.launch {
            repository.markAllRead().onFailure { e -> _state.update { it.copy(message = e.toAppError().errorMessageRes()) } }
        }
    }

    fun delete(item: AppNotification) {
        viewModelScope.launch {
            repository.delete(item.id)
                .onSuccess { _state.update { it.copy(message = R.string.notification_deleted) } }
                .onFailure { e -> _state.update { it.copy(message = e.toAppError().errorMessageRes()) } }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}
