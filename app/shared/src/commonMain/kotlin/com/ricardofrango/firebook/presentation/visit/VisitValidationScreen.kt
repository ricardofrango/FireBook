package com.ricardofrango.firebook.presentation.visit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.timeInPortugal
import com.ricardofrango.firebook.presentation.common.IconChip
import com.ricardofrango.firebook.presentation.components.ReportCard
import com.ricardofrango.firebook.presentation.components.ReportOpenState
import com.ricardofrango.firebook.presentation.components.rememberReportOpening
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.HintText
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitSummary
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.extinguisher_number
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.nav_home
import firebook.app.shared.generated.resources.review_correction_by
import firebook.app.shared.generated.resources.review_date
import firebook.app.shared.generated.resources.review_date_time
import firebook.app.shared.generated.resources.review_error_validate
import firebook.app.shared.generated.resources.review_extinguishers_hint
import firebook.app.shared.generated.resources.review_extinguishers_hint_validated
import firebook.app.shared.generated.resources.review_no_corrections
import firebook.app.shared.generated.resources.review_section_corrections
import firebook.app.shared.generated.resources.review_section_extinguishers
import firebook.app.shared.generated.resources.review_section_signatures
import firebook.app.shared.generated.resources.review_section_summary
import firebook.app.shared.generated.resources.review_signature_coordinator
import firebook.app.shared.generated.resources.review_signature_none
import firebook.app.shared.generated.resources.review_signature_of
import firebook.app.shared.generated.resources.review_submitted_at
import firebook.app.shared.generated.resources.review_technician
import firebook.app.shared.generated.resources.review_title
import firebook.app.shared.generated.resources.review_title_validated
import firebook.app.shared.generated.resources.review_validate
import firebook.app.shared.generated.resources.review_validate_hint
import firebook.app.shared.generated.resources.review_validated_by
import firebook.app.shared.generated.resources.review_validated_message
import firebook.app.shared.generated.resources.review_workshop
import firebook.app.shared.generated.resources.validation_empty
import firebook.app.shared.generated.resources.validation_empty_hint
import firebook.app.shared.generated.resources.validation_error_load
import firebook.app.shared.generated.resources.validation_row_corrections_one
import firebook.app.shared.generated.resources.validation_row_corrections_other
import firebook.app.shared.generated.resources.validation_row_counts
import firebook.app.shared.generated.resources.validation_row_date
import firebook.app.shared.generated.resources.validation_row_technician
import firebook.app.shared.generated.resources.validation_subtitle_none
import firebook.app.shared.generated.resources.validation_subtitle_one
import firebook.app.shared.generated.resources.validation_subtitle_other
import firebook.app.shared.generated.resources.validation_title
import firebook.app.shared.generated.resources.visit_awaiting_validation
import firebook.app.shared.generated.resources.visit_error_load
import firebook.app.shared.generated.resources.visit_error_not_found
import firebook.app.shared.generated.resources.visit_installation_line
import firebook.app.shared.generated.resources.visit_signature_customer
import firebook.app.shared.generated.resources.visit_signature_coordinator_technician
import firebook.app.shared.generated.resources.visit_signature_technician
import firebook.app.shared.generated.resources.visit_signature_technician_in_charge
import firebook.app.shared.generated.resources.visit_validated
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/**
 * "Validação de manutenções", for coordinators and administrators: the visits submitted and not yet validated, oldest
 * first. A visit opens its review ([onOpen]).
 */
