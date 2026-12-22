package com.ricardofrango.firebook.customers.data

import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.planning.data.toDomain
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.ContactDto
import com.ricardofrango.firebook.customers.api.CustomerPageResponse
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.customers.api.MainContactDto
import com.ricardofrango.firebook.customers.api.TechnicianResponse
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Contact
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.CustomerDraft
import com.ricardofrango.firebook.customers.domain.CustomerPage
import com.ricardofrango.firebook.customers.domain.CustomerSummary
import com.ricardofrango.firebook.customers.domain.CustomersRepository
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.InstallationDraft
import com.ricardofrango.firebook.customers.domain.InstallationSummary
import com.ricardofrango.firebook.customers.domain.SaveError
import com.ricardofrango.firebook.customers.domain.SaveResult
import com.ricardofrango.firebook.customers.domain.Technician
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.network.bodyOrNull
import com.ricardofrango.firebook.network.sendOrNull
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.time.Instant

/** [CustomersRepository] backed by the server's `/customers`, `/installations`, and `/technicians` endpoints. */
class CustomersRepositoryImpl(private val client: HttpClient) : CustomersRepository {

    override suspend fun search(query: String, status: CustomerStatus?): LoadResult<CustomerPage> = load<CustomerPageResponse, CustomerPage>({
        client.get("customers") {
            if (query.isNotEmpty()) parameter("query", query)
            status?.let { parameter("status", it.id) }
            parameter("limit", PAGE_SIZE)
        }
    }) { page ->
        CustomerPage(
            items = page.items.map { CustomerSummary(it.id, it.number, it.name, it.taxNumber, it.city, it.status, it.installationCount) },
            total = page.total,
        )
    }

    override suspend fun customer(id: String): LoadResult<Customer> = load<CustomerResponse, Customer>({ client.get("customers/$id") }) { it.toDomain() }

    override suspend fun saveCustomer(id: String?, draft: CustomerDraft): SaveResult<Customer> = save<CustomerResponse, Customer>({
        val request = draft.toRequest()
        if (id == null) {
            client.post("customers") { json(request) }
        } else {
            client.put("customers/$id") { json(request) }
        }
    }) { it.toDomain() }

    override suspend fun installation(id: String): LoadResult<Installation> =
        load<InstallationResponse, Installation>({ client.get("installations/$id") }) { it.toDomain() }

    override suspend fun saveInstallation(
        customerId: String,
        id: String?,
        draft: InstallationDraft,
        coordinates: Pair<Double, Double>?,
        lastMaintenanceOn: CalendarDate?,
    ): SaveResult<Installation> = save<InstallationResponse, Installation>({
        val request = draft.toRequest(coordinates, lastMaintenanceOn)
        if (id == null) {
            client.post("customers/$customerId/installations") { json(request) }
        } else {
            client.put("installations/$id") { json(request) }
        }
    }) { it.toDomain() }

    // A server older than the several-profiles change sends only the single role
    override suspend fun technicians(): LoadResult<List<Technician>> =
        load<List<TechnicianResponse>, List<Technician>>({ client.get("technicians") }) { list -> list.map { Technician(it.id, it.name, it.roles.ifEmpty { setOf(it.role) }) } }

    private suspend inline fun <reified B, T> load(noinline request: suspend () -> HttpResponse, map: (B) -> T): LoadResult<T> {
        val response = sendOrNull(request) ?: return LoadResult.NoConnection
        return when (response.status) {
            HttpStatusCode.OK -> response.bodyOrNull<B>()?.let { LoadResult.Loaded(map(it)) } ?: LoadResult.UnexpectedError
            HttpStatusCode.NotFound -> LoadResult.NotFound
            else -> LoadResult.UnexpectedError
        }
    }

    private suspend inline fun <reified B, T> save(noinline request: suspend () -> HttpResponse, map: (B) -> T): SaveResult<T> {
        val response = sendOrNull(request) ?: return SaveResult.Failed(SaveError.NO_CONNECTION)
        if (response.status == HttpStatusCode.OK || response.status == HttpStatusCode.Created) {
            return response.bodyOrNull<B>()?.let { SaveResult.Saved(map(it)) } ?: SaveResult.Failed(SaveError.UNEXPECTED)
        }
        val error = when (response.bodyOrNull<ErrorResponse>()?.code) {
            ErrorCodes.INVALID_CUSTOMER_NUMBER -> SaveError.MISSING_NUMBER
            ErrorCodes.CUSTOMER_NUMBER_IN_USE -> SaveError.NUMBER_IN_USE
            ErrorCodes.INVALID_NAME -> SaveError.MISSING_NAME
            ErrorCodes.INVALID_TAX_NUMBER -> SaveError.INVALID_TAX_NUMBER
            ErrorCodes.INVALID_POSTAL_CODE -> SaveError.INVALID_POSTAL_CODE
            ErrorCodes.INVALID_EMAIL -> SaveError.INVALID_EMAIL
            ErrorCodes.INVALID_CONTACT -> SaveError.MISSING_CONTACT_NAME
            ErrorCodes.INVALID_COORDINATES -> SaveError.INVALID_COORDINATES
            ErrorCodes.INVALID_TECHNICIAN -> SaveError.INVALID_TECHNICIAN
            ErrorCodes.INVALID_DATE -> SaveError.INVALID_DATE
            ErrorCodes.TEXT_TOO_LONG -> SaveError.TEXT_TOO_LONG
            ErrorCodes.NOT_FOUND -> SaveError.NOT_FOUND
            else -> SaveError.UNEXPECTED
        }
        return SaveResult.Failed(error)
    }

