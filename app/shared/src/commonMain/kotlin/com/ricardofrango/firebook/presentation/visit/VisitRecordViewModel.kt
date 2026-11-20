package com.ricardofrango.firebook.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.ConditionCode
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.CorrectVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.Rejection
import com.ricardofrango.firebook.visits.domain.SaveVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.domain.allChecksYes
import com.ricardofrango.firebook.presentation.common.formatDecimal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * One extinguisher of a visit: measures, the 13 verifications, installation conditions, operation and result, and
 * rejection reasons, or a quick outcome. "Guardar e seguinte" saves and moves to the next step; after the last one,
 * [done] says which extinguisher comes next. [onSaved] tells the list beside it on wide screens.
 *
 * With [canCorrect] (coordinators and administrators) and a submitted visit, it corrects the record instead: every
 * step at once, saved with a reason ([saveCorrection]).
 */
class VisitRecordViewModel(
    private val visitId: String,
    private val extinguisherId: String,
    private val getVisitUseCase: GetVisitUseCase,
    private val saveRecordUseCase: SaveVisitRecordUseCase,
    private val correctRecordUseCase: CorrectVisitRecordUseCase,
    private val canCorrect: Boolean = false,
    private val clock: Clock = Clock.System,
) : ViewModel() {

    private val _uiState = MutableStateFlow<VisitRecordUiState>(VisitRecordUiState.Loading)
    val uiState: StateFlow<VisitRecordUiState> = _uiState.asStateFlow()

    private val _done = MutableStateFlow<RecordDone?>(null)
    val done: StateFlow<RecordDone?> = _done.asStateFlow()

    var onSaved: (Visit) -> Unit = {}

    init {
        load()
    }

    fun load() {
        _uiState.value = VisitRecordUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = getVisitUseCase(visitId)) {
                is LoadResult.Loaded -> start(result.value) ?: VisitRecordUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NotFound -> VisitRecordUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> VisitRecordUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> VisitRecordUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    private fun start(visit: Visit): VisitRecordUiState.Content? {
        val extinguisher = visit.extinguishers.firstOrNull { it.id == extinguisherId } ?: return null
        // Nothing recorded yet: start with what was planned for it, which is usually what gets done
        val draft = if (extinguisher.status == VisitExtinguisherStatus.PLANNED && extinguisher.record.operations.isEmpty()) {
            extinguisher.record.copy(operations = extinguisher.plannedOperations)
        } else {
            extinguisher.record
        }
        return VisitRecordUiState.Content(visit, extinguisherId, draft, MeasureTexts.of(extinguisher.record), canCorrect = canCorrect)
    }

    /**
     * The visit as changed elsewhere (an extinguisher added from the list beside it on wide screens): keeps what is on
     * screen for this extinguisher.
     */
    fun visitChanged(visit: Visit) = update { state ->
        if (visit.id == visitId && visit.extinguishers.any { it.id == extinguisherId }) state.copy(visit = visit) else state
    }

    fun doneHandled() {
        _done.value = null
    }

    fun goTo(step: RecordStep) = update { it.copy(step = step) }

    /** Back one step; false on the first, so the screen can leave. */
    fun previousStep(): Boolean {
        val state = _uiState.value as? VisitRecordUiState.Content ?: return false
        val index = state.steps.indexOf(state.step)
        if (index <= 0) return false
        _uiState.value = state.copy(step = state.steps[index - 1])
        return true
    }

    fun updateMeasures(change: (MeasureTexts) -> MeasureTexts) = update { it.copy(measures = change(it.measures)) }

    /** "Igual ao anterior": the previous visit's value. */
    fun copyPrevious(field: MeasureField) = update { state ->
        val previous = state.extinguisher.previous ?: return@update state
        val m = state.measures
        val copied = when (field) {
            MeasureField.PRESSURE -> m.copy(pressureBar = previous.pressureBar?.let(::formatDecimal).orEmpty())
            MeasureField.WEIGHT -> m.copy(finalWeightKg = previous.finalWeightKg?.let(::formatDecimal).orEmpty())
            MeasureField.POWDER_BATCH -> m.copy(powderBatch = previous.powderBatch.orEmpty())
        }
        state.copy(measures = copied)
    }

    fun setCheck(code: CheckCode, value: CheckValue) = updateDraft { it.copy(checks = it.checks + (code to value)) }

    /** "Tudo S". */
    fun allChecksYes() = updateDraft { it.allChecksYes() }

    fun setCondition(code: ConditionCode, value: CheckValue) = updateDraft { it.copy(conditions = it.conditions + (code to value)) }

    fun setConditionsNote(note: String) = updateDraft { it.copy(conditionsNote = note) }

    fun toggleOperation(operation: VisitOperation) =
        updateDraft { it.copy(operations = if (operation in it.operations) it.operations - operation else it.operations + operation) }

    fun setReplacedParts(text: String) = updateDraft { it.copy(replacedParts = text) }

    fun setObservations(text: String) = updateDraft { it.copy(observations = text) }

    fun setResult(result: VisitResult) = update { state ->
        if (result == VisitResult.APPROVED && state.approveBlocked) return@update state
        state.copy(draft = state.draft.copy(result = result, outcome = null, replacedById = null), error = null)
    }

    fun addRejection(reasonCode: String) = updateDraft { draft ->
        val reason = currentVisit()?.rejectionReasons?.firstOrNull { it.code == reasonCode }
        draft.copy(rejections = draft.rejections + Rejection(reasonCode, component = reason?.component))
    }

    fun updateRejection(index: Int, change: (Rejection) -> Rejection) =
        updateDraft { draft -> draft.copy(rejections = draft.rejections.mapIndexed { i, r -> if (i == index) change(r) else r }) }

    fun removeRejection(index: Int) = updateDraft { draft -> draft.copy(rejections = draft.rejections.filterIndexed { i, _ -> i != index }) }

    fun setOperationalOnSite(operational: Boolean) = updateDraft { it.copy(operationalOnSite = operational) }

    /**
     * A quick outcome instead of verifying ("Não encontrado", "Inacessível", "Retirado para oficina", or "Substituir
     * por outro" with [replacedById]); saved at once, then on to the next extinguisher.
     */
    fun quickOutcome(outcome: QuickOutcome, replacedById: String? = null) {
        val state = _uiState.value as? VisitRecordUiState.Content ?: return
        val record = state.draft.copy(outcome = outcome, replacedById = replacedById, result = null, rejections = emptyList(), operationalOnSite = null)
        _uiState.value = state.copy(draft = record)
        save(finish = true)
    }

    /** "Guardar e seguinte" on phones: save, then the next step, or the next extinguisher after the last step. */
    fun saveAndNext() = save(finish = (_uiState.value as? VisitRecordUiState.Content)?.isLastStep == true)

    /** "Guardar e seguinte" beside the list on wide screens, where every step is on screen: save, then the next one. */
    fun saveAll() = save(finish = true)

    /** "Tentar enviar agora" after a save that could not reach the server. */
    fun retrySave() = save(finish = false)

    private fun save(finish: Boolean) {
        val state = _uiState.value as? VisitRecordUiState.Content ?: return
        // A submitted visit changes only through a correction with its reason
        if (state.saving || state.visit.status != VisitStatus.IN_PROGRESS) return
        if (!state.measures.valid) {
            _uiState.value = state.copy(step = RecordStep.MEASURES)
            return
        }
        val record = state.record
        val changed = record != state.extinguisher.record || state.unsent
        if (!changed) {
            advance(state, finish)
            return
        }
        _uiState.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            when (val result = saveRecordUseCase(state.visit, extinguisherId, record)) {
                is VisitChangeResult.Changed -> {
                    onSaved(result.visit)
                    val saved = state.copy(visit = result.visit, saving = false, savedAt = clock.now(), unsent = false)
                    // Keep what is on screen; only the server's copy changed
                    advance(saved, finish)
                }
                is VisitChangeResult.Failed -> {
                    val unsent = result.error == VisitError.NO_CONNECTION
                    _uiState.value = (_uiState.value as? VisitRecordUiState.Content)?.copy(saving = false, unsent = unsent, error = result.error) ?: return@launch
                }
            }
        }
    }

    /** True when what is on screen differs from what is saved, so a correction has something to save. */
    fun hasChanges(): Boolean = (_uiState.value as? VisitRecordUiState.Content)?.let { it.measures.valid && it.record != it.extinguisher.record } == true

    /** "Guardar correção" on a submitted visit, with its [reason]; then back to the visit being validated. */
    fun saveCorrection(reason: String) {
        val state = _uiState.value as? VisitRecordUiState.Content ?: return
        if (state.saving || !state.correcting || !state.editable) return
        if (!state.measures.valid) return
        _uiState.value = state.copy(saving = true, error = null)
        viewModelScope.launch {
            when (val result = correctRecordUseCase(state.visit, extinguisherId, state.record, reason)) {
                is VisitChangeResult.Changed -> {
                    onSaved(result.visit)
                    _uiState.value = state.copy(visit = result.visit, saving = false, savedAt = clock.now())
                    _done.value = RecordDone.BackToList
                }
                is VisitChangeResult.Failed ->
                    _uiState.value = (_uiState.value as? VisitRecordUiState.Content)?.copy(saving = false, error = result.error) ?: return@launch
            }
        }
    }

    private fun advance(state: VisitRecordUiState.Content, finish: Boolean) {
        if (!finish) {
            val next = state.steps.getOrNull(state.steps.indexOf(state.step) + 1)
            _uiState.value = if (next != null) state.copy(step = next) else state
            return
        }
        _uiState.value = state
        val list = state.visit.extinguishers
        val index = list.indexOfFirst { it.id == extinguisherId }
        val next = (list.drop(index + 1) + list.take(index)).firstOrNull { it.status.pending && it.id != extinguisherId }
        _done.value = next?.let { RecordDone.Next(it.id) } ?: RecordDone.BackToList
    }

    private fun currentVisit(): Visit? = (_uiState.value as? VisitRecordUiState.Content)?.visit

    private fun updateDraft(change: (VisitRecord) -> VisitRecord) = update { it.copy(draft = change(it.draft), error = null) }

    private fun update(change: (VisitRecordUiState.Content) -> VisitRecordUiState.Content) {
        (_uiState.value as? VisitRecordUiState.Content)?.let { _uiState.value = change(it) }
    }
}

/** Measures with an "Igual ao anterior" shortcut. */
enum class MeasureField { PRESSURE, WEIGHT, POWDER_BATCH }
