package com.ricardofrango.firebook.presentation.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.GetCustomerUseCase
import com.ricardofrango.firebook.presentation.customers.LoadError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A customer with its contacts and installations. */
class CustomerDetailsViewModel(
    private val customerId: String,
    private val getCustomerUseCase: GetCustomerUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<CustomerDetailsUiState>(CustomerDetailsUiState.Loading)
    val uiState: StateFlow<CustomerDetailsUiState> = _uiState.asStateFlow()

    /** The loaded customer, for the edit form and the new installation form. */
    val customer: Customer? get() = (_uiState.value as? CustomerDetailsUiState.Content)?.customer

    init {
        refresh()
    }

    /** Loads again. With [quietly], the details stay on screen meanwhile. */
    fun refresh(quietly: Boolean = false) {
        if (!quietly || _uiState.value !is CustomerDetailsUiState.Content) _uiState.value = CustomerDetailsUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = getCustomerUseCase(customerId)) {
                is LoadResult.Loaded -> CustomerDetailsUiState.Content(result.value)
                LoadResult.NotFound -> CustomerDetailsUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> CustomerDetailsUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> CustomerDetailsUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }
}
