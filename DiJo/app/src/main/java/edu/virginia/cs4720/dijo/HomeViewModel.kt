package edu.virginia.cs4720.dijo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import edu.virginia.cs4720.dijo.data.models.DailyEntry
import edu.virginia.cs4720.dijo.data.repositories.DailyEntryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class HomeUiState(
    val entriesMap: Map<String, DailyEntry> = emptyMap(),
    val currentYearMonth: Calendar = Calendar.getInstance(),
    val selectedEntry: DailyEntry? = null,
    val isDetailDialogVisible: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null
)

class HomeViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: DailyEntryRepository =
        DailyEntryRepository()
) : AndroidViewModel(application) {

    private val _uiState =
        MutableStateFlow(HomeUiState())

    val uiState: StateFlow<HomeUiState> =
        _uiState.asStateFlow()

    private var entriesJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {

        entriesJob?.cancel()

        _uiState.update {
            it.copy(
                isLoading = true,
                error = null
            )
        }

        entriesJob = viewModelScope.launch {

            repository.getEntriesFlow()

                .catch { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.localizedMessage
                                ?: "Unable to load journal entries."
                        )
                    }
                }

                .collect { entries ->

                    val entriesMap =
                        entries.associateBy { it.dateId }

                    _uiState.update { state ->

                        val selectedEntry =
                            state.selectedEntry?.dateId?.let {
                                entriesMap[it]
                            }

                        state.copy(
                            entriesMap = entriesMap,
                            selectedEntry = selectedEntry,
                            isDetailDialogVisible =
                                state.isDetailDialogVisible &&
                                        selectedEntry != null,
                            isLoading = false,
                            error = null
                        )
                    }
                }
        }
    }

    fun onPrevMonth() {
        _uiState.update { state ->

            val cal =
                (state.currentYearMonth.clone() as Calendar)
                    .apply {
                        add(Calendar.MONTH, -1)
                    }

            state.copy(currentYearMonth = cal)
        }
    }

    fun onNextMonth() {
        _uiState.update { state ->

            val cal =
                (state.currentYearMonth.clone() as Calendar)
                    .apply {
                        add(Calendar.MONTH, 1)
                    }

            state.copy(currentYearMonth = cal)
        }
    }

    fun selectEntry(entry: DailyEntry) {
        _uiState.update {
            it.copy(
                selectedEntry = entry,
                isDetailDialogVisible = true
            )
        }
    }

    fun selectDate(dateId: String) {

        val todayDateId = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        ).format(Date())

        if (dateId > todayDateId) return

        val entry =
            _uiState.value.entriesMap[dateId]
                ?: return

        selectEntry(entry)
    }

    fun dismissDetail() {
        _uiState.update {
            it.copy(
                isDetailDialogVisible = false,
                selectedEntry = null
            )
        }
    }
}
