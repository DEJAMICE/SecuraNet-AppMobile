package com.example.securanet.presentation.reports

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.R
import com.example.securanet.data.ReportRepository
import com.example.securanet.data.location.LocationRepository
import com.example.securanet.data.location.RoutingService
import com.example.securanet.domain.model.LatLng
import com.example.securanet.domain.model.Report
import com.example.securanet.domain.model.ReportCategory
import com.example.securanet.domain.model.ReportInput
import com.example.securanet.domain.model.toAppError
import com.example.securanet.domain.repository.AuthRepository
import com.example.securanet.presentation.common.errorMessageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ReportsTab { COMMUNITY, MINE }

data class ReportFormState(
    val categories: List<ReportCategory> = listOf(ReportCategory.ROBBERY),
    val address: String = "",
    val location: LatLng? = null,
    val isLocating: Boolean = true,
    val isLocationSimulated: Boolean = false,
    val description: String = "",
    @StringRes val addressError: Int? = null,
    @StringRes val descriptionError: Int? = null,
    val isSaving: Boolean = false,
    @StringRes val saveError: Int? = null,
    val saveErrorDetail: String? = null
)

data class ReportsState(
    val tab: ReportsTab = ReportsTab.COMMUNITY,
    val community: List<Report> = emptyList(),
    val mine: List<Report> = emptyList(),
    val currentUserId: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    @StringRes val loadError: Int? = null,
    val form: ReportFormState? = null,
    val votingIds: Set<String> = emptySet(),
    val reportToDelete: Report? = null,
    /** Report shown in the "Ver en mapa" sheet. */
    val mapPreview: Report? = null,
    @StringRes val message: Int? = null
) {
    val visible: List<Report> get() = if (tab == ReportsTab.COMMUNITY) community else mine
}

/**
 * M11 — "Reportar incidente en la calle" + community list with Validar / Refutar.
 * Used by the Reports screen and by the "Reportar" button on the Home map.
 */
class ReportsViewModel(
    private val reportRepository: ReportRepository,
    private val locationRepository: LocationRepository,
    private val routingService: RoutingService,
    authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ReportsState())
    val state: StateFlow<ReportsState> = _state.asStateFlow()

    private var mineLoaded = false

    init {
        viewModelScope.launch { reportRepository.community.collect { list -> _state.update { it.copy(community = list) } } }
        viewModelScope.launch { reportRepository.mine.collect { list -> _state.update { it.copy(mine = list) } } }
        viewModelScope.launch { authRepository.currentUser.collect { u -> _state.update { it.copy(currentUserId = u?.id) } } }
        load(pull = false)
    }

    // ── List ─────────────────────────────────────────────────────────────────

    fun selectTab(tab: ReportsTab) {
        _state.update { it.copy(tab = tab) }
        if (tab == ReportsTab.MINE && !mineLoaded) load(pull = false)
    }

    fun refresh() = load(pull = true)

    private fun load(pull: Boolean) {
        val tab = _state.value.tab
        viewModelScope.launch {
            _state.update { if (pull) it.copy(isRefreshing = true) else it.copy(isLoading = it.visible.isEmpty(), loadError = null) }
            val result = if (tab == ReportsTab.COMMUNITY) reportRepository.refreshCommunity()
            else reportRepository.refreshMine().onSuccess { mineLoaded = true }
            result
                .onSuccess { _state.update { it.copy(isLoading = false, isRefreshing = false, loadError = null) } }
                .onFailure { e ->
                    val msg = e.toAppError().errorMessageRes()
                    _state.update {
                        it.copy(
                            isLoading = false, isRefreshing = false,
                            loadError = if (it.visible.isEmpty()) msg else null,
                            message = if (it.visible.isNotEmpty()) msg else null
                        )
                    }
                }
        }
    }

    fun isMine(report: Report): Boolean = report.authorId.isNotBlank() && report.authorId == _state.value.currentUserId

    fun validate(report: Report) = vote(report) { reportRepository.validate(it.id) }
    fun refute(report: Report) = vote(report) { reportRepository.refute(it.id) }

    private fun vote(report: Report, call: suspend (Report) -> Result<Report>) {
        if (report.id in _state.value.votingIds) return
        viewModelScope.launch {
            _state.update { it.copy(votingIds = it.votingIds + report.id) }
            call(report)
                .onSuccess { _state.update { it.copy(message = R.string.report_vote_saved) } }
                .onFailure { e -> _state.update { it.copy(message = e.toAppError().errorMessageRes()) } }
            _state.update { it.copy(votingIds = it.votingIds - report.id) }
        }
    }

    fun requestDelete(report: Report) = _state.update { it.copy(reportToDelete = report) }
    fun dismissDelete() = _state.update { it.copy(reportToDelete = null) }

    fun confirmDelete() {
        val report = _state.value.reportToDelete ?: return
        _state.update { it.copy(reportToDelete = null) }
        viewModelScope.launch {
            reportRepository.delete(report.id)
                .onSuccess { _state.update { it.copy(message = R.string.report_deleted) } }
                .onFailure { e -> _state.update { it.copy(message = e.toAppError().errorMessageRes()) } }
        }
    }

    fun showOnMap(report: Report?) = _state.update { it.copy(mapPreview = report) }

    // ── Report form (M11) ────────────────────────────────────────────────────

    fun openForm() {
        _state.update { it.copy(form = ReportFormState()) }
        viewModelScope.launch {
            val fix = locationRepository.refresh()
            val address = routingService.reverse(fix.point) ?: fix.label
            updateForm {
                it.copy(
                    location = fix.point,
                    isLocationSimulated = fix.isSimulated,
                    address = it.address.ifBlank { address },
                    isLocating = false
                )
            }
        }
    }

    fun closeForm() = _state.update { if (it.form?.isSaving == true) it else it.copy(form = null) }

    private fun updateForm(block: (ReportFormState) -> ReportFormState) =
        _state.update { s -> s.form?.let { s.copy(form = block(it)) } ?: s }

    /** Up to two categories (category + secondaryCategory in the API). */
    fun toggleCategory(category: ReportCategory) = updateForm { f ->
        val current = f.categories
        val next = when {
            category in current -> if (current.size > 1) current - category else current
            current.size >= 2 -> listOf(current.last(), category)
            else -> current + category
        }
        f.copy(categories = next)
    }

    fun onAddressChange(v: String) = updateForm { it.copy(address = v.take(160), addressError = null, saveError = null) }
    fun onDescriptionChange(v: String) = updateForm { it.copy(description = v.take(500), descriptionError = null, saveError = null) }

    fun submit() {
        val form = _state.value.form ?: return
        if (form.isSaving) return
        val addressOk = form.address.trim().length >= 4
        val descriptionOk = form.description.trim().length >= 10
        updateForm {
            it.copy(
                addressError = if (addressOk) null else R.string.report_address_required,
                descriptionError = if (descriptionOk) null else R.string.report_description_required
            )
        }
        if (!addressOk || !descriptionOk) return
        viewModelScope.launch {
            updateForm { it.copy(isSaving = true, saveError = null) }
            reportRepository.create(ReportInput(form.categories, form.address, form.description, form.location))
                .onSuccess { _state.update { it.copy(form = null, message = R.string.report_published) } }
                .onFailure { e ->
                    val error = e.toAppError()
                    updateForm { it.copy(isSaving = false, saveError = error.errorMessageRes(), saveErrorDetail = error.detail) }
                }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}
