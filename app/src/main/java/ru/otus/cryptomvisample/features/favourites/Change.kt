package ru.otus.cryptomvisample.features.favourites

sealed interface Change {
    data class FavouriteCoinsLoaded(
        val favouriteCoinState: List<FavouriteCoinState>
    ) : Change
}