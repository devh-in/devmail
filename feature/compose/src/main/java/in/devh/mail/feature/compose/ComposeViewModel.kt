package `in`.devh.mail.feature.compose



import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import `in`.devh.mail.ScheduledEmailEvent
import `in`.devh.mail.SentEmailEvent
import `in`.devh.mail.core.data.auth.AuthManager
import `in`.devh.mail.data.model.EmailAttachment
import `in`.devh.mail.core.network.provider.SendAsAlias
import `in`.devh.mail.core.data.repository.EmailContact
import `in`.devh.mail.core.data.repository.EmailRepository
import `in`.devh.mail.core.data.repository.SendEmailParams
import `in`.devh.mail.core.data.repository.ScheduleSendParams
import `in`.devh.mail.core.data.settings.SettingsDataStore
import `in`.devh.mail.model.InboxTab
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import `in`.devh.mail.core.data.repository.outgoingBody
import `in`.devh.mail.core.data.repository.splitOutgoingBody
import javax.inject.Inject

enum class ComposeMode { NEW, REPLY, FORWARD }

data class ComposeUiState(
    val accountId: String = "",
    val from: String = "",
    val fromAliases: List<SendAsAlias> = emptyList(),
    val showFromDropdown: Boolean = false,
    val to: String = "",
    val cc: String = "",
    val bcc: String = "",
    val subject: String = "",
    val body: String = "",
    val isSending: Boolean = false,
    val isSent: Boolean = false,
    val error: String? = null,
    val mode: ComposeMode = ComposeMode.NEW,
    val threadId: String? = null,
    val inReplyToMessageId: String? = null,
    val references: String? = null,
    val originalBody: String? = null,
    val attachments: List<EmailAttachment> = emptyList(),
    val showConfirmSendDialog: Boolean = false,
    val showSchedulePicker: Boolean = false,
    val scheduledAt: Long? = null,
    val unifiedMode: Boolean = false,
    val allAccounts: List<`in`.devh.mail.core.data.auth.UserProfile> = emptyList(),
    val currentDraftId: String? = null,
    /** Bumped when the body is replaced from outside the editor, which then has to be rebuilt to show it. */
    val bodyRevision: Int = 0
)

