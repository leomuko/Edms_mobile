package com.edmsplus.mobile.feature.websignin.request

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.SignInRequestId
import com.edmsplus.mobile.core.domain.websignin.ApprovalOutcome
import com.edmsplus.mobile.core.domain.websignin.RequestStatus
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.feature.websignin.common.Confirmation
import com.edmsplus.mobile.feature.websignin.common.Feedback
import com.edmsplus.mobile.feature.websignin.common.Prompts
import com.edmsplus.mobile.feature.websignin.common.confirm
import com.edmsplus.mobile.feature.websignin.common.hasScreenLock
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The approval flow. Order on Approve is fixed: the two digits, then the device lock, then the repository.
 * Time comes from the request's own expiry and the injected clock on every [RequestAction.Tick], never from a
 * counter, so the screen is right after the app was in the background.
 */
internal class RequestViewModel(
    requestId: String,
    private val repository: WebSignInRepository,
    private val biometric: BiometricAuthenticator,
    private val clock: Clock,
) : ViewModel() {
    private val id = SignInRequestId(requestId)

    private data class Local(
        val now: Instant,
        val digits: String = "",
        val phase: RequestPhase = RequestPhase.Idle,
        val notice: RequestNotice? = null,
        val hasScreenLock: Boolean = true,
        val choosingDeny: Boolean = false,
    )

    private val local = MutableStateFlow(Local(now = clock.now(), hasScreenLock = biometric.hasScreenLock()))
    private val request = MutableStateFlow<LoadState<WebSignInRequest>>(LoadState.Loading)
    private var approveJob: Job? = null
    private var lockPromptOpen = false

    private val _effects = Channel<RequestEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val state: StateFlow<RequestUiState> = combine(request, local, ::derive)
        .stateIn(viewModelScope, SharingStarted.Eagerly, RequestUiState.Loading)

    init {
        viewModelScope.launch { repository.request(id).collect { request.value = it } }
    }

    fun onAction(action: RequestAction) {
        when (action) {
            RequestAction.Tick -> tick()
            is RequestAction.DigitsChanged -> local.update {
                if (it.phase != RequestPhase.Idle) it else it.copy(digits = action.text.filter(Char::isDigit).take(NUMBER_LENGTH), notice = null)
            }
            RequestAction.Approve -> approve()
            RequestAction.NotMeClicked -> local.update { if (it.phase == RequestPhase.Idle) it.copy(choosingDeny = true) else it }
            RequestAction.NotMeDismissed -> local.update { it.copy(choosingDeny = false) }
            RequestAction.JustDeny -> deny(report = false)
            RequestAction.DenyAndReport -> deny(report = true)
            RequestAction.RecheckScreenLock -> local.update { it.copy(hasScreenLock = biometric.hasScreenLock()) }
        }
    }

    private fun tick() {
        val now = clock.now()
        local.update { it.copy(now = now) }
        val current = (request.value as? LoadState.Content)?.value
        // Expiry while the lock prompt is open: close the prompt, nothing may be approved any more.
        if (current != null && now >= current.expiresAt && lockPromptOpen) approveJob?.cancel()
    }

    private fun approve() {
        val active = state.value as? RequestUiState.Active ?: return
        if (!active.canApprove || approveJob?.isActive == true) return
        local.update { it.copy(phase = RequestPhase.Approving, notice = null) }
        approveJob = viewModelScope.launch {
            try {
                lockPromptOpen = true
                val confirmation = try {
                    biometric.confirm(Prompts.APPROVE_TITLE, Prompts.APPROVE_SUBTITLE)
                } finally {
                    lockPromptOpen = false
                }
                if (confirmation != Confirmation.Confirmed) {
                    // The number and the request stay as they are.
                    local.update { it.copy(notice = confirmation.toNotice()) }
                    return@launch
                }
                val now = clock.now()
                local.update { it.copy(now = now) }
                if (now >= active.request.expiresAt) return@launch
                handle(repository.approve(id, active.digits))
            } finally {
                local.update { it.copy(phase = RequestPhase.Idle) }
            }
        }
    }

    private fun handle(result: DataResult<ApprovalOutcome>) = when (result) {
        is DataResult.Success -> when (val outcome = result.value) {
            // The request flow now reports the final status, which swaps the form for the result.
            ApprovalOutcome.Approved, ApprovalOutcome.Cancelled, ApprovalOutcome.Expired -> Unit
            is ApprovalOutcome.WrongNumber -> local.update { it.copy(digits = "", notice = RequestNotice.WrongNumber(outcome.attemptsLeft)) }
        }
        is DataResult.Failure -> local.update { it.copy(notice = RequestNotice.Failed(result.error)) }
    }

    private fun deny(report: Boolean) {
        val current = local.value
        if (current.phase != RequestPhase.Idle) return
        local.update { it.copy(phase = RequestPhase.Denying, choosingDeny = false) }
        viewModelScope.launch {
            try {
                val result = if (report) repository.reportNotMe(id) else repository.deny(id)
                if (result is DataResult.Failure) _effects.send(RequestEffect.Message(Feedback.Failed(result.error)))
            } finally {
                local.update { it.copy(phase = RequestPhase.Idle) }
            }
        }
    }

    private fun derive(request: LoadState<WebSignInRequest>, local: Local): RequestUiState = when (request) {
        LoadState.Loading -> RequestUiState.Loading
        is LoadState.Failed -> RequestUiState.Failed(request.error)
        is LoadState.Content -> {
            val r = request.value
            val end = r.status.toEnd() ?: if (local.now >= r.expiresAt) RequestEnd.Expired else null
            if (end != null) RequestUiState.Ended(r, end) else active(r, local)
        }
    }

    private fun active(r: WebSignInRequest, local: Local): RequestUiState.Active {
        val remaining = (r.expiresAt - local.now).coerceAtLeast(Duration.ZERO)
        val total = (r.expiresAt - r.requestedAt).inWholeMilliseconds.coerceAtLeast(1)
        return RequestUiState.Active(
            request = r,
            digits = local.digits,
            secondsLeft = ((remaining.inWholeMilliseconds + 999) / 1000).toInt(),
            fraction = (remaining.inWholeMilliseconds.toFloat() / total).coerceIn(0f, 1f),
            phase = local.phase,
            notice = local.notice,
            hasScreenLock = local.hasScreenLock,
            choosingDeny = local.choosingDeny,
        )
    }

    private fun RequestStatus.toEnd(): RequestEnd? = when (this) {
        RequestStatus.PENDING -> null
        RequestStatus.APPROVED -> RequestEnd.Approved
        RequestStatus.DENIED -> RequestEnd.Denied
        RequestStatus.REPORTED -> RequestEnd.Reported
        RequestStatus.CANCELLED -> RequestEnd.Cancelled
        RequestStatus.EXPIRED -> RequestEnd.Expired
    }

    private fun Confirmation.toNotice(): RequestNotice = when (this) {
        Confirmation.Cancelled -> RequestNotice.BiometricCancelled
        Confirmation.LockedOut -> RequestNotice.LockedOut
        Confirmation.NoScreenLock -> RequestNotice.NoScreenLock
        Confirmation.Failed, Confirmation.Confirmed -> RequestNotice.BiometricFailed
    }
}
