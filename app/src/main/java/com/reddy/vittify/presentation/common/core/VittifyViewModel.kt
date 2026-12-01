package com.reddy.vittify.presentation.common.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

/** Marker for immutable screen UI state. */
interface UiState

/** Marker for unidirectional user/system intents sent from UI to ViewModel. */
interface UiIntent

/** Marker for one-off side effects (navigation, toast, haptics) consumed once by UI. */
interface UiEffect

/**
 * Base UDF ViewModel enforcing a single [StateFlow] of [UiState], one [onIntent] entry point,
 * and a buffered [Channel] for one-off [UiEffect] events.
 */
abstract class VittifyViewModel<S : UiState, I : UiIntent, E : UiEffect>(
    initialState: S
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<S> = _uiState.asStateFlow()

    private val _effects = Channel<E>(Channel.BUFFERED)
    val effects: Flow<E> = _effects.receiveAsFlow()

    protected val currentState: S
        get() = _uiState.value

    abstract fun onIntent(intent: I)

    protected fun updateState(reducer: S.() -> S) {
        _uiState.update { it.reducer() }
    }

    protected fun emitEffect(effect: E) {
        _effects.trySend(effect)
    }
}

/**
 * Lifecycle-aware collector for one-off [UiEffect] streams.
 */
@Composable
fun <E : UiEffect> ObserveEffects(
    effects: Flow<E>,
    onEffect: suspend (E) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(effects, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            effects.collect { effect ->
                onEffect(effect)
            }
        }
    }
}
