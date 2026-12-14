package com.xavierclavel.cooknco.ui.wrapped

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.xavierclavel.cooknco.data.WrappedCard
import com.xavierclavel.cooknco.data.WrappedRepository
import com.xavierclavel.cooknco.data.wrappedCards
import com.xavierclavel.cooknco.di.AppGraph
import com.xavierclavel.cooknco.network.dto.WrappedInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface WrappedLoad {
    data object Loading : WrappedLoad
    /** No edition is open, or the year had nothing to tell: no entry point, and "come back next year". */
    data object Unavailable : WrappedLoad
    data object Failed : WrappedLoad
    data class Ready(val info: WrappedInfo, val cards: List<WrappedCard>) : WrappedLoad
}

data class WrappedUiState(
    val load: WrappedLoad = WrappedLoad.Loading,
    val page: Int = 0,
    val isSharing: Boolean = false,
    val shareFailed: Boolean = false,
) {
    /** What the feed's entry card needs: an edition with something in it. */
    val available: WrappedInfo? get() = (load as? WrappedLoad.Ready)?.info
}

/**
 * The year in review, and which of its pages is showing.
 *
 * The page lives here rather than in the composable so a rotation or a trip to the share sheet
 * comes back to the card that was on screen, not to the intro.
 */
class WrappedViewModel(private val repository: WrappedRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(WrappedUiState())
    val uiState: StateFlow<WrappedUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(load = WrappedLoad.Loading) }
        viewModelScope.launch {
            repository.current()
                .onSuccess { info -> _uiState.update { it.copy(load = loadOf(info), page = 0) } }
                .onFailure { _uiState.update { it.copy(load = WrappedLoad.Failed) } }
        }
    }

    fun next() = move(+1)
    fun previous() = move(-1)

    private fun move(by: Int) {
        val cards = (_uiState.value.load as? WrappedLoad.Ready)?.cards ?: return
        _uiState.update { it.copy(page = (it.page + by).coerceIn(0, cards.lastIndex)) }
    }

    /** Fetches the summary card and hands it to [onReady], which opens the share sheet. */
    fun share(onReady: (name: String, png: ByteArray) -> Unit) {
        val info = _uiState.value.available ?: return
        if (_uiState.value.isSharing) return
        _uiState.update { it.copy(isSharing = true, shareFailed = false) }
        viewModelScope.launch {
            repository.card()
                .onSuccess { png ->
                    _uiState.update { it.copy(isSharing = false) }
                    onReady("cooknco-wrapped-${info.year}", png)
                }
                .onFailure { _uiState.update { it.copy(isSharing = false, shareFailed = true) } }
        }
    }

    companion object {
        /** The pure half of [load], for the test: what an answer from the server becomes. */
        fun loadOf(info: WrappedInfo?): WrappedLoad {
            if (info == null) return WrappedLoad.Unavailable
            val cards = wrappedCards(info)
            return if (cards.isEmpty()) WrappedLoad.Unavailable else WrappedLoad.Ready(info, cards)
        }

        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { WrappedViewModel(AppGraph.wrappedRepository) }
        }
    }
}
