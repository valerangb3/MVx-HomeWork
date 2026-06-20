package ru.otus.cryptomvisample.features.coins

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import ru.otus.cryptomvisample.common.domain_api.ConsumeCoinsUseCase
import ru.otus.cryptomvisample.common.domain_api.SetFavouriteCoinUseCase
import ru.otus.cryptomvisample.common.domain_api.UnsetFavouriteCoinUseCase
import kotlin.collections.map

private typealias Dispatcher = suspend (CoinsScreenState, Action) -> Unit
private typealias Reducer = (CoinsScreenState, Change) -> CoinsScreenState

class CoinListViewModel(
    private val consumeCoinsUseCase: ConsumeCoinsUseCase,
    private val coinsStateFactory: CoinsStateFactory,
    private val setFavouriteCoinUseCase: SetFavouriteCoinUseCase,
    private val unsetFavouriteCoinUseCase: UnsetFavouriteCoinUseCase,
) : ViewModel() {

    private val _actions = MutableSharedFlow<Action>(extraBufferCapacity = 1)
    private var _changes = MutableSharedFlow<Change>(
        extraBufferCapacity = 5,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private val _state = MutableStateFlow(CoinsScreenState())
    val state: StateFlow<CoinsScreenState> = _state.asStateFlow()

    private val dispatcher: Dispatcher = { state, action ->
        when (action) {
            is Action.ToggleFavourite -> onToggleAction(action)

            Action.HighlightMovers -> {
                onHighlightMoversToggled(!state.highlightMovers)
            }
            Action.FetchCoins -> requestCoins()
        }
    }

    private val reducer: Reducer = { state, change ->
        when (change) {
            is Change.CoinsLoaded -> state.copy(
                categories = updateCategoryList(change.groupCoins, state.highlightMovers)
            )
            is Change.ChangeHighlight -> {
                val processedCategories = updateCategoryList(state.categories, change.isChangeHighlight)

               _state.update {
                    it.copy(
                        categories = processedCategories,
                        highlightMovers = change.isChangeHighlight
                    )
                }
                _state.value
            }
            is Change.ChangeFavourite -> {
                onToggleFavourite(change.coinId)
                state
            }
        }
    }

    init {
        bind()
        sendAction(action = Action.FetchCoins)
    }

    private fun bind() {
        _actions.onEach { action -> dispatcher(state.value, action) }.launchIn(viewModelScope)
        _changes.onEach { change -> _state.value = reducer(state.value, change) }.launchIn(viewModelScope)
    }

    private fun updateCategoryList(categories: List<CoinCategoryState>, isChangeHighlight: Boolean): List<CoinCategoryState> {
        val processedCategories = categories.map { category ->
            category.copy(coins = category.coins.map { coin ->
                coin.copy(
                    highlight = isChangeHighlight && coin.isHotMover
                )
            })
        }
        return processedCategories
    }

    private fun onHighlightMoversToggled(isChecked: Boolean) {
        _changes.tryEmit(Change.ChangeHighlight(isChangeHighlight = isChecked))
    }

    private fun onToggleAction(action: Action.ToggleFavourite) {
        _changes.tryEmit(Change.ChangeFavourite(action.coinId))
    }

    private fun onToggleFavourite(coinId: String) {
        val isCurrentlyFavorite = state.value.categories.any { category ->
            category.coins.any { coin -> coin.id == coinId && coin.isFavourite }
        }
        
        if (isCurrentlyFavorite) {
            unsetFavouriteCoinUseCase(coinId)
        } else {
            setFavouriteCoinUseCase(coinId)
        }
    }

    private fun requestCoins() {
        consumeCoinsUseCase()
            .map { categories ->
                categories.map { category -> coinsStateFactory.create(category) }
            }
            .onEach { categoryListState ->
                _changes.tryEmit(Change.CoinsLoaded(categoryListState))
            }
            .catch {
                _changes.tryEmit(Change.CoinsLoaded(emptyList()))
            }
            .launchIn(viewModelScope)
    }

    fun sendAction(action: Action) {
        _actions.tryEmit(action)
    }
}
