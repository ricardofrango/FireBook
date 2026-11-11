package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.CustomerStatus

/** Customers and installations on the server. Drafts are already checked by the use cases. */
interface CustomersRepository {
    suspend fun search(query: String, status: CustomerStatus?): LoadResult<CustomerPage>

    suspend fun customer(id: String): LoadResult<Customer>

    /** Creates the customer when [id] is null, otherwise replaces it. */
    suspend fun saveCustomer(id: String?, draft: CustomerDraft): SaveResult<Customer>

    suspend fun installation(id: String): LoadResult<Installation>

    /** Adds an installation to [customerId] when [id] is null, otherwise replaces installation [id]. */
    suspend fun saveInstallation(
        customerId: String,
        id: String?,
        draft: InstallationDraft,
        coordinates: Pair<Double, Double>?,
        lastMaintenanceOn: CalendarDate? = null,
    ): SaveResult<Installation>

    suspend fun technicians(): LoadResult<List<Technician>>
}
