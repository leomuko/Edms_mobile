package com.edmsplus.mobile.feature.inbox.memos.compose

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.owner
import com.edmsplus.mobile.core.platform.PickedFile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Writes a memo. The form saves itself as a draft a moment after the last change. The draft id lives in the
 * [SavedStateHandle], so after process death the same draft is found again.
 *
 * [resumeDraftId] is the draft the screen was opened with; [newDraftId] makes ids for new drafts.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class NewMemoViewModel(
    resumeDraftId: String?,
    private val memos: MemoRepository,
    directory: DirectoryRepository,
    private val session: SessionRepository,
    private val documents: DocumentsRepository,
    private val handle: SavedStateHandle,
    newDraftId: () -> String,
) : ViewModel() {
    private val savedId: String? = handle.get<String>(DRAFT_ID_KEY)
    private val draftId: DraftId = DraftId(savedId ?: resumeDraftId ?: newDraftId()).also { handle[DRAFT_ID_KEY] = it.value }

    /** True when a draft is expected to exist: a failure to load it is then an error, not a new memo. */
    private val resuming = savedId != null || resumeDraftId != null

    private val _state = MutableStateFlow(NewMemoUiState())
    val state: StateFlow<NewMemoUiState> = _state.asStateFlow()

    private val _effects = Channel<NewMemoEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val saver = DraftSaver(memos, draftId)
    private val directoryAttempt = MutableStateFlow(0)

    init {
        observeDirectory(directory)
        restore()
        observeAutosave()
        observeRecipientCount()
    }

    fun onAction(action: NewMemoAction) {
        when (action) {
            is NewMemoAction.OpenRecipients -> setOverlay(MemoOverlay.Recipients(action.list))
            is NewMemoAction.RecipientsPicked -> pickRecipients(action)
            is NewMemoAction.RemoveRecipient -> removeRecipient(action)
            is NewMemoAction.SubjectChanged -> edit(MemoField.Subject) { it.copy(subject = action.text) }
            is NewMemoAction.MessageChanged -> edit(MemoField.Message) { it.copy(message = action.text) }
            is NewMemoAction.DeviceFilesPicked -> attachDeviceFiles(action.files)
            NewMemoAction.OpenAttachments -> setOverlay(MemoOverlay.Attachments)
            is NewMemoAction.AttachmentPicked -> edit { form ->
                if (form.attachments.any { it.fileId == action.attachment.fileId }) form else form.copy(attachments = form.attachments + action.attachment)
            }
            is NewMemoAction.RemoveAttachment -> edit { it.copy(attachments = it.attachments - action.attachment) }
            is NewMemoAction.PriorityChanged -> edit { it.copy(priority = action.priority) }
            is NewMemoAction.RequiredResponseChanged -> changeRequiredResponse(action.response)
            is NewMemoAction.HoursChanged -> edit(MemoField.RespondWithin) { it.copy(respondWithinHours = action.text.filter(Char::isDigit).take(MAX_HOURS_DIGITS)) }
            NewMemoAction.DismissOverlay -> setOverlay(MemoOverlay.None)
            NewMemoAction.Back -> back()
            NewMemoAction.KeepDraftAndLeave -> keepDraftAndLeave()
            NewMemoAction.AskDiscard -> setOverlay(MemoOverlay.DiscardConfirm)
            NewMemoAction.ConfirmDiscard -> discard()
            NewMemoAction.Send -> checkBeforeSending()
            NewMemoAction.ConfirmSend -> send()
            NewMemoAction.RetryDirectory -> {
                _state.update { it.copy(directory = LoadState.Loading) }
                directoryAttempt.update { it + 1 }
            }
            NewMemoAction.Retry -> {
                _state.update { it.copy(loadError = null, restoring = true) }
                restore()
            }
        }
    }

    // -- editing ----------------------------------------------------------------------------------------------

    /**
     * Applies a change to the form. Once an error has been shown for [field], it is checked again as the user
     * types, so it disappears as soon as the field is right.
     */
    private fun edit(field: MemoField? = null, change: (MemoForm) -> MemoForm) {
        _state.update { current ->
            val form = change(current.form)
            val errors = if (field != null && field in current.errors) {
                val now = form.validate()[field]
                if (now == null) current.errors - field else current.errors + (field to now)
            } else {
                current.errors
            }
            current.copy(form = form, errors = errors)
        }
    }

    private fun changeRequiredResponse(response: RequiredResponse) = edit(MemoField.RespondWithin) { form ->
        val hours = if (response != RequiredResponse.READ && form.respondWithinHours.isBlank()) MemoForm.DEFAULT_HOURS else form.respondWithinHours
        form.copy(requiredResponse = response, respondWithinHours = hours)
    }

    private fun pickRecipients(action: NewMemoAction.RecipientsPicked) {
        val people = (_state.value.directory as? LoadState.Content)?.value?.people ?: return
        val picked = people.filter { it.userNo.value.toString() in action.userIds }
        edit(MemoField.To) { form ->
            when (action.list) {
                RecipientList.To -> form.copy(to = picked, cc = form.cc - picked.toSet())
                RecipientList.Cc -> form.copy(cc = picked, to = form.to - picked.toSet())
            }
        }
    }

    private fun removeRecipient(action: NewMemoAction.RemoveRecipient) = edit(MemoField.To) { form ->
        when (action.list) {
            RecipientList.To -> form.copy(to = form.to - action.person)
            RecipientList.Cc -> form.copy(cc = form.cc - action.person)
        }
    }

    private fun setOverlay(overlay: MemoOverlay) {
        _state.update { if (it.busy == Busy.None) it.copy(overlay = overlay) else it }
    }

    // -- draft ------------------------------------------------------------------------------------------------

    private fun restore() {
        viewModelScope.launch {
            when (val result = memos.draft(draftId)) {
                is DataResult.Success -> {
                    // The draft only holds user numbers; the chips need the directory.
                    val loaded = _state.first { it.directory !is LoadState.Loading }.directory
                    if (loaded is LoadState.Failed) {
                        _state.update { it.copy(restoring = false, loadError = loaded.error) }
                    } else {
                        saver.restored(result.value)
                        _state.update { it.copy(restoring = false, form = result.value.toForm(it.form)) }
                    }
                }
                // A draft that was never saved is simply a new memo.
                is DataResult.Failure -> if (result.error == DataError.NotFound || !resuming) {
                    _state.update { it.copy(restoring = false) }
                } else {
                    _state.update { it.copy(restoring = false, loadError = result.error) }
                }
            }
        }
    }

    /** Draft people that are in the directory become chips; departments in an older draft expand to their members. */
    private fun MemoDraft.toForm(base: MemoForm): MemoForm {
        val people = (_state.value.directory as? LoadState.Content)?.value?.people.orEmpty()
        val byNo = people.associateBy { it.userNo }
        val departmentMembers = people.filter { it.departmentId in toDepartments }
        return base.copy(
            to = (toPeople.mapNotNull { byNo[it] } + departmentMembers).distinct(),
            cc = cc.mapNotNull { byNo[it] },
            subject = subject,
            message = message,
            attachments = attachments,
            priority = priority,
            requiredResponse = requiredResponse,
            respondWithinHours = respondWithinHours?.toString().orEmpty(),
        )
    }

    private fun observeDirectory(directory: DirectoryRepository) {
        viewModelScope.launch {
            directoryAttempt.flatMapLatest {
                combine(directory.people(), directory.departments(), directory.roles()) { people, departments, roles ->
                    when {
                        people is LoadState.Failed -> people
                        departments is LoadState.Failed -> departments
                        roles is LoadState.Failed -> roles
                        people is LoadState.Content && departments is LoadState.Content && roles is LoadState.Content ->
                            LoadState.Content(Directory(people.value.withoutMe(), departments.value, roles.value))
                        else -> LoadState.Loading
                    }
                }
            }.collect { loaded -> _state.update { it.copy(directory = loaded) } }
        }
    }

    /** Nobody writes a memo to themselves. A draft that still names the user loses them when it is restored. */
    private fun List<Person>.withoutMe(): List<Person> {
        val me = session.session.value.owner?.user
        return filter { it.userNo != me }
    }

    private fun observeAutosave() {
        viewModelScope.launch {
            _state.filter { !it.restoring && it.loadError == null }
                .map { it.form }
                .distinctUntilChanged()
                .debounce(AUTOSAVE_DELAY_MS)
                .collect { save(it.toDraft(draftId)) }
        }
    }

    private suspend fun save(draft: MemoDraft): DataError? =
        saver.save(draft) { status -> _state.update { it.copy(saveStatus = status) } }

    private fun observeRecipientCount() {
        viewModelScope.launch {
            _state.map { it.form.to + it.form.cc }
                .distinctUntilChanged()
                .debounce(COUNT_DELAY_MS)
                .collect { people ->
                    if (people.isEmpty()) {
                        _state.update { it.copy(recipientCount = null) }
                    } else {
                        val count = resolveCount(_state.value.form)
                        _state.update { it.copy(recipientCount = count) }
                    }
                }
        }
    }

    /** Departments are expanded, duplicates and the sender removed. Copied people receive it too. */
    private suspend fun resolve(form: MemoForm): DataResult<List<Person>> {
        val draft = form.toDraft(draftId)
        return memos.resolveRecipients(draft.copy(toPeople = draft.toPeople + draft.cc, cc = emptyList()))
    }

    private suspend fun resolveCount(form: MemoForm): Int? = (resolve(form) as? DataResult.Success)?.value?.size

    // -- attachments ------------------------------------------------------------------------------------------

    private fun attachDeviceFiles(files: List<PickedFile>) {
        if (_state.value.uploading != null || files.isEmpty()) return
        _state.update { it.copy(uploading = files.first().name, overlay = MemoOverlay.None) }
        viewModelScope.launch {
            files.forEach { file ->
                _state.update { it.copy(uploading = file.name) }
                when (val result = documents.uploadAttachment(file)) {
                    is DataResult.Success -> edit { it.copy(attachments = it.attachments + result.value) }
                    is DataResult.Failure -> _effects.send(NewMemoEffect.Failed(result.error))
                }
            }
            _state.update { it.copy(uploading = null) }
        }
    }

    // -- leaving ----------------------------------------------------------------------------------------------

    private fun back() {
        val current = _state.value
        if (current.busy != Busy.None || current.sent != null) return
        if (current.form.isBlank) {
            viewModelScope.launch {
                saver.discard()
                _effects.send(NewMemoEffect.Leave())
            }
        } else {
            setOverlay(MemoOverlay.LeavePrompt)
        }
    }

    private fun keepDraftAndLeave() {
        if (_state.value.busy != Busy.None) return
        setOverlay(MemoOverlay.None)
        viewModelScope.launch {
            val error = save(_state.value.form.toDraft(draftId))
            if (error != null) {
                // Leaving now would lose what was typed, so stay and say why.
                _effects.send(NewMemoEffect.Failed(error))
            } else {
                saver.close()
                _effects.send(NewMemoEffect.Leave(draftKept = saver.hasStoredDraft))
            }
        }
    }

    private fun discard() {
        if (_state.value.busy != Busy.None) return
        setOverlay(MemoOverlay.None)
        viewModelScope.launch {
            saver.discard()
            _effects.send(NewMemoEffect.Leave())
        }
    }

    // -- sending ----------------------------------------------------------------------------------------------

    /** Checks the form, counts who it reaches and asks "Send to 12 people?". */
    private fun checkBeforeSending() {
        val current = _state.value
        if (!current.canSend) return
        val errors = current.form.validate()
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            viewModelScope.launch { errors.firstField()?.let { _effects.send(NewMemoEffect.ScrollTo(it)) } }
            return
        }
        _state.update { it.copy(errors = emptyMap(), busy = Busy.Checking) }
        viewModelScope.launch {
            when (val result = resolve(current.form)) {
                is DataResult.Success -> {
                    val count = result.value.size
                    if (count == 0) {
                        // Only the sender was picked, so nobody would receive it.
                        _state.update { it.copy(busy = Busy.None, errors = mapOf(MemoField.To to MemoFieldError.RecipientsRequired)) }
                        _effects.send(NewMemoEffect.ScrollTo(MemoField.To))
                    } else {
                        _state.update { it.copy(busy = Busy.None, overlay = MemoOverlay.SendConfirm(count)) }
                    }
                }
                is DataResult.Failure -> {
                    _state.update { it.copy(busy = Busy.None) }
                    _effects.send(NewMemoEffect.Failed(result.error))
                }
            }
        }
    }

    private fun send() {
        val current = _state.value
        val confirm = current.overlay as? MemoOverlay.SendConfirm ?: return
        // Busy is set in the same update that reads it, so two quick taps send once.
        var started = false
        _state.update {
            if (it.busy != Busy.None) {
                it
            } else {
                started = true
                it.copy(busy = Busy.Sending, overlay = MemoOverlay.None)
            }
        }
        if (!started) return
        viewModelScope.launch {
            when (val result = saver.send(current.form.toDraft(draftId))) {
                is DataResult.Success ->
                    _state.update { it.copy(busy = Busy.None, sent = SentMemo(result.value, confirm.recipientCount)) }
                is DataResult.Failure -> sendFailed(result.error)
            }
        }
    }

    private suspend fun sendFailed(error: DataError) {
        val fieldErrors = (error as? DataError.Validation)?.fields.orEmpty().mapNotNull { (name, _) ->
            when (name) {
                "to" -> MemoField.To to MemoFieldError.RecipientsRequired
                "subject" -> MemoField.Subject to MemoFieldError.SubjectRequired
                "message" -> MemoField.Message to MemoFieldError.MessageRequired
                "respondWithinHours" -> MemoField.RespondWithin to MemoFieldError.HoursInvalid
                else -> null
            }
        }.toMap()
        _state.update { it.copy(busy = Busy.None, errors = fieldErrors) }
        val first = fieldErrors.firstField()
        _effects.send(if (first != null) NewMemoEffect.ScrollTo(first) else NewMemoEffect.Failed(error))
    }

    private companion object {
        const val DRAFT_ID_KEY = "draftId"
        const val AUTOSAVE_DELAY_MS = 800L
        const val COUNT_DELAY_MS = 300L
        const val MAX_HOURS_DIGITS = 3
    }
}
