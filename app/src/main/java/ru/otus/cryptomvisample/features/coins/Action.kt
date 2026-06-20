package ru.otus.cryptomvisample.features.coins

sealed interface Action {
    data class ToggleFavourite(val coinId: String) : Action
    object FetchCoins : Action
    object HighlightMovers : Action
}