@HiltViewModel
class ComposeViewModel @Inject constructor(
    private val repository: EmailRepository,
    private val authManager: AuthManager,
    private val settingsDataStore: SettingsDataStore,
    private val sentEmailEvents: MutableSharedFlow<SentEmailEvent>,
    private val scheduledEmailEvents: MutableSharedFlow<ScheduledEmailEvent>,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val initialAccountId: String = savedStateHandle.get<String>("accountId")?.takeIf { it.isNotEmpty() }
        ?: authManager.currentUser?.id.orEmpty()
    private val initialFromEmail: String = authManager.currentUser?.takeIf { it.id == initialAccountId }?.email ?: ""
    private val mode: ComposeMode = ComposeMode.valueOf(savedStateHandle.get<String>("mode") ?: "NEW")
    private val unifiedArg: Boolean = savedStateHandle.get<Boolean>("unified") ?: false
    private val replyTo: String = savedStateHandle.get<String>("to") ?: ""
    private val originalSubject: String = savedStateHandle.get<String>("subject") ?: ""
    private val threadIdArg: String? = savedStateHandle.get<String>("threadId")?.takeIf { it.isNotEmpty() }
    private val messageIdArg: String? = savedStateHandle.get<String>("messageId")?.takeIf { it.isNotEmpty() }
    private val scheduledId: String? = savedStateHandle.get<String>("scheduledId")?.takeIf { it.isNotEmpty() }

    private var scheduledMessageId: String? = scheduledId
    /** The scheduled mail as loaded; null until then, so leaving early never overwrites it with an empty form. */
    private var loadedSchedule: ComposeUiState? = null
    val isEditingScheduled: Boolean get() = scheduledId != null

    private val _state = MutableStateFlow(
        ComposeUiState(
            accountId = initialAccountId,
            from = initialFromEmail,
            mode = mode,
            unifiedMode = unifiedArg && mode == ComposeMode.NEW,
            to = when (mode) {
                ComposeMode.REPLY -> replyTo
                else -> ""
            },
            subject = when (mode) {
                ComposeMode.REPLY -> "Re: ${originalSubject.replaceFirst(Regex("^(Re|Fwd|Fw):\\s*", RegexOption.IGNORE_CASE), "")}"
                ComposeMode.FORWARD -> "Fwd: ${originalSubject.replaceFirst(Regex("^(Re|Fwd|Fw):\\s*", RegexOption.IGNORE_CASE), "")}"
                else -> ""
            },
            body = "",
            threadId = threadIdArg,
            inReplyToMessageId = messageIdArg,
            references = messageIdArg,
            originalBody = null
        )
    )
    val templatesFlow = settingsDataStore.templatesFlow
    val drafts: StateFlow<List<`in`.devh.mail.data.model.EmailThread>> = repository.getDraftThreadsFlow(initialAccountId)
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptyList())
    val use24HourTime: StateFlow<Boolean> = settingsDataStore.settingsFlow
        .map { it.use24HourTime }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), false)

    val state: StateFlow<ComposeUiState> = _state.asStateFlow()

    private var confirmBeforeSending = false

    init {
        viewModelScope.launch {
            settingsDataStore.settingsFlow.collect { settings ->
                confirmBeforeSending = settings.confirmBeforeSending
            }
        }
        viewModelScope.launch {
            if (!messageIdArg.isNullOrEmpty()) {
                val email = repository.getEmailById(messageIdArg, initialAccountId)
                if (email != null) {
                    _state.value = _state.value.copy(originalBody = stripScripts(email.body))
                }
            }
        }
        viewModelScope.launch {
            if (!scheduledId.isNullOrEmpty()) {
                val scheduled = repository.getScheduledMessageById(scheduledId)
                if (scheduled != null) {
                    val (typed, quoted) = splitOutgoingBody(scheduled.body, isReply = scheduled.messageId != null)
                    _state.value = _state.value.copy(
                        accountId = scheduled.accountId,
                        from = scheduled.fromEmail,
                        to = scheduled.to,
                        cc = scheduled.cc,
                        bcc = scheduled.bcc,
                        subject = scheduled.subject,
                        body = typed,
                        bodyRevision = _state.value.bodyRevision + 1,
                        originalBody = quoted,
                        attachments = repository.parseStoredAttachments(scheduled.attachmentsJson),
                        scheduledAt = scheduled.scheduledAt,
                        threadId = scheduled.threadId,
                        inReplyToMessageId = scheduled.messageId,
                        references = scheduled.messageId
                    )
                    loadedSchedule = _state.value
                    refreshAliases(scheduled.accountId)
                }
            }
        }
        refreshAliases(initialAccountId)
        viewModelScope.launch {
            val accounts = authManager.getAccounts()
            val selected = accounts.find { it.id == initialAccountId } ?: accounts.firstOrNull()
            _state.value = _state.value.copy(
                unifiedMode = unifiedArg && mode == ComposeMode.NEW,
                allAccounts = accounts,
                accountId = selected?.id ?: initialAccountId,
                from = _state.value.from.ifEmpty { selected?.email.orEmpty() }
            )
        }
        viewModelScope.launch {
            repository.refreshInbox(InboxTab.DRAFTS, accountId = initialAccountId)
        }
    }

    private val _suggestions = MutableStateFlow<List<EmailContact>>(emptyList())
    val suggestions: StateFlow<List<EmailContact>> = _suggestions.asStateFlow()
    private val _toQuery = MutableStateFlow("")

    init {
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            _toQuery
                .debounce(200)
                .distinctUntilChanged()
                .map { query -> 
                    if (query.trim().length >= 3) repository.suggestContacts(query.trim(), _state.value.accountId)
                    else emptyList()
                }
                .collect { _suggestions.value = it }
        }
    }

    fun selectAlias(alias: SendAsAlias) {
        _state.value = _state.value.copy(from = alias.email, showFromDropdown = false)
    }

    fun selectAccount(account: `in`.devh.mail.core.data.auth.UserProfile) {
        _state.value = _state.value.copy(
            accountId = account.id,
            from = account.email,
            fromAliases = emptyList(),
            showFromDropdown = false
        )
        refreshAliases(account.id)
    }

    fun toggleFromDropdown() {
        _state.value = _state.value.copy(showFromDropdown = !_state.value.showFromDropdown)
    }

    fun dismissFromDropdown() {
        _state.value = _state.value.copy(showFromDropdown = false)
    }

    fun updateTo(value: String) {
        _state.value = _state.value.copy(to = value)
        _toQuery.value = value
    }

    fun updateCc(value: String) {
        _state.value = _state.value.copy(cc = value)
    }

    fun updateBcc(value: String) {
        _state.value = _state.value.copy(bcc = value)
    }

    fun selectSuggestion(contact: EmailContact) {
        _state.value = _state.value.copy(to = contact.email)
        _suggestions.value = emptyList()
        _toQuery.value = ""
    }

    fun updateSubject(value: String) {
        _state.value = _state.value.copy(subject = value)
    }

    fun updateBody(value: String) {
        _state.value = _state.value.copy(body = value)
    }

    fun addAttachment(attachment: EmailAttachment) {
        val current = _state.value
        _state.value = current.copy(attachments = current.attachments + attachment)
    }

    fun removeAttachment(attachment: EmailAttachment) {
        val current = _state.value
        _state.value = current.copy(attachments = current.attachments - attachment)
    }

    fun send() {
        val current = _state.value
        if (current.to.isBlank()) {
            _state.value = current.copy(error = "Recipient is required")
            return
        }
        if (current.subject.isBlank() && current.body.isBlank()) {
            _state.value = current.copy(error = "Cannot send empty email")
            return
        }
        if (confirmBeforeSending) {
            _state.value = current.copy(showConfirmSendDialog = true)
            return
        }
        executeSend(current)
    }

    fun confirmSend() {
        val current = _state.value
        _state.value = current.copy(showConfirmSendDialog = false)
        executeSend(current)
    }

    fun dismissConfirmSend() {
        _state.value = _state.value.copy(showConfirmSendDialog = false)
    }

    fun applyTemplate(subject: String, body: String) {
        val current = _state.value
        _state.value = current.copy(
            subject = if (current.subject.isBlank()) subject else current.subject,
            body = if (current.body.isBlank()) body else current.body,
            bodyRevision = current.bodyRevision + if (current.body.isBlank()) 1 else 0
        )
    }


    /**
     * Leaving the editor of a scheduled mail keeps its time and stores the edits (no draft).
     * Returns what to tell the user, or null when there was nothing to save.
     */
    fun saveScheduledEdits(): String? {
        val before = loadedSchedule ?: return null
        val current = _state.value
        fun content(s: ComposeUiState) = listOf(s.from, s.to, s.cc, s.bcc, s.subject, s.body, s.attachments)
        if (content(before) == content(current)) return null
        if (current.to.isBlank()) return "Not saved: no recipient"
        val at = before.scheduledAt ?: return null
        // The screen is closing; the save has to finish anyway.
        viewModelScope.launch {
            withContext(NonCancellable) {
                val id = scheduledMessageId ?: return@withContext
                if (repository.getScheduledMessageById(id)?.isSent == false) storeScheduled(current, at)
            }
        }
        return "Scheduled mail updated"
    }

    fun saveDraft() {
        val current = _state.value
        // Only save if there's actually content
        if (current.to.isBlank() && current.subject.isBlank() && current.body.isBlank()) return
        
        viewModelScope.launch {
            val newThreadId = repository.saveDraftLocally(
                accountId = current.accountId,
                to = current.to,
                cc = current.cc,
                bcc = current.bcc,
                subject = current.subject,
                body = current.body,
                threadId = current.threadId,
                draftId = current.currentDraftId
            )
            _state.value = current.copy(currentDraftId = newThreadId)
        }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            repository.deleteDraft(draftId, _state.value.accountId)
            if (_state.value.currentDraftId == draftId) {
                _state.value = _state.value.copy(currentDraftId = null)
            }
        }
    }
    fun loadDraft(thread: `in`.devh.mail.data.model.EmailThread) {
        viewModelScope.launch {
            val email = repository.getEmailById(thread.latestMessageId, thread.accountId)
            val current = _state.value
            val ownerEmail = current.allAccounts.find { it.id == thread.accountId }?.email ?: email?.fromEmail.orEmpty()
            _state.value = current.copy(
                accountId = thread.accountId,
                from = ownerEmail,
                currentDraftId = thread.threadId,
                to = email?.to ?: "",
                cc = email?.cc ?: "",
                bcc = email?.bcc ?: "",
                subject = email?.subject ?: thread.subject,
                body = email?.body ?: thread.snippet,
                bodyRevision = current.bodyRevision + 1,
                threadId = thread.threadId
            )
            refreshAliases(thread.accountId)
        }
    }


    /** The old scheduled copy goes only once its replacement is safe: cancelling also deletes its attachment files. */
    private suspend fun cancelOldSchedule(id: String?) {
        if (id.isNullOrEmpty()) return
        try { repository.cancelScheduledMessage(id) } catch (e: Exception) {
            android.util.Log.w("ComposeVM", "cancelScheduledMessage failed", e)
        }
    }

    private fun executeSend(state: ComposeUiState) {
        if (_state.value.isSending || _state.value.isSent) return
        // `state` was read before the confirm dialog was closed: keep it closed, or a second press sends again.
        val current = state.copy(scheduledAt = null, showConfirmSendDialog = false)
        _state.value = current.copy(isSending = true, error = null)
        viewModelScope.launch {
            val settings = settingsDataStore.settingsFlow.value
            val finalBody = outgoingBody(current.body, settings.addSignature, current.originalBody)

            if (settings.undoSendEnabled) {
                val pendingId = repository.stagePendingSend(
                    accountId = current.accountId,
                    fromEmail = current.from,
                    to = current.to,
                    subject = current.subject,
                    body = finalBody,
                    params = SendEmailParams(
                        cc = current.cc,
                        bcc = current.bcc,
                        threadId = current.threadId,
                        inReplyToMessageId = current.inReplyToMessageId,
                        references = current.references,
                        attachments = current.attachments
                    ),
                    fromAlias = current.from.takeIf { it != selectedPrimaryEmail(current) }
                )
                sentEmailEvents.tryEmit(
                    SentEmailEvent(
                        threadId = pendingId,
                        to = current.to,
                        subject = current.subject,
                        isPendingSend = true
                    )
                )
                cancelOldSchedule(scheduledMessageId)
                current.currentDraftId?.let { repository.deleteDraft(it, current.accountId) }
                _state.value = current.copy(isSending = false, isSent = true, currentDraftId = null)
            } else {
                val result = repository.sendEmail(
                    from = current.from,
                    to = current.to,
                    subject = current.subject,
                    body = finalBody,
                    params = SendEmailParams(cc = current.cc, bcc = current.bcc, threadId = current.threadId, inReplyToMessageId = current.inReplyToMessageId, references = current.references, attachments = current.attachments),
                    explicitAccountId = current.accountId
                )
                result.onSuccess { sendResult ->
                    cancelOldSchedule(scheduledMessageId)
                    sentEmailEvents.tryEmit(
                        SentEmailEvent(
                            threadId = sendResult.threadId ?: "",
                            to = current.to,
                            subject = current.subject
                        )
                    )
                }
                _state.value = result.fold(
                    onSuccess = { 
                        current.currentDraftId?.let { repository.deleteDraft(it, current.accountId) }
                        current.copy(isSending = false, isSent = true, currentDraftId = null) 
                    },
                    onFailure = { current.copy(isSending = false, error = it.message ?: "Failed to send") }
                )
            }
        }
    }

    fun showSchedulePicker() {
        _state.value = _state.value.copy(showSchedulePicker = true)
    }

    fun dismissSchedulePicker() {
        _state.value = _state.value.copy(showSchedulePicker = false)
    }

    fun scheduleSend(scheduledAt: Long) {
        val current = _state.value
        _state.value = current.copy(showSchedulePicker = false, scheduledAt = scheduledAt)
        viewModelScope.launch {
            storeScheduled(current, scheduledAt)
            scheduledEmailEvents.tryEmit(
                ScheduledEmailEvent(
                    to = current.to,
                    subject = current.subject,
                    scheduledAt = scheduledAt
                )
            )
            current.currentDraftId?.let { repository.deleteDraft(it, current.accountId) }
            _state.value = _state.value.copy(isSent = true, currentDraftId = null)
        }
    }

    private suspend fun storeScheduled(current: ComposeUiState, at: Long) {
        val cached = repository.copyAttachmentsToCache("schedule_${System.currentTimeMillis()}", current.attachments)
        repository.scheduleSend(
            accountId = current.accountId,
            fromEmail = current.from,
            to = current.to,
            subject = current.subject,
            body = outgoingBody(current.body, settingsDataStore.settingsFlow.value.addSignature, current.originalBody),
            scheduledAt = at,
            params = ScheduleSendParams(cc = current.cc, bcc = current.bcc, attachments = cached, fromAlias = current.from.takeIf { it != selectedPrimaryEmail(current) }, threadId = current.threadId, inReplyToMessageId = current.inReplyToMessageId, references = current.references)
        )
        cancelOldSchedule(scheduledMessageId)
    }

    private fun selectedPrimaryEmail(state: ComposeUiState): String =
        state.allAccounts.find { it.id == state.accountId }?.email
            ?: authManager.currentUser?.takeIf { it.id == state.accountId }?.email
            ?: state.from

    private fun refreshAliases(accountId: String) {
        if (accountId.isEmpty()) return
        viewModelScope.launch {
            val aliases = repository.refreshSendAsAliases(accountId)
            if (_state.value.accountId == accountId) {
                _state.value = _state.value.copy(fromAliases = aliases)
            }
        }
    }

    private fun parseRecipients(vararg fields: String): List<String> {
        val emailRegex = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
        return fields.flatMap { field ->
            field.split(",").mapNotNull { part ->
                emailRegex.find(part.trim())?.value?.lowercase()
            }
        }.distinct()
    }

    fun cancelSchedule() {
        _state.value = _state.value.copy(scheduledAt = null)
    }

    fun dismissError() {
        _state.value = _state.value.copy(error = null)
    }
}

/**
 * Strips <script> blocks and inline event-handler attributes (on*=) from HTML before it is
 * injected into the JS-enabled compose editor WebView.  Prevents XSS via malicious reply/forward
 * content.  Uses simple regex — not a full parser, but sufficient for the threat model here
 * (JS is already disabled in the read-only email viewer; this blocks the compose-editor vector).
 */
private fun stripScripts(html: String): String = html
    // Remove <script ...>...</script> blocks (case-insensitive, DOTALL)
    .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
    // Remove <noscript> blocks
    .replace(Regex("<noscript[^>]*>.*?</noscript>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
    // Remove inline event handlers: onclick=, onerror=, onload=, etc.
    .replace(Regex("""\s+on\w+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]*)""", RegexOption.IGNORE_CASE), "")
    // Remove javascript: hrefs and src values
    .replace(Regex("""(href|src|action)\s*=\s*"javascript:[^"]*"""", RegexOption.IGNORE_CASE), "")
    .replace(Regex("""(href|src|action)\s*=\s*'javascript:[^']*'""", RegexOption.IGNORE_CASE), "")
