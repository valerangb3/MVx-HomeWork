package ru.otus.cryptomvisample.features.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import ru.otus.cryptomvisample.common.domain_api.ConsumeFavoriteCoinsUseCase
import ru.otus.cryptomvisample.common.domain_api.UnsetFavouriteCoinUseCase

private typealias Dispatcher = suspend (FavoriteCoinsScreenState, Action) -> Unit
private typealias Reducer = (FavoriteCoinsScreenState, Change) -> FavoriteCoinsScreenState

class FavoriteViewModel(
    private val consumeFavoriteCoinsUseCase: ConsumeFavoriteCoinsUseCase,
    private val mapper: FavoriteStateMapper,
    private val unsetFavouriteCoinUseCase: UnsetFavouriteCoinUseCase,
) : ViewModel() {

    private val _actions = MutableSharedFlow<Action>(extraBufferCapacity = 1)
    private val _changes = MutableSharedFlow<Change>(
        extraBufferCapacity = 5,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private val _state = MutableStateFlow(FavoriteCoinsScreenState())
    val state: StateFlow<FavoriteCoinsScreenState> = _state.asStateFlow()

    private val dispatcher: Dispatcher = { state, action ->
        when (action) {
            is Action.RemoveFavourite -> {
                removeFavourite(action.coinId)
            }
            Action.FetchFavouriteCoins -> loadFavoriteCoins()
        }
    }

    private val reducer: Reducer = { state, change ->
        when (change) {
            is Change.FavouriteCoinsLoaded -> {
                _state.value.copy(favoriteCoins = change.favouriteCoinState)
            }
        }
    }

    init {
        bind()
        senActions(action = Action.FetchFavouriteCoins)
    }

    private fun bind() {
        _actions.onEach { action -> dispatcher(state.value, action) }.launchIn(viewModelScope)
        _changes.onEach { change -> _state.value = reducer(state.value, change) }.launchIn(viewModelScope)
    }

    private fun removeFavourite(coinId: String) {
        unsetFavouriteCoinUseCase(coinId)
    }

    private fun loadFavoriteCoins() {
        consumeFavoriteCoinsUseCase()
            .map { favoriteCoins ->
                favoriteCoins.map { coin ->
                    mapper.mapToState(coin)
                }
            }
            .onEach { favoriteCoinsState ->
                _changes.tryEmit(Change.FavouriteCoinsLoaded(favoriteCoinsState))
            }
            .launchIn(viewModelScope)
    }

    fun senActions(action: Action) {
        _actions.tryEmit(action)
    }
}
