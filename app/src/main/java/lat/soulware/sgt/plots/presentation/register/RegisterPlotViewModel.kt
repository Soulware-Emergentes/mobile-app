package lat.soulware.sgt.plots.presentation.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import lat.soulware.sgt.beneficiaries.application.FindBeneficiary
import lat.soulware.sgt.beneficiaries.domain.model.Beneficiary
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.plots.application.CheckCrossings
import lat.soulware.sgt.plots.application.CrossingCheck
import lat.soulware.sgt.plots.application.LoadStationFile
import lat.soulware.sgt.plots.application.PlotLookup
import lat.soulware.sgt.plots.application.RegisterPlot
import lat.soulware.sgt.plots.application.StationFileLoad
import lat.soulware.sgt.plots.domain.model.NewPlot
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import lat.soulware.sgt.plots.domain.model.RegistrationResult
import lat.soulware.sgt.plots.domain.model.StationFile
import lat.soulware.sgt.plots.domain.model.UtmZone
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Registering a plot, in four steps: its beneficiary, its total station file, a look at it on the
 * map, and a last review before sending it. Until sgt confirms the registration, the plot is a draft
 * held here only, which no step loses going back and forth; a refusal leaves it as it was, to fix.
 */
class RegisterPlotViewModel(
    private val findBeneficiary: FindBeneficiary,
    private val plotLookup: PlotLookup,
    private val loadStationFile: LoadStationFile,
    private val checkCrossings: CheckCrossings,
    private val registerPlot: RegisterPlot,
) : ViewModel() {

    private val state = MutableStateFlow(RegisterPlotState())
    val uiState: StateFlow<RegisterPlotState> = state.asStateFlow()

    private var beneficiaryJob: Job? = null
    private var fileJob: Job? = null
    private var crossingJob: Job? = null

    // Step 1: the beneficiary

    fun onDocumentTypeChange(type: LegalDocumentType) {
        beneficiaryJob?.cancel()
        state.update {
            it.copy(documentType = type, documentNumber = it.documentNumber.take(type.maxLength), beneficiary = BeneficiaryCheck.NotChecked, showFormatError = false)
        }
    }

    fun onDocumentNumberChange(number: String) {
        beneficiaryJob?.cancel()
        state.update {
            it.copy(documentNumber = number, beneficiary = BeneficiaryCheck.NotChecked, showFormatError = false)
        }
    }

    fun validateBeneficiary() {
        val document = state.value.document
        if (!document.isComplete) {
            state.update { it.copy(showFormatError = true) }
            return
        }
        beneficiaryJob?.cancel()
        state.update { it.copy(beneficiary = BeneficiaryCheck.Checking, showFormatError = false) }
        beneficiaryJob = viewModelScope.launch {
            val check = when (val found = findBeneficiary(document)) {
                is Outcome.Success -> found.value?.let { beneficiary ->
                    when (val owned = plotLookup.hasPlot(document)) {
                        is Outcome.Success -> if (owned.value) {
                            BeneficiaryCheck.AlreadyRegistered
                        } else {
                            BeneficiaryCheck.Eligible(beneficiary)
                        }
                        is Outcome.Failure -> BeneficiaryCheck.PlotRegistryUnavailable
                    }
                } ?: BeneficiaryCheck.NotFound
                is Outcome.Failure -> BeneficiaryCheck.Unavailable(found.reason)
            }
            state.update { if (it.document == document) it.copy(beneficiary = check) else it }
        }
    }

    fun changeDocument() = state.update { it.copy(beneficiary = BeneficiaryCheck.NotChecked) }

    // Step 2: the total station file

    fun onFilePicked(reference: String) {
        fileJob?.cancel()
        crossingJob?.cancel()
        state.update { it.copy(file = FileState.Reading, crossing = CrossingState.NotChecked, refusedFor = emptySet(), submission = Submission.Idle) }
        fileJob = viewModelScope.launch {
            val load = loadStationFile(reference)
            state.update {
                it.copy(file = if (load is StationFileLoad.Loaded) FileState.Loaded(load.file) else FileState.Rejected(load))
            }
        }
    }

    // Step 3: the plot on the map

    fun checkCrossings() {
        val file = (state.value.file as? FileState.Loaded)?.file ?: return
        crossingJob?.cancel()
        state.update { it.copy(crossing = CrossingState.Checking) }
        crossingJob = viewModelScope.launch {
            val check = checkCrossings(file.perimeter, state.value.utmZone)
            state.update { if (it.file == FileState.Loaded(file)) it.copy(crossing = CrossingState.Checked(check)) else it }
        }
    }

    // Moving through the steps

    fun next() {
        val current = state.value
        if (!current.canContinue) return
        when (current.step) {
            WizardStep.BENEFICIARY -> state.update { it.copy(step = WizardStep.SURVEY) }
            WizardStep.SURVEY -> {
                state.update { it.copy(step = WizardStep.MAP) }
                if (current.crossing == CrossingState.NotChecked) checkCrossings()
            }
            WizardStep.MAP -> state.update { it.copy(step = WizardStep.REVIEW, submission = Submission.Idle) }
            WizardStep.REVIEW -> register()
            WizardStep.DONE -> Unit
        }
    }

    /** @return whether there was a step to go back to; false on the first, to leave the wizard */
    fun back(): Boolean {
        val previous = when (state.value.step) {
            WizardStep.BENEFICIARY, WizardStep.DONE -> return false
            WizardStep.SURVEY -> WizardStep.BENEFICIARY
            WizardStep.MAP -> WizardStep.SURVEY
            WizardStep.REVIEW -> if (state.value.submission == Submission.Sending) return true else WizardStep.MAP
        }
        state.update { it.copy(step = previous) }
        return true
    }

    /** Throws the plot just registered away, and starts a new one. */
    fun startOver() {
        listOf(beneficiaryJob, fileJob, crossingJob).forEach { it?.cancel() }
        state.value = RegisterPlotState()
    }

    // Step 4: sending it

    private fun register() {
        val current = state.value
        val beneficiary = (current.beneficiary as? BeneficiaryCheck.Eligible)?.beneficiary ?: return
        val file = (current.file as? FileState.Loaded)?.file ?: return
        state.update { it.copy(submission = Submission.Sending) }
        viewModelScope.launch {
            when (val result = registerPlot(NewPlot(beneficiary.document, current.utmZone, file.perimeter))) {
                is RegistrationResult.Registered -> state.update {
                    it.copy(submission = Submission.Idle, step = WizardStep.DONE, registered = result.plot)
                }
                is RegistrationResult.Overlapping -> {
                    // sgt has the final say: back to the map, the plots it named drawn in red.
                    state.update {
                        it.copy(submission = Submission.Idle, step = WizardStep.MAP, refusedFor = result.plotIds.toSet())
                    }
                    checkCrossings()
                }
                RegistrationResult.BeneficiaryAlreadyHasPlot -> state.update {
                    it.copy(
                        beneficiary = BeneficiaryCheck.AlreadyRegistered,
                        submission = Submission.Idle,
                        step = WizardStep.BENEFICIARY,
                    )
                }
                is RegistrationResult.Failed -> state.update { it.copy(submission = Submission.Failed(result.reason)) }
            }
        }
    }
}

