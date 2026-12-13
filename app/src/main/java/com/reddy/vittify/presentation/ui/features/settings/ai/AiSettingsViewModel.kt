package com.reddy.vittify.presentation.ui.features.settings.ai

import androidx.compose.runtime.Immutable
import com.reddy.vittify.data.ai.AiModelTier
import com.reddy.vittify.data.ai.AiPreferencesRepository
import com.reddy.vittify.data.ai.ClassifiedAiModel
import com.reddy.vittify.data.ai.ConnectionTestState
import com.reddy.vittify.data.ai.GeminiAiProvider
import com.reddy.vittify.data.ai.GeminiConfig
import com.reddy.vittify.data.ai.GeminiModelHelper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AiSettingsUiState(
    val isAiEnabled: Boolean = true,
    val geminiConfig: GeminiConfig = GeminiConfig(),
    val classifiedModels: ImmutableList<ClassifiedAiModel> = persistentListOf(),
    val selectedModelTier: AiModelTier = AiModelTier.RECOMMENDED,
    val testState: ConnectionTestState = ConnectionTestState.Idle,
    val isFetchingModels: Boolean = false,
    val showGuideDialog: Boolean = false,
    val showOnlineModelDialog: Boolean = false
)

@HiltViewModel
class AiSettingsViewModel @Inject constructor(
    private val aiPreferencesRepository: AiPreferencesRepository,
    private val geminiAiProvider: GeminiAiProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiSettingsUiState())
    val uiState: StateFlow<AiSettingsUiState> = _uiState.asStateFlow()

    private var apiKeyDebounceJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                aiPreferencesRepository.isAiEnabled,
                aiPreferencesRepository.geminiConfig
            ) { isEnabled, geminiConfig ->
                val rawModels = geminiConfig.availableModels.ifEmpty { GeminiModelHelper.DEFAULT_MODELS }
                val sorted = GeminiModelHelper.sortModels(rawModels).toImmutableList()
                val tier = GeminiModelHelper.classify(geminiConfig.selectedModel).tier
                Triple(isEnabled, geminiConfig, sorted to tier)
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { (isEnabled, geminiConfig, modelMeta) ->
                    _uiState.update { current ->
                        current.copy(
                            isAiEnabled = isEnabled,
                            geminiConfig = geminiConfig,
                            classifiedModels = modelMeta.first,
                            selectedModelTier = modelMeta.second
                        )
                    }
                }
        }
    }

    fun onToggleAiEnabled(enabled: Boolean) {
        viewModelScope.launch {
            aiPreferencesRepository.setAiEnabled(enabled)
            aiPreferencesRepository.setGeminiEnabled(enabled)
        }
    }

    fun onApiKeyChanged(apiKey: String) {
        val trimmed = apiKey.trim()
        apiKeyDebounceJob?.cancel()
        viewModelScope.launch {
            aiPreferencesRepository.setGeminiApiKey(trimmed)
            _uiState.update { it.copy(testState = ConnectionTestState.Idle) }
        }
        if (trimmed.length >= 20) {
            apiKeyDebounceJob = viewModelScope.launch {
                delay(450L)
                fetchModelsForApiKey(trimmed)
            }
        }
    }

    fun onModelSelected(model: String) {
        viewModelScope.launch {
            aiPreferencesRepository.setGeminiSelectedModel(model)
            _uiState.update { it.copy(testState = ConnectionTestState.Idle) }
        }
    }

    fun onFetchModels() {
        val apiKey = _uiState.value.geminiConfig.apiKey
        if (apiKey.isBlank()) return
        fetchModelsForApiKey(apiKey)
    }

    private fun fetchModelsForApiKey(apiKey: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingModels = true) }
            val result = geminiAiProvider.fetchAvailableModels(apiKey)
            result.fold(
                onSuccess = { models ->
                    val cleanNames = models.map { it.cleanName }
                    if (cleanNames.isNotEmpty()) {
                        aiPreferencesRepository.setGeminiAvailableModels(cleanNames)
                        val currentSelected = _uiState.value.geminiConfig.selectedModel
                        if (currentSelected.isBlank() || currentSelected !in cleanNames) {
                            val preferred = cleanNames.firstOrNull {
                                it.contains("flash", ignoreCase = true) &&
                                    !it.contains("exp", ignoreCase = true) &&
                                    !it.contains("preview", ignoreCase = true)
                            } ?: cleanNames.first()
                            aiPreferencesRepository.setGeminiSelectedModel(preferred)
                        }
                    }
                    _uiState.update { it.copy(isFetchingModels = false) }
                },
                onFailure = {
                    _uiState.update { it.copy(isFetchingModels = false) }
                }
            )
        }
    }

    fun onTestConnection() {
        val apiKey = _uiState.value.geminiConfig.apiKey
        val selectedModel = _uiState.value.geminiConfig.selectedModel

        if (apiKey.isBlank()) {
            _uiState.update {
                it.copy(testState = ConnectionTestState.Error("Please enter your Gemini API key first."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(testState = ConnectionTestState.Testing, isFetchingModels = true) }

            val result = geminiAiProvider.testConnection(apiKey, selectedModel)
            result.fold(
                onSuccess = { testResult ->
                    if (testResult.isSuccess) {
                        val availableModels = testResult.availableModels
                        aiPreferencesRepository.saveGeminiTestResult(
                            success = true,
                            message = testResult.message,
                            availableModels = availableModels
                        )
                        if (availableModels.isNotEmpty()) {
                            val currentSelected = _uiState.value.geminiConfig.selectedModel
                            if (currentSelected.isBlank() || currentSelected !in availableModels) {
                                val preferred = availableModels.firstOrNull {
                                    it.contains("flash", ignoreCase = true)
                                } ?: availableModels.first()
                                aiPreferencesRepository.setGeminiSelectedModel(preferred)
                            }
                        }
                        _uiState.update {
                            it.copy(
                                testState = ConnectionTestState.Success(
                                    message = testResult.message,
                                    modelsCount = availableModels.size
                                ),
                                isFetchingModels = false
                            )
                        }
                    } else {
                        aiPreferencesRepository.saveGeminiTestResult(
                            success = false,
                            message = testResult.message
                        )
                        _uiState.update {
                            it.copy(
                                testState = ConnectionTestState.Error(testResult.message),
                                isFetchingModels = false
                            )
                        }
                    }
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Failed to connect to Gemini API"
                    aiPreferencesRepository.saveGeminiTestResult(success = false, message = msg)
                    _uiState.update {
                        it.copy(
                            testState = ConnectionTestState.Error(msg),
                            isFetchingModels = false
                        )
                    }
                }
            )
        }
    }

    fun onToggleIncludeCategories(enabled: Boolean) {
        viewModelScope.launch {
            aiPreferencesRepository.setIncludeCategories(enabled)
        }
    }

    fun onToggleIncludeBankAccounts(enabled: Boolean) {
        viewModelScope.launch {
            aiPreferencesRepository.setIncludeBankAccounts(enabled)
        }
    }

    fun onCustomRulesChanged(rules: String) {
        viewModelScope.launch {
            aiPreferencesRepository.setCustomRules(rules)
        }
    }

    fun onResetMetrics() {
        viewModelScope.launch {
            aiPreferencesRepository.resetMetrics()
        }
    }

    fun onToggleGuideDialog(show: Boolean) {
        _uiState.update { it.copy(showGuideDialog = show) }
    }

    fun onToggleOnlineModelDialog(show: Boolean) {
        _uiState.update { it.copy(showOnlineModelDialog = show) }
    }
}
