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

data class CommunityUiState(
    val encouragements: List<Encouragement> = emptyList(),
    val newEncouragementText: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null
)

class CommunityViewModel(
    private val repository: EncouragementRepository = EncouragementRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CommunityUiState())
    val uiState: StateFlow<CommunityUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getEncouragementsFlow().collect { list ->
                _uiState.update { it.copy(encouragements = list) }
            }
        }
    }

    fun onTextChange(text: String) {
        _uiState.update { it.copy(newEncouragementText = text, error = null) }
    }

    fun submitEncouragement() {
        val text = _uiState.value.newEncouragementText.trim()
        if (text.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            val result = repository.submitEncouragement(text, "Anonymous")
            _uiState.update { it.copy(isSubmitting = false) }
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(newEncouragementText = "") }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(error = e.localizedMessage ?: "Failed to post encouragement") }
                }
            )
        }
    }
}