enum class WizardStep(val number: Int) {
    BENEFICIARY(1),
    SURVEY(2),
    MAP(3),
    REVIEW(4),
    DONE(4);

    companion object {
        const val COUNT = 4
    }
}

/** Whether the document belongs to a beneficiary who can register a plot. */
sealed interface BeneficiaryCheck {
    data object NotChecked : BeneficiaryCheck
    data object Checking : BeneficiaryCheck
    data class Eligible(val beneficiary: Beneficiary) : BeneficiaryCheck
    data object NotFound : BeneficiaryCheck
    data object AlreadyRegistered : BeneficiaryCheck
    data class Unavailable(val reason: FailureReason) : BeneficiaryCheck
    data object PlotRegistryUnavailable : BeneficiaryCheck
}

sealed interface FileState {
    data object None : FileState
    data object Reading : FileState
    data class Loaded(val file: StationFile) : FileState
    data class Rejected(val load: StationFileLoad) : FileState
}

sealed interface CrossingState {
    data object NotChecked : CrossingState
    data object Checking : CrossingState
    data class Checked(val check: CrossingCheck) : CrossingState
}

sealed interface Submission {
    data object Idle : Submission
    data object Sending : Submission
    data class Failed(val reason: FailureReason) : Submission
}

/**
 * The plot being registered.
 *
 * @property refusedFor the registered plots sgt refused this perimeter for overlapping; empty
 *                      until it does, and again once another file is picked
 */
data class RegisterPlotState(
    val step: WizardStep = WizardStep.BENEFICIARY,
    val documentType: LegalDocumentType = LegalDocumentType.DNI,
    val documentNumber: String = "",
    val showFormatError: Boolean = false,
    val beneficiary: BeneficiaryCheck = BeneficiaryCheck.NotChecked,
    val file: FileState = FileState.None,
    val utmZone: UtmZone = UtmZone.DEFAULT,
    val crossing: CrossingState = CrossingState.NotChecked,
    val refusedFor: Set<String> = emptySet(),
    val submission: Submission = Submission.Idle,
    val registered: RegisteredPlot? = null,
) {
    val document: LegalDocument get() = LegalDocument(documentType, documentNumber)

    val stationFile: StationFile? get() = (file as? FileState.Loaded)?.file

    /** The registered plots to draw in red: those the draft looks like it crosses, and those sgt named. */
    val crossedIds: Set<String>
        get() = ((crossing as? CrossingState.Checked)?.check as? CrossingCheck.Done)?.crossedIds.orEmpty() + refusedFor

    /** Whether anything was entered that leaving would lose. */
    val hasDraft: Boolean get() = documentNumber.isNotEmpty() || file != FileState.None

    val canContinue: Boolean
        get() = when (step) {
            WizardStep.BENEFICIARY -> beneficiary is BeneficiaryCheck.Eligible
            WizardStep.SURVEY -> file is FileState.Loaded
            WizardStep.MAP -> crossing is CrossingState.Checked && refusedFor.isEmpty()
            WizardStep.REVIEW -> submission != Submission.Sending
            WizardStep.DONE -> false
        }
}
