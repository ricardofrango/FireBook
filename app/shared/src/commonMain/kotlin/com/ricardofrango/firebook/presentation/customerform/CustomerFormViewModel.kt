package com.ricardofrango.firebook.presentation.customerform

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.customers.domain.Contact
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.CustomerDraft
import com.ricardofrango.firebook.customers.domain.SaveCustomerUseCase
import com.ricardofrango.firebook.customers.domain.SaveResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * "Novo cliente", or "Editar cliente" for [editing]. The typed values live here, so they survive the screen
 * being rebuilt (rotation, resizing the browser).
 */
class CustomerFormViewModel(
    val editing: Customer?,
    private val saveCustomerUseCase: SaveCustomerUseCase,
) : ViewModel() {

    private val _draft = MutableStateFlow(editing?.toDraft() ?: CustomerDraft())
    val draft: StateFlow<CustomerDraft> = _draft.asStateFlow()

    private val _uiState = MutableStateFlow<CustomerFormUiState>(CustomerFormUiState.Idle)
    val uiState: StateFlow<CustomerFormUiState> = _uiState.asStateFlow()

    /** Changes the form; clears an error shown for the previous values. */
    fun update(change: (CustomerDraft) -> CustomerDraft) {
        _draft.value = change(_draft.value)
        if (_uiState.value is CustomerFormUiState.Error) _uiState.value = CustomerFormUiState.Idle
    }

    fun addContact() = update { it.copy(additionalContacts = it.additionalContacts + Contact()) }

    fun removeContact(index: Int) = update { it.copy(additionalContacts = it.additionalContacts.filterIndexed { i, _ -> i != index }) }

    fun updateContact(index: Int, change: (Contact) -> Contact) =
        update { draft -> draft.copy(additionalContacts = draft.additionalContacts.mapIndexed { i, contact -> if (i == index) change(contact) else contact }) }

    /** True when saving makes an active customer inactive or blocked, which is confirmed first. */
    val needsStatusConfirmation: Boolean
        get() = _draft.value.status != (editing?.status ?: com.ricardofrango.firebook.customers.CustomerStatus.ACTIVE) &&
            _draft.value.status != com.ricardofrango.firebook.customers.CustomerStatus.ACTIVE

    fun save() {
        if (_uiState.value == CustomerFormUiState.Saving) return
        _uiState.value = CustomerFormUiState.Saving
        viewModelScope.launch {
            _uiState.value = when (val result = saveCustomerUseCase(editing?.id, _draft.value)) {
                is SaveResult.Saved -> CustomerFormUiState.Saved(result.value)
                is SaveResult.Failed -> CustomerFormUiState.Error(result.error)
            }
        }
    }
}

private fun Customer.toDraft() = CustomerDraft(
    number = number,
    name = name,
    taxNumber = taxNumber.orEmpty(),
    billingAddress = billingAddress,
    mainContact = mainContact,
    additionalContacts = additionalContacts,
    status = status,
    adminNotes = adminNotes.orEmpty(),
    reportEmailConsent = reportEmailConsent,
    dataProcessingConsent = dataProcessingConsent,
)
