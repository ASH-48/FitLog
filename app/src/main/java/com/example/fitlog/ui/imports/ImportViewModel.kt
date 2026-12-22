package com.example.fitlog.ui.imports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.domain.parser.ParseResult
import com.example.fitlog.domain.usecase.ImportTextUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ImportUiState(
    val text: String = "",
    val result: ParseResult? = null,
    val isParsing: Boolean = false,
    val isImporting: Boolean = false,
    val message: String? = null
)

class ImportViewModel(
    private val repository: WorkoutRepository,
    private val importText: ImportTextUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    fun onTextChange(value: String) {
        _uiState.update { it.copy(text = value, result = null, message = null) }
    }

    fun parse() {
        val state = _uiState.value
        if (state.text.isBlank() || state.isParsing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true, message = null) }
            val result = runCatching {
                withContext(Dispatchers.Default) {
                    importText(state.text)
                }
            }.getOrElse { error ->
                _uiState.update {
                    it.copy(
                        isParsing = false,
                        message = "Ошибка разбора: ${error.message ?: error.javaClass.simpleName}"
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isParsing = false, result = result) }
        }
    }

    fun import() {
        val result = _uiState.value.result ?: return
        if (_uiState.value.isImporting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val stats = runCatching { repository.import(result) }.getOrElse { error ->
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        message = "Ошибка импорта: ${error.message ?: error.javaClass.simpleName}"
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isImporting = false,
                    text = "",
                    result = null,
                    message = "Импортировано дней: ${stats.days}, записей: ${stats.entries}"
                )
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