    private fun io.ktor.client.request.HttpRequestBuilder.json(body: Any) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private companion object {
        // The list shows up to this many matches; searching narrows it down
        const val PAGE_SIZE = 200
    }
}

private fun String.orNull() = trim().takeIf { it.isNotEmpty() }

private fun String?.blankToNull() = this?.orNull()

private fun Address.toDto() = AddressDto(street.blankToNull(), postalCode.blankToNull(), city.blankToNull(), municipality.blankToNull(), district.blankToNull())

private fun AddressDto.toDomain() = Address(street, postalCode, city, municipality, district)

private fun UserRefDto.toDomain() = UserRef(id, name)

private fun CustomerDraft.toRequest() = CustomerRequest(
    number = number.trim(),
    name = name.trim(),
    taxNumber = taxNumber.orNull(),
    billingAddress = billingAddress.toDto(),
    mainContact = MainContactDto(mainContact.name.blankToNull(), mainContact.phone.blankToNull(), mainContact.email.blankToNull()),
    additionalContacts = additionalContacts.map { ContactDto(it.name.orEmpty().trim(), it.role.blankToNull(), it.phone.blankToNull(), it.email.blankToNull()) },
    status = status,
    adminNotes = adminNotes.orNull(),
    reportEmailConsent = reportEmailConsent,
    dataProcessingConsent = dataProcessingConsent,
)

private fun InstallationDraft.toRequest(coordinates: Pair<Double, Double>?, lastMaintenanceOn: CalendarDate?) = InstallationRequest(
    name = name.trim(),
    address = address.toDto(),
    building = building.orNull(),
    block = block.orNull(),
    floor = floor.orNull(),
    zone = zone.orNull(),
    latitude = coordinates?.first,
    longitude = coordinates?.second,
    accessInstructions = accessInstructions.orNull(),
    siteContactName = siteContactName.orNull(),
    siteContactPhone = siteContactPhone.orNull(),
    periodicity = periodicity,
    plannedMonth = plannedMonth,
    usualTechnicianId = usualTechnicianId,
    status = status,
    technicalNotes = technicalNotes.orNull(),
    lastMaintenanceOn = lastMaintenanceOn?.toIso(),
)

private fun CustomerResponse.toDomain() = Customer(
    id = id,
    number = number,
    name = name,
    taxNumber = taxNumber,
    billingAddress = billingAddress.toDomain(),
    mainContact = Contact(mainContact.name, null, mainContact.phone, mainContact.email),
    additionalContacts = additionalContacts.map { Contact(it.name, it.role, it.phone, it.email) },
    status = status,
    adminNotes = adminNotes,
    reportEmailConsent = reportEmailConsent,
    dataProcessingConsent = dataProcessingConsent,
    audit = AuditInfo(Instant.parse(createdAt), createdBy.toDomain(), Instant.parse(updatedAt), updatedBy.toDomain()),
    installations = installations.map {
        InstallationSummary(it.id, it.name, it.address.toDomain(), it.periodicity, it.plannedMonth, it.status, it.building, it.block, it.floor, it.zone)
    },
)

private fun InstallationResponse.toDomain() = Installation(
    id = id,
    customerId = customer.id,
    customerName = customer.name,
    customerStatus = customer.status,
    name = name,
    address = address.toDomain(),
    building = building,
    block = block,
    floor = floor,
    zone = zone,
    latitude = latitude,
    longitude = longitude,
    accessInstructions = accessInstructions,
    siteContactName = siteContactName,
    siteContactPhone = siteContactPhone,
    periodicity = periodicity,
    plannedMonth = plannedMonth,
    usualTechnician = usualTechnician?.toDomain(),
    status = status,
    technicalNotes = technicalNotes,
    audit = AuditInfo(Instant.parse(createdAt), createdBy.toDomain(), Instant.parse(updatedAt), updatedBy.toDomain()),
    lastMaintenanceOn = lastMaintenanceOn?.let(CalendarDate::parseIso),
    nextMaintenance = nextMaintenance?.toDomain(),
)