@Composable
fun VisitValidationScreen(viewModel: VisitValidationViewModel, onBack: () -> Unit, onOpen: (visitId: String) -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.load(quietly = true) }
    val wide = LocalWideLayout.current
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) DetailsTopBar(stringResource(Res.string.validation_title), stringResource(Res.string.action_back), onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (wide) {
                BackLink(stringResource(Res.string.nav_home), onBack)
                Text(stringResource(Res.string.validation_title), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            val column = if (wide) Modifier.widthIn(max = 860.dp) else Modifier
            Column(modifier = column, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (val state = uiState) {
                    VisitValidationUiState.Loading -> repeat(3) { SkeletonBlock(112.dp, Modifier.fillMaxWidth()) }
                    is VisitValidationUiState.Error -> LoadErrorState(
                        icon = if (state.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                        title = stringResource(Res.string.validation_error_load),
                        message = stringResource(if (state.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                        retryText = stringResource(Res.string.action_retry),
                        onRetry = { viewModel.load() },
                    )
                    is VisitValidationUiState.Content -> {
                        val count = state.visits.size
                        Text(
                            when (count) {
                                0 -> stringResource(Res.string.validation_subtitle_none)
                                1 -> stringResource(Res.string.validation_subtitle_one)
                                else -> stringResource(Res.string.validation_subtitle_other, count)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        if (count == 0) {
                            VisitCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    IconBadge(FireBookIcons.Check, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(stringResource(Res.string.validation_empty), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(stringResource(Res.string.validation_empty_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                                }
                            }
                        }
                        state.visits.forEach { visit -> ValidationRow(visit) { onOpen(visit.id) } }
                    }
                }
            }
        }
    }
}

/** The customer and installation, who did the visit and when, and how it went. */
@Composable
private fun ValidationRow(visit: VisitSummary, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, MaterialTheme.shapes.large)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(visit.installation.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(stringResource(Res.string.visit_installation_line, visit.installation.customerName, visit.installation.customerNumber), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text(
                stringResource(Res.string.validation_row_technician, visit.technician.name) + " · " +
                    stringResource(Res.string.validation_row_date, visit.visitDate.format(), timeInPortugal(visit.submittedAt), CalendarDate.inPortugal(visit.submittedAt).format()),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Text(
                stringResource(Res.string.validation_row_counts, visit.extinguisherCount, visit.approved, visit.rejected, visit.notVerified),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface,
            )
            if (visit.corrections > 0) {
                Text(
                    if (visit.corrections == 1) stringResource(Res.string.validation_row_corrections_one) else stringResource(Res.string.validation_row_corrections_other, visit.corrections),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/**
 * A submitted visit under review: who did it and when, how it went, each extinguisher ([onOpenExtinguisher] shows its
 * record, where it can be corrected), the corrections so far, the signatures, and "Validar manutenção". Once
 * validated it only shows.
 */
@Composable
fun VisitReviewScreen(viewModel: VisitReviewViewModel, onBack: () -> Unit, onOpenExtinguisher: (extinguisherId: String) -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.load(quietly = true) }
    val wide = LocalWideLayout.current
    val content = uiState as? VisitReviewUiState.Content
    val reportState by viewModel.reportOpening.state.collectAsStateWithLifecycle()
    val openReport = rememberReportOpening(viewModel.reportOpening)
    var confirm by remember { mutableStateOf(false) }
    val title = stringResource(if (content?.visit?.status == VisitStatus.VALIDATED) Res.string.review_title_validated else Res.string.review_title)

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) DetailsTopBar(title, stringResource(Res.string.action_back), onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (wide) {
                BackLink(stringResource(Res.string.validation_title), onBack)
                Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            val column = if (wide) Modifier.widthIn(max = 860.dp) else Modifier
            Column(modifier = column, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (val state = uiState) {
                    VisitReviewUiState.Loading -> {
                        SkeletonBlock(120.dp, Modifier.fillMaxWidth())
                        repeat(3) { SkeletonBlock(72.dp, Modifier.fillMaxWidth()) }
                    }
                    is VisitReviewUiState.Error -> LoadErrorState(
                        icon = if (state.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                        title = stringResource(if (state.error == LoadError.NOT_FOUND) Res.string.visit_error_not_found else Res.string.visit_error_load),
                        message = stringResource(if (state.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                        retryText = if (state.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
                        onRetry = { viewModel.load() },
                    )
                    is VisitReviewUiState.Content -> Review(state, reportState, openReport, onOpenExtinguisher)
                }
            }
        }
        if (content != null && content.canValidate) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = if (wide) 48.dp else 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                content.error?.let { ErrorAlert(stringResource(if (it == com.ricardofrango.firebook.visits.domain.VisitError.NOT_SUBMITTED) it.message() else Res.string.review_error_validate), icon = it.icon()) }
                PrimaryButton(
                    stringResource(Res.string.review_validate),
                    onClick = { confirm = true },
                    loading = content.validating,
                    loadingDescription = stringResource(Res.string.loading),
                    modifier = if (wide) Modifier.widthIn(min = 240.dp) else Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (confirm && content != null) {
        ValidateVisitDialog(working = false, onDismiss = { confirm = false }) {
            confirm = false
            viewModel.validate()
        }
    }
}

@Composable
private fun ColumnScope.Review(
    state: VisitReviewUiState.Content,
    reportState: ReportOpenState,
    openReport: (visitId: String, fileName: String) -> Unit,
    onOpenExtinguisher: (String) -> Unit,
) {
    val visit = state.visit
    val validated = visit.status == VisitStatus.VALIDATED
    if (state.justValidated) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium)
                .padding(12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(FireBookIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            Text(stringResource(Res.string.review_validated_message), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
    VisitCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(visit.installation.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
            Text(
                stringResource(Res.string.visit_installation_line, visit.installation.customerName, visit.installation.customerNumber),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(modifier = Modifier.padding(vertical = 4.dp)) {
                if (validated) {
                    IconChip(stringResource(Res.string.visit_validated), FireBookIcons.Check, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                } else {
                    IconChip(stringResource(Res.string.visit_awaiting_validation), FireBookIcons.Clock, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
            Fact(stringResource(Res.string.review_technician), visit.technician.name)
            Fact(stringResource(Res.string.review_date), visit.visitDate.format())
            Fact(stringResource(Res.string.review_workshop), listOfNotNull(visit.workshop.name, visit.workshop.licensePlate).joinToString(" · "))
            visit.submittedAt?.let { Fact(stringResource(Res.string.review_submitted_at), dateTime(it)) }
            val validatedAt = visit.validatedAt
            if (validatedAt != null) {
                Text(
                    stringResource(Res.string.review_validated_by, visit.validatedBy?.name.orEmpty(), CalendarDate.inPortugal(validatedAt).format(), timeInPortugal(validatedAt)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    SectionTitle(stringResource(Res.string.review_section_summary))
    VisitOutcomeSummary(visit)

    visit.report?.let { report -> ReportCard(report, reportState, onOpen = { openReport(report.visitId, report.fileName) }) }

    SectionTitle(stringResource(Res.string.review_section_extinguishers))
    Text(
        stringResource(if (validated) Res.string.review_extinguishers_hint_validated else Res.string.review_extinguishers_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    VisitCard(padding = 0.dp) {
        visit.extinguishers.forEachIndexed { index, e ->
            VisitExtinguisherRow(e, selected = false, divider = index < visit.extinguishers.lastIndex) { onOpenExtinguisher(e.id) }
        }
    }

    SectionTitle(stringResource(Res.string.review_section_corrections))
    VisitCard {
        if (visit.corrections.isEmpty()) {
            Text(stringResource(Res.string.review_no_corrections), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        }
        visit.corrections.forEachIndexed { index, correction ->
            Column(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp)) {
                Text(
                    stringResource(Res.string.extinguisher_number, correction.extinguisherNumber) + " · " + correction.reason,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(Res.string.review_correction_by, correction.correctedBy.name, CalendarDate.inPortugal(correction.correctedAt).format(), timeInPortugal(correction.correctedAt)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (index < visit.corrections.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }

    SectionTitle(stringResource(Res.string.review_section_signatures))
    visit.reviewSignatures().forEach { SignatureCard(stringResource(it.who.title()), it.name, it.signature) }
    if (!validated) HintText(stringResource(Res.string.review_validate_hint))
}

@Composable
private fun dateTime(instant: Instant): String = stringResource(Res.string.review_date_time, CalendarDate.inPortugal(instant).format(), timeInPortugal(instant))

/** "Técnico  Ana Mendes". */
@Composable
private fun Fact(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun ReviewSigner.title(): StringResource = when (this) {
    ReviewSigner.TECHNICIAN -> Res.string.visit_signature_technician
    ReviewSigner.TECHNICIAN_IN_CHARGE -> Res.string.visit_signature_technician_in_charge
    ReviewSigner.COORDINATOR -> Res.string.visit_signature_coordinator_technician
    ReviewSigner.ON_SITE_COORDINATOR -> Res.string.review_signature_coordinator
    ReviewSigner.CUSTOMER -> Res.string.visit_signature_customer
}

/** Who signed and the signature as drawn; "Sem assinatura" when there is none (the coordinator's is optional on site). */
@Composable
private fun SignatureCard(title: String, name: String?, path: String?) {
    VisitCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { heading() })
            if (!name.isNullOrBlank()) Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (path.isNullOrBlank()) {
                Text(stringResource(Res.string.review_signature_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                SignaturePad(
                    path = path,
                    onChange = {},
                    description = stringResource(Res.string.review_signature_of, name ?: title),
                    state = "",
                    modifier = Modifier.widthIn(max = 420.dp),
                    enabled = false,
                )
            }
        }
    }
}
