package com.ricardofrango.firebook.extinguishers.data

import com.ricardofrango.firebook.auth.data.UsersTable
import com.ricardofrango.firebook.customers.data.InstallationsTable
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

// Exposed mappings of the tables created by V5__extinguishers.sql. Flyway migrations remain the only place the
// schema is defined or changed; these objects only describe it.

object ExtinguishersTable : Table("extinguishers") {
    val id = javaUUID("id")
    val installationId = javaUUID("installation_id").references(InstallationsTable.id)
    val number = text("number")
    val registryNumber = text("registry_number").nullable()
    val serialNumber = text("serial_number").nullable()
    val brand = text("brand").nullable()
    val agent = text("agent")
    val agentDescription = text("agent_description").nullable()
    val capacity = decimal("capacity", 8, 2).nullable()
    val capacityUnit = text("capacity_unit").nullable()
    val pressureBar = decimal("pressure_bar", 6, 2).nullable()
    val tareKg = decimal("tare_kg", 8, 2).nullable()
    val nominalChargeKg = decimal("nominal_charge_kg", 8, 2).nullable()
    val expectedWeightKg = decimal("expected_weight_kg", 8, 2).nullable()
    val manufacturedOn = date("manufactured_on").nullable()
    val inServiceOn = date("in_service_on").nullable()
    val lastHydraulicTestOn = date("last_hydraulic_test_on").nullable()
    val lastChargeOn = date("last_charge_on").nullable()
    val building = text("building").nullable()
    val block = text("block").nullable()
    val floor = text("floor").nullable()
    val zone = text("zone").nullable()
    val locationDetail = text("location_detail").nullable()
    val notes = text("notes").nullable()
    val registryStatus = text("registry_status")
    val replacesId = javaUUID("replaces_id").nullable()
    val replacedById = javaUUID("replaced_by_id").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val createdBy = javaUUID("created_by").references(UsersTable.id)
    val updatedAt = timestampWithTimeZone("updated_at")
    val updatedBy = javaUUID("updated_by").references(UsersTable.id)

    override val primaryKey = PrimaryKey(id)
}

object ExtinguisherEventsTable : Table("extinguisher_events") {
    val id = javaUUID("id")
    val extinguisherId = javaUUID("extinguisher_id").references(ExtinguishersTable.id)
    val type = text("type")
    val reason = text("reason").nullable()
    val fromInstallationId = javaUUID("from_installation_id").nullable()
    val toInstallationId = javaUUID("to_installation_id").nullable()
    val relatedExtinguisherId = javaUUID("related_extinguisher_id").nullable()
    val occurredAt = timestampWithTimeZone("occurred_at")
    val occurredBy = javaUUID("occurred_by").references(UsersTable.id)

    override val primaryKey = PrimaryKey(id)
}
