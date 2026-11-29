package com.example.securanet.presentation.onboarding

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.R
import com.example.securanet.common.Validators
import com.example.securanet.data.AnalyticsTracker
import com.example.securanet.data.local.SessionStore
import com.example.securanet.domain.model.ContactInput
import com.example.securanet.domain.model.Experiment
import com.example.securanet.domain.model.toAppError
import com.example.securanet.domain.repository.ContactRepository
import com.example.securanet.presentation.common.errorMessageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrustOnboardingState(
    /** 1 = intro, 2 = contact data, 3 = privacy preview + save. */
    val step: Int = 1,
    val name: String = "",
    val phone: String = "",
    val relationship: String = "",
    @StringRes val nameError: Int? = null,
    @StringRes val phoneError: Int? = null,
    @StringRes val relationshipError: Int? = null,
    val isSaving: Boolean = false,
    @StringRes val saveError: Int? = null,
    val saveErrorDetail: String? = null,
    val finished: Boolean = false
)

/**
 * EXP-03 · variant B (US21 / US22): three-step assistant right after sign-up to
 * add the first priority contact. "Lo haré después" skips it.
 */
class TrustOnboardingViewModel(
    private val contactRepository: ContactRepository,
    private val sessionStore: SessionStore,
    private val analytics: AnalyticsTracker
) : ViewModel() {

    private val _state = MutableStateFlow(TrustOnboardingState())
    val state: StateFlow<TrustOnboardingState> = _state.asStateFlow()

    init {
        analytics.exposure(Experiment.EXP03_TRUST_ONBOARDING)
        trackStep(1)
    }

    private fun trackStep(step: Int) =
        analytics.track("onboarding_step_viewed", Experiment.EXP03_TRUST_ONBOARDING, mapOf("step" to step))

    fun onName(v: String) = _state.update { it.copy(name = v, nameError = null) }
    fun onPhone(v: String) = _state.update { it.copy(phone = v.filter(Char::isDigit).take(9), phoneError = null) }
    fun onRelationship(v: String) = _state.update { it.copy(relationship = v.take(50), relationshipError = null) }

    fun next() {
        val s = _state.value
        when (s.step) {
            1 -> goTo(2)
            2 -> {
                val nameOk = Validators.isValidFullName(s.name)
                val phoneOk = Validators.isValidPeruMobile(s.phone)
                val relOk = s.relationship.isNotBlank()
                _state.update {
                    it.copy(
                        nameError = if (nameOk) null else R.string.invalid_full_name,
                        phoneError = if (phoneOk) null else R.string.invalid_phone,
                        relationshipError = if (relOk) null else R.string.relationship_required
                    )
                }
                if (nameOk && phoneOk && relOk) goTo(3)
            }
            3 -> save()
        }
    }

    fun back() {
        val step = _state.value.step
        if (step > 1) _state.update { it.copy(step = step - 1, saveError = null) }
    }

    private fun goTo(step: Int) {
        _state.update { it.copy(step = step) }
        trackStep(step)
    }

    private fun save() {
        val s = _state.value
        if (s.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, saveError = null) }
            contactRepository.addContact(ContactInput(s.name, s.relationship, s.phone, isPriority = true))
                .onSuccess {
                    // contact_added / contact_priority_set are recorded server-side (TS02)
                    finish()
                }
                .onFailure { e ->
                    val error = e.toAppError()
                    _state.update { it.copy(isSaving = false, saveError = error.errorMessageRes(), saveErrorDetail = error.detail) }
                }
        }
    }

    /** "Lo haré después". */
    fun skip() {
        analytics.track("onboarding_skipped", Experiment.EXP03_TRUST_ONBOARDING, mapOf("step" to _state.value.step))
        finish()
    }

    private fun finish() {
        viewModelScope.launch {
            sessionStore.setTrustOnboardingPending(null)
            _state.update { it.copy(isSaving = false, finished = true) }
        }
    }
}
