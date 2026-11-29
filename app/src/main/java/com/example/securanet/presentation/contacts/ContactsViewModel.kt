package com.example.securanet.presentation.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.R
import com.example.securanet.common.Validators
import com.example.securanet.domain.model.Contact
import com.example.securanet.domain.model.ContactInput
import com.example.securanet.domain.model.toAppError
import com.example.securanet.domain.repository.ContactRepository
import com.example.securanet.presentation.common.errorMessageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ContactsViewModel(
    private val contactRepository: ContactRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ContactsState())
    val state: StateFlow<ContactsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            contactRepository.getContacts().collect { contacts ->
                _state.update { it.withContacts(contacts, it.searchQuery) }
            }
        }
        load(isPullToRefresh = false)
    }

    // ── Loading ──────────────────────────────────────────────────────────────

    fun refresh() = load(isPullToRefresh = true)

    private fun load(isPullToRefresh: Boolean) {
        viewModelScope.launch {
            _state.update {
                if (isPullToRefresh) it.copy(isRefreshing = true)
                else it.copy(isLoading = it.allContacts.isEmpty(), loadError = null)
            }
            contactRepository.refresh()
                .onSuccess { _state.update { it.copy(isLoading = false, isRefreshing = false, loadError = null) } }
                .onFailure { e ->
                    val msg = e.toAppError().errorMessageRes()
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            loadError = if (it.allContacts.isEmpty()) msg else null,
                            message = if (it.allContacts.isNotEmpty()) msg else null
                        )
                    }
                }
        }
    }

    // ── Search ───────────────────────────────────────────────────────────────

    fun onSearchQueryChange(query: String) = _state.update { it.withContacts(it.allContacts, query) }
    fun onClearSearch() = onSearchQueryChange("")

    private fun ContactsState.withContacts(contacts: List<Contact>, query: String): ContactsState {
        val filtered = if (query.isBlank()) contacts else contacts.filter { c ->
            val q = query.trim()
            c.name.contains(q, ignoreCase = true) ||
                c.relationship.contains(q, ignoreCase = true) ||
                c.phone.contains(q)
        }
        val sorted = filtered.sortedBy { it.name.lowercase() }
        return copy(
            allContacts = contacts,
            searchQuery = query,
            priorityContacts = sorted.filter { it.isPriority },
            otherContacts = sorted.filterNot { it.isPriority }
        )
    }

    // ── Add / edit sheet ─────────────────────────────────────────────────────

    fun openAddSheet() = _state.update {
        // The very first contact is suggested as priority: SOS needs at least one.
        it.copy(form = ContactFormState(isPriority = it.allContacts.none { c -> c.isPriority }))
    }

    fun openEditSheet(contact: Contact) = _state.update {
        it.copy(
            form = ContactFormState(
                editingId = contact.id,
                name = contact.name,
                phone = Validators.normalizePhone(contact.phone),
                relationship = contact.relationship,
                email = contact.email,
                isPriority = contact.isPriority
            )
        )
    }

    fun closeSheet() = _state.update { if (it.form?.isSaving == true) it else it.copy(form = null) }

    private fun updateForm(block: (ContactFormState) -> ContactFormState) =
        _state.update { s -> s.form?.let { s.copy(form = block(it)) } ?: s }

    fun onNameChange(v: String) = updateForm { it.copy(name = v, nameError = null, saveError = null) }
    fun onPhoneChange(v: String) = updateForm {
        it.copy(phone = v.filter { c -> c.isDigit() }.take(9), phoneError = null, saveError = null)
    }
    fun onRelationshipChange(v: String) = updateForm { it.copy(relationship = v.take(50), relationshipError = null, saveError = null) }
    fun onEmailChange(v: String) = updateForm { it.copy(email = v, emailError = null, saveError = null) }
    fun onPriorityChange(v: Boolean) = updateForm { it.copy(isPriority = v) }

    fun saveContact() {
        val form = _state.value.form ?: return
        if (form.isSaving) return
        val nameOk = Validators.isValidFullName(form.name)
        val phoneOk = Validators.isValidPeruMobile(form.phone)
        val relationshipOk = form.relationship.isNotBlank()
        val emailOk = form.email.isBlank() || Validators.isValidEmail(form.email)
        updateForm {
            it.copy(
                nameError = if (nameOk) null else R.string.invalid_full_name,
                phoneError = if (phoneOk) null else R.string.invalid_phone,
                relationshipError = if (relationshipOk) null else R.string.relationship_required,
                emailError = if (emailOk) null else R.string.invalid_email
            )
        }
        if (!nameOk || !phoneOk || !relationshipOk || !emailOk) return

        val input = ContactInput(
            name = form.name,
            relationship = form.relationship,
            phone = form.phone,
            email = form.email,
            isPriority = form.isPriority
        )
        viewModelScope.launch {
            updateForm { it.copy(isSaving = true, saveError = null, saveErrorDetail = null) }
            val result = form.editingId?.let { contactRepository.updateContact(it, input) }
                ?: contactRepository.addContact(input)
            result
                .onSuccess {
                    _state.update {
                        it.copy(form = null, message = if (form.isEditing) R.string.contact_updated else R.string.contact_added)
                    }
                }
                .onFailure { e ->
                    val error = e.toAppError()
                    updateForm { it.copy(isSaving = false, saveError = error.errorMessageRes(), saveErrorDetail = error.detail) }
                }
        }
    }

    // ── Priority & delete ────────────────────────────────────────────────────

    fun togglePriority(contact: Contact) {
        viewModelScope.launch {
            contactRepository.setPriority(contact.id, !contact.isPriority)
                .onFailure { e -> _state.update { it.copy(message = e.toAppError().errorMessageRes()) } }
        }
    }

    fun requestDelete(contact: Contact) = _state.update { it.copy(contactToDelete = contact) }
    fun dismissDelete() = _state.update { it.copy(contactToDelete = null) }

    fun confirmDelete() {
        val contact = _state.value.contactToDelete ?: return
        _state.update { it.copy(contactToDelete = null, form = null) }
        viewModelScope.launch {
            contactRepository.deleteContact(contact.id)
                .onSuccess { _state.update { it.copy(message = R.string.contact_deleted) } }
                .onFailure { e -> _state.update { it.copy(message = e.toAppError().errorMessageRes()) } }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}
