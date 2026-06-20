package ru.otus.cryptomvisample.features.favourites

sealed interface Action {
    data class RemoveFavourite(val coinId: String) : Action
    object FetchFavouriteCoins : Action
}