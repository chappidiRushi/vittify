package com.reddy.vittify.presentation.ui.features.settings.unrecognized

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reddy.vittify.data.database.entity.UnrecognizedSmsEntity
import com.reddy.vittify.data.repository.UnrecognizedSmsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.URLEncoder
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class UnrecognizedSmsUiState(
    val messages: ImmutableList<UnrecognizedSmsEntity> = persistentListOf(),
    val unreportedCount: Int = 0,
    val reportedCount: Int = 0
)

@HiltViewModel
class UnrecognizedSmsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val unrecognizedSmsRepository: UnrecognizedSmsRepository
) : ViewModel() {

    private val _showReported = MutableStateFlow(true)
    val showReported: StateFlow<Boolean> = _showReported.asStateFlow()

    val uiState: StateFlow<UnrecognizedSmsUiState> = combine(
        unrecognizedSmsRepository.getAllVisible(),
        _showReported
    ) { messages, showReported ->
        val filtered = if (showReported) messages else messages.filter { !it.reported }
        val reported = filtered.count { it.reported }
        UnrecognizedSmsUiState(
            messages = filtered.toImmutableList(),
            unreportedCount = filtered.size - reported,
            reportedCount = reported
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UnrecognizedSmsUiState()
        )

    fun toggleShowReported() {
        _showReported.value = !_showReported.value
    }

    fun reportMessage(message: UnrecognizedSmsEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val issueTitle = "[Unrecognized SMS] From: ${message.sender}"
                val issueBody = """
                    ### Unrecognized SMS Details
                    - **Sender:** ${message.sender}
                    - **Date:** ${message.receivedAt}

                    ### Original SMS
                    ```
                    ${message.smsBody}
                    ```

                    ### Expected Behavior
                    _Describe how this SMS should have been parsed (e.g., this is a transaction of 500 INR from HDFC bank)_
                """.trimIndent()

                val encodedTitle = URLEncoder.encode(issueTitle, "UTF-8")
                val encodedBody = URLEncoder.encode(issueBody, "UTF-8")
                val url = "https://github.com/chappidiRushi/Vittify/issues/new?title=$encodedTitle&body=$encodedBody"

                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                unrecognizedSmsRepository.markAsReported(listOf(message.id))
            } catch (e: Exception) {
                Log.e("UnrecognizedSmsViewModel", "Error opening report", e)
            }
        }
    }

    fun deleteMessage(message: UnrecognizedSmsEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                unrecognizedSmsRepository.deleteMessage(message.id)
            } catch (e: Exception) {
                Log.e("UnrecognizedSmsViewModel", "Error deleting message", e)
            }
        }
    }
}
