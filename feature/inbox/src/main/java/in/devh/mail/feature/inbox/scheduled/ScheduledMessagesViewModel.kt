package `in`.devh.mail.feature.inbox.scheduled

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import `in`.devh.mail.core.data.auth.AuthManager
import `in`.devh.mail.core.database.local.ScheduledMessageEntity
import `in`.devh.mail.core.data.repository.EmailRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ScheduledMessagesViewModel @Inject constructor(
    private val repository: EmailRepository,
    private val authManager: AuthManager
) : ViewModel() {

    private val accountId: String? get() = authManager.currentUser?.id

    private val _messages = MutableStateFlow<List<ScheduledMessageEntity>>(emptyList())
    val messages: StateFlow<List<ScheduledMessageEntity>> = _messages.asStateFlow()

    init {
        viewModelScope.launch {
            val id = accountId ?: return@launch
            repository.getPendingScheduledMessagesFlow(id).collect { list ->
                _messages.value = list
            }
        }
    }

    fun cancelSchedule(id: String) {
        viewModelScope.launch {
            repository.cancelScheduledMessage(id)
        }
    }
}
