package com.ricardofrango.firebook.presentation.visit

import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitPreparation

/** The step of starting a maintenance: the preparation summary, then the opening form. */
enum class StartStep { PREPARE, OPEN }

/** Groups of the preparation summary that can be expanded to their extinguishers. */
enum class PlanGroup { ANNUAL, CHARGES, HYDRAULIC_TESTS, NEW }

sealed interface VisitStartUiState {
    data object Loading : VisitStartUiState
    data class Error(val error: LoadError) : VisitStartUiState

    /**
     * [charges] and [hydraulicTests] are the forecasts kept after "Corrigir" ([correcting] shows a checkbox per
     * extinguisher). [contactsConfirmed] is "Confirmar" on the contacts.
     */
    data class Content(
        val preparation: VisitPreparation,
        val step: StartStep = StartStep.PREPARE,
        val expanded: Set<PlanGroup> = emptySet(),
        val correcting: Boolean = false,
        val charges: Set<String> = preparation.charges.map { it.id }.toSet(),
        val hydraulicTests: Set<String> = preparation.hydraulicTests.map { it.id }.toSet(),
        val workshopId: String? = preparation.workshops.firstOrNull()?.id,
        val contactsConfirmed: Boolean = false,
        val opening: Boolean = false,
        val error: VisitError? = null,
    ) : VisitStartUiState
}
