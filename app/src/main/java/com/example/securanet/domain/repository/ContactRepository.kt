package com.example.securanet.domain.repository

import com.example.securanet.domain.model.Contact
import com.example.securanet.domain.model.ContactInput
import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    /** Cached trusted network; call [refresh] to sync with the API. */
    fun getContacts(): Flow<List<Contact>>
    suspend fun refresh(): Result<Unit>
    suspend fun addContact(input: ContactInput): Result<Contact>
    suspend fun updateContact(id: String, input: ContactInput): Result<Contact>
    suspend fun deleteContact(id: String): Result<Unit>
    suspend fun setPriority(id: String, isPriority: Boolean): Result<Contact>
    /** Drops the cache (used when the session changes). */
    fun clear()
}
