package edu.virginia.cs4720.dijo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.virginia.cs4720.dijo.data.models.Encouragement
import edu.virginia.cs4720.dijo.data.repositories.EncouragementRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.CancellationException

data class CommunityUiState(
    val encouragements: List<Encouragement> = emptyList(),
    val newEncouragementText: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val feedError: String? = null,
    val isLoading: Boolean = true,
    val posted: Boolean = false
)

class CommunityViewModel(
    private val repository: EncouragementRepository = EncouragementRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CommunityUiState())
    val uiState: StateFlow<CommunityUiState> = _uiState.asStateFlow()

    private var feedJob: Job? = null
    init { refresh() }

    fun refresh() {
        feedJob?.cancel()
        _uiState.update { it.copy(isLoading = true, feedError = null) }
        feedJob = viewModelScope.launch {
            repository.getEncouragementsFlow().catch {
                _uiState.update { it.copy(isLoading = false, feedError = "Unable to load encouragements.") }
            }.collect { list ->
                _uiState.update { it.copy(encouragements = list, isLoading = false, feedError = null) }
            }
        }
    }

    fun onTextChange(text: String) {
        _uiState.update { it.copy(newEncouragementText = text.take(500), error = null, posted = false) }
    }

    fun submitEncouragement() {
        val text = _uiState.value.newEncouragementText.trim()
        if (text.isBlank() || _uiState.value.isSubmitting) return
        val original = _uiState.value.newEncouragementText
        _uiState.update { it.copy(isSubmitting = true, error = null, posted = false) }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            val result = repository.submitEncouragement(text, "Anonymous")
            _uiState.update { it.copy(isSubmitting = false) }
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(newEncouragementText = if (it.newEncouragementText == original) "" else it.newEncouragementText, posted = true) }
                },
                onFailure = { e ->
                    if (e is CancellationException) throw e
                    _uiState.update { it.copy(error = e.localizedMessage ?: "Failed to post encouragement") }
                }
            )
        }
    }
}
