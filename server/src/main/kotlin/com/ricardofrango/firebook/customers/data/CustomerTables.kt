package com.ricardofrango.firebook.customers.data

import com.ricardofrango.firebook.auth.data.UsersTable
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

// Exposed mappings of the tables created by V4__customers_and_installations.sql. Flyway migrations remain the
// only place the schema is defined or changed; these objects only describe it.

object CustomersTable : Table("customers") {
    val id = javaUUID("id")
    val number = text("number")
    val name = text("name")
    val taxNumber = text("tax_number").nullable()
    val billingAddress = text("billing_address").nullable()
    val billingPostalCode = text("billing_postal_code").nullable()
    val billingCity = text("billing_city").nullable()
    val billingMunicipality = text("billing_municipality").nullable()
    val billingDistrict = text("billing_district").nullable()
    val contactName = text("contact_name").nullable()
    val contactPhone = text("contact_phone").nullable()
    val contactEmail = text("contact_email").nullable()
    val status = text("status")
    val adminNotes = text("admin_notes").nullable()
    val reportEmailConsent = bool("report_email_consent")
    val dataProcessingConsent = bool("data_processing_consent")
    val createdAt = timestampWithTimeZone("created_at")
    val createdBy = javaUUID("created_by").references(UsersTable.id)
    val updatedAt = timestampWithTimeZone("updated_at")
    val updatedBy = javaUUID("updated_by").references(UsersTable.id)

    override val primaryKey = PrimaryKey(id)
}

object CustomerContactsTable : Table("customer_contacts") {
    val id = javaUUID("id")
    val customerId = javaUUID("customer_id").references(CustomersTable.id)
    val position = integer("position")
    val name = text("name")
    val role = text("role").nullable()
    val phone = text("phone").nullable()
    val email = text("email").nullable()

    override val primaryKey = PrimaryKey(id)
}

object InstallationsTable : Table("installations") {
    val id = javaUUID("id")
    val customerId = javaUUID("customer_id").references(CustomersTable.id)
    val name = text("name")
    val address = text("address").nullable()
    val postalCode = text("postal_code").nullable()
    val city = text("city").nullable()
    val municipality = text("municipality").nullable()
    val district = text("district").nullable()
    val building = text("building").nullable()
    val block = text("block").nullable()
    val floor = text("floor").nullable()
    val zone = text("zone").nullable()
    val latitude = double("latitude").nullable()
    val longitude = double("longitude").nullable()
    val accessInstructions = text("access_instructions").nullable()
    val siteContactName = text("site_contact_name").nullable()
    val siteContactPhone = text("site_contact_phone").nullable()
    val periodicity = text("periodicity")
    val plannedMonth = integer("planned_month").nullable()
    val usualTechnicianId = javaUUID("usual_technician_id").references(UsersTable.id).nullable()
    val status = text("status")
    val technicalNotes = text("technical_notes").nullable()
    val lastMaintenanceOn = date("last_maintenance_on").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val createdBy = javaUUID("created_by").references(UsersTable.id)
    val updatedAt = timestampWithTimeZone("updated_at")
    val updatedBy = javaUUID("updated_by").references(UsersTable.id)

    override val primaryKey = PrimaryKey(id)
}
