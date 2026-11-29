package com.example.securanet.presentation.contacts

import androidx.annotation.StringRes
import com.example.securanet.domain.model.Contact

data class ContactsState(
    val allContacts: List<Contact> = emptyList(),
    val priorityContacts: List<Contact> = emptyList(),
    val otherContacts: List<Contact> = emptyList(),
    val searchQuery: String = "",

    /** First load (shows skeleton/progress instead of the empty state). */
    val isLoading: Boolean = true,
    /** Pull-to-refresh in progress. */
    val isRefreshing: Boolean = false,
    /** Load failed and there is nothing cached to show. */
    @StringRes val loadError: Int? = null,

    // Add / edit bottom sheet
    val form: ContactFormState? = null,

    // Delete confirmation
    val contactToDelete: Contact? = null,

    /** One-off feedback (snackbar). */
    @StringRes val message: Int? = null
)

data class ContactFormState(
    /** null → creating a new contact. */
    val editingId: String? = null,
    val name: String = "",
    val phone: String = "",
    val relationship: String = "",
    val email: String = "",
    val isPriority: Boolean = false,
    @StringRes val nameError: Int? = null,
    @StringRes val phoneError: Int? = null,
    @StringRes val relationshipError: Int? = null,
    @StringRes val emailError: Int? = null,
    val isSaving: Boolean = false,
    @StringRes val saveError: Int? = null,
    val saveErrorDetail: String? = null
) {
    val isEditing: Boolean get() = editingId != null
}
